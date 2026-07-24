package com.example.myapplication.repository

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.myapplication.db.ProduitDao
import com.example.myapplication.db.ProduitEntity
import com.example.myapplication.model.Produit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.ByteArrayOutputStream

class ProduitRepository(private val produitDao: ProduitDao) {

    val allProduits: Flow<List<Produit>> = produitDao.getAllProduits().map { entities ->
        entities.map { it.toProduit() }
    }

    suspend fun getProduitByCode(code: String): Produit? {
        return produitDao.getProduitByCode(code)?.toProduit()
    }

    suspend fun insert(produit: Produit) {
        produitDao.insertProduit(produit.toEntity())
    }

    suspend fun delete(produit: Produit) {
        produitDao.deleteProduit(produit.toEntity())
    }

    private fun ProduitEntity.toProduit(): Produit {
        val bitmap = photoBlob?.let {
            BitmapFactory.decodeByteArray(it, 0, it.size)
        }
        return Produit(
            codeBarre = codeBarre,
            nom = nom,
            photoPath = photoPath,
            photoBitmap = bitmap,
            categorie = categorie,
            prix = prix,
            prixPaquet = prixPaquet,
            prixUnite = prixUnite,
            prixAchat = prixAchat,
            fournisseur = fournisseur,
            stockActuel = stockActuel,
            stockMinimum = stockMinimum,
            dateAchat = dateAchat,
            notes = notes,
        )
    }

    private fun Produit.toEntity(): ProduitEntity {
        val blob = photoBitmap?.let {
            val stream = ByteArrayOutputStream()
            it.compress(Bitmap.CompressFormat.PNG, 100, stream)
            stream.toByteArray()
        }
        return ProduitEntity(
            codeBarre = codeBarre,
            nom = nom,
            photoPath = photoPath,
            photoBlob = blob,
            categorie = categorie,
            prix = prix,
            prixPaquet = prixPaquet,
            prixUnite = prixUnite,
            prixAchat = prixAchat,
            fournisseur = fournisseur,
            stockActuel = stockActuel,
            stockMinimum = stockMinimum,
            dateAchat = dateAchat,
            notes = notes,
        )
    }
}
