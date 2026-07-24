package com.example.myapplication.domain.repository

import com.example.myapplication.domain.model.SubscriptionStatus
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    suspend fun login(email: String, pass: String): Result<String>
    suspend fun checkStatus(): Flow<SubscriptionStatus>
    fun logout()
    fun isUserLoggedIn(): Boolean
}
