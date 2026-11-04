package com.example.myapplication.viewmodel

import android.app.Application
import com.example.myapplication.data.local.TokenManager
import java.util.UUID
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope

import com.example.myapplication.db.*
import com.example.myapplication.model.Panier
import com.example.myapplication.model.Produit
import com.example.myapplication.repository.CatalogRepository
import com.example.myapplication.repository.ProduitCatalogue
import com.example.myapplication.repository.ProduitRepository
import com.example.myapplication.repository.VenteRepository
import com.example.myapplication.recognition.ProductRecognitionEngine
import com.example.myapplication.recognition.ProductRecognitionResult

import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CaisseViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: ProduitRepository
    private val venteRepository: VenteRepository
    private val session = TokenManager(application)
    private val settingsDao: SettingsDao
    private val catalogRepository: CatalogRepository
    private val recognitionEngine: ProductRecognitionEngine

    private val toneGenerator =
        ToneGenerator(AudioManager.STREAM_NOTIFICATION, 100)

    private val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vibratorManager =
            application.getSystemService(Application.VIBRATOR_MANAGER_SERVICE) as VibratorManager
        vibratorManager.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        application.getSystemService(Application.VIBRATOR_SERVICE) as Vibrator
    }

    val allProduits: StateFlow<List<Produit>>
    val panier = Panier()

    private val _sparkleActive = mutableStateOf(false)
    val sparkleActive: State<Boolean> = _sparkleActive

    private val _flashActive = mutableStateOf(false)
    val flashActive: State<Boolean> = _flashActive

    /** Code-barres scanne a la caisse mais absent des produits du commercant. */
    private val _codeInconnu = mutableStateOf<String?>(null)
    val codeInconnu: State<String?> = _codeInconnu

    private var lastScannedCode: String? = null
    private var lastScanTime: Long = 0

    init {
        val database = AppDatabase.getDatabase(application)

        repository = ProduitRepository(database.produitDao())
        venteRepository = VenteRepository(database.venteDao())
        settingsDao = database.settingsDao()

        catalogRepository = CatalogRepository(
            application,
            database.catalogProduitDao()
        )
        recognitionEngine = ProductRecognitionEngine(application, catalogRepository)

        allProduits = repository.allProduits.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

        // Importe le catalogue une seule fois si nécessaire
        viewModelScope.launch {
            catalogRepository.importerSiNecessaire()
        }
    }

    fun scanProduit(code: String) {
        val currentTime = System.currentTimeMillis()

        if (code == lastScannedCode &&
            (currentTime - lastScanTime) < 1500
        ) {
            return
        }

        viewModelScope.launch {
            val produit = repository.getProduitByCode(code)

            lastScannedCode = code
            lastScanTime = currentTime

            if (produit != null) {
                ajouterProduit(produit)
            } else if (_codeInconnu.value == null) {
                _codeInconnu.value = code
            }
        }
    }

    fun ignorerCodeInconnu() {
        _codeInconnu.value = null
    }

    /**
     * Recherche un produit dans le catalogue par son code-barres.
     */
    suspend fun chercherDansCatalogue(code: String): ProduitCatalogue? {
        return catalogRepository.rechercherParCodeBarre(code)
    }

    suspend fun reconnaitreProduit(bitmap: Bitmap): ProductRecognitionResult =
        recognitionEngine.recognize(bitmap)

    fun ajouterProduit(produit: Produit) {
        panier.ajouterProduit(produit)
        triggerSparkle()
        playBeep()
        triggerVibration()
    }

    fun supprimerProduit(produit: Produit) {
        viewModelScope.launch {
            repository.delete(produit)
        }
    }

    fun enregistrerProduit(produit: Produit) {
        viewModelScope.launch {
            repository.insert(produit)
        }
    }

    fun encaisser(stockEnabled: Boolean) {
        if (panier.estVide) return
        // Copie figee du panier : evite qu'un scan pendant l'enregistrement modifie la vente
        val lignes = panier.lignes.toList()
        val total = panier.total
        val syncAccount = session.getSyncAccount()
        panier.vider()

        viewModelScope.launch {
            val beneficeTotal = lignes.sumOf {
                (it.prixUnitaire - (it.produit.prixAchat ?: 0.0)) * it.quantite
            }

            val vente = VenteEntity(
                total = total,
                modePaiement = "VENTE DIRECTE",
                beneficeTotal = beneficeTotal,
                syncId = syncAccount?.let { UUID.randomUUID().toString() },
                syncAccount = syncAccount
            )

            val details = lignes.map {
                VenteDetailEntity(
                    venteId = 0,
                    codeBarre = it.produit.codeBarre,
                    nomProduit = it.produit.nom,
                    quantite = it.quantite,
                    prixVenteUnitaire = it.prixUnitaire,
                    prixAchatUnitaire = it.produit.prixAchat,
                    sousTotal = it.sousTotal
                )
            }

            venteRepository.insertVente(vente, details)

            if (stockEnabled) {
                lignes.forEach { ligne ->
                    // Relit le produit en base pour ne pas ecraser une modification recente
                    val actuel = repository.getProduitByCode(ligne.produit.codeBarre) ?: ligne.produit
                    repository.insert(actuel.copy(stockActuel = actuel.stockActuel - ligne.quantite))
                }
            }
        }
    }

    private fun triggerSparkle() {
        _sparkleActive.value = true
        _flashActive.value = true

        viewModelScope.launch {
            kotlinx.coroutines.delay(300)

            _sparkleActive.value = false
            _flashActive.value = false
        }
    }

    private fun playBeep() {
        viewModelScope.launch {
            val settings = settingsDao.getSettingsInternal()

            if (settings?.soundOnScan != false) {
                toneGenerator.startTone(
                    ToneGenerator.TONE_PROP_BEEP,
                    150
                )
            }
        }
    }

    private fun triggerVibration() {
        viewModelScope.launch {
            val settings = settingsDao.getSettingsInternal()

            if (settings?.vibrationOnScan != false) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(
                        VibrationEffect.createOneShot(
                            50,
                            VibrationEffect.DEFAULT_AMPLITUDE
                        )
                    )
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(50)
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        toneGenerator.release()
        recognitionEngine.close()
    }
}
