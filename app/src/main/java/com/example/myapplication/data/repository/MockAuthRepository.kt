package com.example.myapplication.data.repository

import com.example.myapplication.data.local.TokenManager
import com.example.myapplication.domain.model.SubscriptionStatus
import com.example.myapplication.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Faux serveur d'authentification (pas encore de backend).
 * La session est enregistree dans TokenManager (chiffre), donc l'utilisateur
 * reste connecte apres un redemarrage de l'application.
 */
@Singleton
class MockAuthRepository @Inject constructor(
    private val tokenManager: TokenManager
) : AuthRepository {

    private val testEmail = "test@caissty.com"
    private val testPassword = "password123"

    override suspend fun login(email: String, pass: String): Result<String> {
        return if (email.trim() == testEmail && pass == testPassword) {
            val token = "mock_token_123"
            tokenManager.saveToken(token)
            tokenManager.saveLastSyncTime(System.currentTimeMillis())
            Result.success(token)
        } else {
            Result.failure(Exception("Email ou mot de passe incorrect"))
        }
    }

    override suspend fun checkStatus(): Flow<SubscriptionStatus> = flow {
        if (tokenManager.getToken() != null) {
            emit(SubscriptionStatus.Active)
        } else {
            emit(SubscriptionStatus.Unauthorized)
        }
    }

    override fun logout() {
        tokenManager.deleteToken()
    }

    override fun isUserLoggedIn(): Boolean = tokenManager.getToken() != null
}
