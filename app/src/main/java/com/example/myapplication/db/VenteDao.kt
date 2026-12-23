package com.example.myapplication.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface VenteDao {
    @Insert
    suspend fun insertVente(vente: VenteEntity): Long

    @Insert
    suspend fun insertVenteDetails(details: List<VenteDetailEntity>)

    /** Enregistre la vente et ses lignes dans UNE transaction (tout ou rien). */
    @Transaction
    suspend fun insertVenteAvecDetails(vente: VenteEntity, details: List<VenteDetailEntity>) {
        val venteId = insertVente(vente)
        insertVenteDetails(details.map { it.copy(venteId = venteId) })
    }

    @Transaction
    @Query("SELECT * FROM ventes WHERE syncAccount = :account AND syncId IS NOT NULL AND synced = 0 ORDER BY id LIMIT 25")
    suspend fun pendingSales(account: String): List<VenteWithDetails>

    @Query("UPDATE ventes SET synced = 1 WHERE syncAccount = :account AND syncId IN (:ids)")
    suspend fun acknowledgeSales(account: String, ids: List<String>)

    @Transaction
    @Query("SELECT * FROM ventes ORDER BY timestamp DESC")
    fun getAllVentesWithDetails(): Flow<List<VenteWithDetails>>

    @Query("SELECT * FROM ventes WHERE timestamp >= :start AND timestamp <= :end")
    fun getVentesBetween(start: Long, end: Long): Flow<List<VenteEntity>>

    @Query("SELECT COALESCE(SUM(ROUND(total * 1000)), 0) FROM ventes WHERE modePaiement IN ('CASH', 'VENTE DIRECTE') AND timestamp >= :start AND timestamp < :end")
    suspend fun cashSales(start: Long, end: Long): Long

    @Query("SELECT COALESCE(SUM(ROUND(total * 1000)), 0) FROM ventes WHERE modePaiement IN ('CASH', 'VENTE DIRECTE') AND timestamp >= :start AND timestamp < :end")
    fun observeCashSales(start: Long, end: Long): Flow<Long>
}

data class VenteWithDetails(
    @Embedded val vente: VenteEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "venteId"
    )
    val details: List<VenteDetailEntity>
)
