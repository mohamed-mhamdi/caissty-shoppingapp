package com.example.myapplication.model

import android.graphics.Bitmap

data class Produit(
    val codeBarre: String,
    var nom: String,
    var photoPath: String? = null,
    var photoBitmap: Bitmap? = null, // Pour le prototype en mémoire
    var categorie: CategorieProduit = CategorieProduit.NORMAL,
    var prix: Double = 0.0,          // utilisé si NORMAL
    var prixPaquet: Double = 0.0,    // utilisé si CIGARETTE
    var prixUnite: Double = 0.0,     // utilisé si CIGARETTE
    
    // New fields
    var prixAchat: Double? = null,
    var fournisseur: String? = null,
    var stockActuel: Int = 0,
    var stockMinimum: Int = 0,
    var dateAchat: Long? = null,
    var notes: String? = null
)

enum class CategorieProduit {
    NORMAL,
    CIGARETTE
}