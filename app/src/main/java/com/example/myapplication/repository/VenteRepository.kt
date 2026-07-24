package com.example.myapplication.repository

import com.example.myapplication.db.*
import kotlinx.coroutines.flow.Flow

class VenteRepository(private val venteDao: VenteDao) {

    val allVentes: Flow<List<VenteWithDetails>> = venteDao.getAllVentesWithDetails()

    suspend fun insertVente(vente: VenteEntity, details: List<VenteDetailEntity>) {
        val venteId = venteDao.insertVente(vente)
        val detailsWithId = details.map { it.copy(venteId = venteId) }
        venteDao.insertVenteDetails(detailsWithId)
    }
}
