package com.example.myapplication.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "ventes")
data class VenteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val total: Double,
    val remise: Double = 0.0,
    val modePaiement: String, // "CASH", "CARD", "MOBILE", "OTHER"
    val beneficeTotal: Double? = null
)
