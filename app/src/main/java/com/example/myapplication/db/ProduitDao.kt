package com.example.myapplication.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ProduitDao {
    @Query("SELECT * FROM produits")
    fun getAllProduits(): Flow<List<ProduitEntity>>

    @Query("SELECT * FROM produits WHERE codeBarre = :code LIMIT 1")
    suspend fun getProduitByCode(code: String): ProduitEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProduit(produit: ProduitEntity)

    @Delete
    suspend fun deleteProduit(produit: ProduitEntity)
}
