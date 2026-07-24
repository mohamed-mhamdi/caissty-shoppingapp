package com.example.myapplication.repository

import com.example.myapplication.db.SettingsDao
import com.example.myapplication.db.SettingsEntity
import kotlinx.coroutines.flow.Flow

class SettingsRepository(private val settingsDao: SettingsDao) {

    val settings: Flow<SettingsEntity?> = settingsDao.getSettings()

    suspend fun updateSettings(settings: SettingsEntity) {
        settingsDao.updateSettings(settings)
    }
}
