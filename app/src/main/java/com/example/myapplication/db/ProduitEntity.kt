package com.example.myapplication.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.myapplication.model.CategorieProduit

@Entity(tableName = "produits")
data class ProduitEntity(
    @PrimaryKey val codeBarre: String,
    val nom: String,
    val photoPath: String? = null,
    val photoBlob: ByteArray? = null,
    val categorie: CategorieProduit = CategorieProduit.NORMAL,
    val prix: Double = 0.0,
    val prixPaquet: Double = 0.0,
    val prixUnite: Double = 0.0,
    // New fields
    val prixAchat: Double? = null,
    val fournisseur: String? = null,
    val stockActuel: Int = 0,
    val stockMinimum: Int = 0,
    val dateAchat: Long? = null,
    val notes: String? = null
)
