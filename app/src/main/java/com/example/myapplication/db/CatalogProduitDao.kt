package com.example.myapplication.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface CatalogProduitDao {
    @Query("SELECT * FROM catalog_produits WHERE codeBarre = :code LIMIT 1")
    suspend fun getByCode(code: String): CatalogProduitEntity?

    @Query("SELECT * FROM catalog_produits")
    suspend fun getAll(): List<CatalogProduitEntity>

    @Query("SELECT COUNT(*) FROM catalog_produits")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(produits: List<CatalogProduitEntity>)

    @Query("DELETE FROM catalog_produits")
    suspend fun deleteAll()
}
