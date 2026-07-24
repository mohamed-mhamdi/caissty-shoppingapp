package com.example.myapplication.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "settings")
data class SettingsEntity(
    @PrimaryKey val id: Int = 0,
    val soundOnScan: Boolean = true,
    val vibrationOnScan: Boolean = true,
    val advancedStats: Boolean = false,
    val stockManagement: Boolean = false,
    val profitCalculation: Boolean = false,
    val askPurchasePrice: Boolean = false,
    val lowStockAlerts: Boolean = false,
    val chartsEnabled: Boolean = false,
    val pdfExport: Boolean = true,
    val csvExport: Boolean = true,
    val userRole: String = "ADMIN" // "ADMIN" or "CASHIER"
)
