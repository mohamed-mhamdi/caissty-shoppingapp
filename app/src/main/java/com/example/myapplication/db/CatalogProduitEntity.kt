package com.example.myapplication.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Catalogue de reference (scrape Carrefour), distinct de ProduitEntity qui
 * represente les produits que LE COMMERCANT a lui-meme enregistres.
 * Sert uniquement a prerempli nom+photo quand un code-barres inconnu est scanne.
 */
@Entity(tableName = "catalog_produits")
data class CatalogProduitEntity(
    @PrimaryKey val codeBarre: String,
    val nom: String,
    val hasImage: Boolean = false
)
