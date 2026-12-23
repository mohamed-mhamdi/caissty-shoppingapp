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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope

import com.example.myapplication.db.*
import com.example.myapplication.model.Panier
import com.example.myapplication.model.Produit
import com.example.myapplication.repository.CatalogRepository
import com.example.myapplication.repository.ProduitCatalogue
import com.example.myapplication.repository.ProduitRepository
import com.example.myapplication.repository.CommerceRepository
import com.example.myapplication.repository.CommerceError
import com.example.myapplication.repository.Money
import kotlinx.coroutines.CancellationException
import com.example.myapplication.recognition.ProductRecognitionEngine
import com.example.myapplication.recognition.ProductRecognitionResult

import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CaisseViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: ProduitRepository
    val commerce: CommerceRepository
    var checkoutBusy by androidx.compose.runtime.mutableStateOf(false)
        private set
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
        commerce = CommerceRepository(database)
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
        if (checkoutBusy) return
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

    fun encaisser(stockEnabled: Boolean, clientId: Long?, received: Long?, completed: (Long?, String?) -> Unit) {
        if (panier.estVide || checkoutBusy) return
        // Copie figee du panier : evite qu'un scan pendant l'enregistrement modifie la vente
        val lignes = panier.lignes.map {
            VenteDetailEntity(
                venteId = 0,
                codeBarre = it.produit.codeBarre,
                nomProduit = it.produit.nom,
                quantite = it.quantite,
                prixVenteUnitaire = it.prixUnitaire,
                prixAchatUnitaire = it.produit.prixAchat,
                sousTotal = Money.fromDinars(it.prixUnitaire) * it.quantite / 1000.0
            )
        }
        val total = lignes.sumOf { Money.fromDinars(it.sousTotal) }
        if (clientId == null && (received == null || received < total)) {
            completed(null, "Le montant reçu doit couvrir le total.")
            return
        }
        val syncAccount = session.getSyncAccount()
        checkoutBusy = true

        viewModelScope.launch {
            val beneficeTotal = lignes.takeIf { list -> list.all { it.prixAchatUnitaire != null } }
                ?.sumOf { it.sousTotal - requireNotNull(it.prixAchatUnitaire) * it.quantite }

            val vente = VenteEntity(
                total = total / 1000.0,
                modePaiement = if (clientId == null) "CASH" else "CREDIT",
                beneficeTotal = beneficeTotal,
                syncId = syncAccount?.let { UUID.randomUUID().toString() },
                syncAccount = syncAccount
            )

            try {
                val id = commerce.saveSale(vente, lignes, stockEnabled, clientId)
                panier.vider()
                completed(id, null)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                completed(null, (error as? CommerceError)?.message ?: "Vente non enregistrée. Le panier est conservé.")
            } finally {
                checkoutBusy = false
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
