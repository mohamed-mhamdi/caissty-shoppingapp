package com.example.myapplication.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "vente_details",
    indices = [Index("venteId")],
    foreignKeys = [
        ForeignKey(
            entity = VenteEntity::class,
            parentColumns = ["id"],
            childColumns = ["venteId"],
            onDelete = ForeignKey.CASCADE
        )
    ]
)
data class VenteDetailEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val venteId: Long,
    val codeBarre: String,
    val nomProduit: String,
    val quantite: Int,
    val prixVenteUnitaire: Double,
    val prixAchatUnitaire: Double? = null,
    val sousTotal: Double
)
