package com.example.myapplication.repository

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.myapplication.db.CatalogProduitDao
import com.example.myapplication.db.CatalogProduitEntity
import java.io.BufferedReader
import java.io.InputStreamReader

/**
 * Resultat d'une recherche dans le catalogue de reference.
 * photo == null si aucune image n'est disponible pour ce code-barres.
 */
data class ProduitCatalogue(
    val codeBarre: String,
    val nom: String,
    val photo: Bitmap?
)

/**
 * IMPORTANT: les images sont lues depuis les assets de l'APK et decodees
 * directement en Bitmap en memoire (context.assets.open -> BitmapFactory).
 * Elles ne sont JAMAIS ecrites via MediaStore ou dans un dossier public :
 * elles ne peuvent donc pas apparaitre dans la galerie du telephone.
 */
class CatalogRepository(
    private val context: Context,
    private val dao: CatalogProduitDao
) {
    companion object {
        private const val DOSSIER_ASSETS = "catalog/catalog_assets_pret_a_copier"
        private const val CSV_ASSET = "$DOSSIER_ASSETS/catalog.csv"
        private const val DOSSIER_IMAGES = "$DOSSIER_ASSETS/images"
    }

    /**
     * A appeler une seule fois au demarrage de l'app (ex: dans le init{} du
     * ViewModel qui gere l'ecran d'ajout). 
     */
    suspend fun importerSiNecessaire() {
        // Verification si le nouveau catalogue est deja present
        // (on verifie la presence d'un code-barres specifique du nouveau dataset)
        if (dao.getByCode("6194007804830") != null) return

        // Option A: On vide l'ancien dataset pour laisser place au nouveau
        dao.deleteAll() 

        val imagesDisponibles: Set<String> = try {
            context.assets.list(DOSSIER_IMAGES)?.toSet() ?: emptySet()
        } catch (e: Exception) {
            emptySet()
        }

        val liste = mutableListOf<CatalogProduitEntity>()
        try {
            context.assets.open(CSV_ASSET).use { input ->
                BufferedReader(InputStreamReader(input, "UTF-8")).useLines { lignes ->
                    lignes.drop(1).forEach { ligne -> // drop(1) = ignore l'en-tete "codeBarre,nom"
                        val virgule = ligne.indexOf(',')
                        if (virgule > 0) {
                            val code = ligne.substring(0, virgule).trim()
                            val nom = ligne.substring(virgule + 1).trim()
                            if (code.isNotEmpty() && nom.isNotEmpty()) {
                                val aUneImage = imagesDisponibles.any { it.startsWith(code) }
                                liste.add(CatalogProduitEntity(code, nom, aUneImage))
                            }
                        }
                    }
                }
            }
            if (liste.isNotEmpty()) {
                dao.insertAll(liste)
            }
        } catch (e: Exception) {
            // Catalogue absent ou corrompu -> l'app continue de fonctionner normalement,
            // simplement sans prefill automatique.
            e.printStackTrace()
        }
    }

    suspend fun rechercherParCodeBarre(code: String): ProduitCatalogue? {
        val entite = dao.getByCode(code) ?: return null
        val bitmap = if (entite.hasImage) chargerImage(code) else null
        return ProduitCatalogue(entite.codeBarre, entite.nom, bitmap)
    }

    suspend fun tousLesProduits(): List<CatalogProduitEntity> = dao.getAll()

    fun chargerPhoto(code: String): Bitmap? = chargerImage(code)

    private fun chargerImage(code: String): Bitmap? {
        // Liste des extensions possibles dans le dossier images
        val extensions = listOf("webp", "jpg", "png", "jpeg")
        
        for (ext in extensions) {
            val chemin = "$DOSSIER_IMAGES/$code.$ext"
            try {
                context.assets.open(chemin).use { input ->
                    return BitmapFactory.decodeStream(input)
                }
            } catch (e: Exception) {
                // Fichier non trouve pour cette extension, on essaie la suivante
                continue
            }
        }
        return null
    }
}
