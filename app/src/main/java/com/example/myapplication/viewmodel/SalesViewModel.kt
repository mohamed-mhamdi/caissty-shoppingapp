package com.example.myapplication.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.db.AppDatabase
import com.example.myapplication.db.VenteWithDetails
import com.example.myapplication.repository.VenteRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class SalesViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: VenteRepository
    val allVentes: StateFlow<List<VenteWithDetails>>

    init {
        val venteDao = AppDatabase.getDatabase(application).venteDao()
        repository = VenteRepository(venteDao)
        allVentes = repository.allVentes.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )
    }
}
