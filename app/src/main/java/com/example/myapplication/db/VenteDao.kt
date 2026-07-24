package com.example.myapplication.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface VenteDao {
    @Insert
    suspend fun insertVente(vente: VenteEntity): Long

    @Insert
    suspend fun insertVenteDetails(details: List<VenteDetailEntity>)

    @Transaction
    @Query("SELECT * FROM ventes ORDER BY timestamp DESC")
    fun getAllVentesWithDetails(): Flow<List<VenteWithDetails>>

    @Query("SELECT * FROM ventes WHERE timestamp >= :start AND timestamp <= :end")
    fun getVentesBetween(start: Long, end: Long): Flow<List<VenteEntity>>
}

data class VenteWithDetails(
    @Embedded val vente: VenteEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "venteId"
    )
    val details: List<VenteDetailEntity>
)
