package com.example.myapplication.repository

import com.example.myapplication.db.*
import kotlinx.coroutines.flow.Flow

class VenteRepository(private val venteDao: VenteDao) {

    val allVentes: Flow<List<VenteWithDetails>> = venteDao.getAllVentesWithDetails()

    suspend fun insertVente(vente: VenteEntity, details: List<VenteDetailEntity>) {
        venteDao.insertVenteAvecDetails(vente, details)
    }
}
