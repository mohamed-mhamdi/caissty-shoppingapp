package com.example.myapplication.data.repository

import com.example.myapplication.domain.model.SubscriptionStatus
import com.example.myapplication.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MockAuthRepository @Inject constructor() : AuthRepository {

    private var isLoggedIn = false
    private val testEmail = "test@caissty.com"
    private val testPassword = "password123"

    override suspend fun login(email: String, pass: String): Result<String> {
        return if (email == testEmail && pass == testPassword) {
            isLoggedIn = true
            Result.success("mock_token_123")
        } else {
            Result.failure(Exception("Identifiants incorrects (Use test@caissty.com / password123)"))
        }
    }

    override suspend fun checkStatus(): Flow<SubscriptionStatus> = flow {
        if (isLoggedIn) {
            emit(SubscriptionStatus.Active)
        } else {
            emit(SubscriptionStatus.Unauthorized)
        }
    }

    override fun logout() {
        isLoggedIn = false
    }

    override fun isUserLoggedIn(): Boolean {
        return isLoggedIn
    }
}
