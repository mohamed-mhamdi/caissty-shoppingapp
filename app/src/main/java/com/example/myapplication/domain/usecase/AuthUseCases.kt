package com.example.myapplication.domain.usecase

import com.example.myapplication.domain.model.SubscriptionStatus
import com.example.myapplication.domain.repository.AuthRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class LoginUseCase @Inject constructor(private val repository: AuthRepository) {
    suspend operator fun invoke(email: String, pass: String): Result<String> {
        return repository.login(email, pass)
    }
}

class CheckSubscriptionUseCase @Inject constructor(private val repository: AuthRepository) {
    suspend operator fun invoke(): Flow<SubscriptionStatus> {
        return repository.checkStatus()
    }
}

class LogoutUseCase @Inject constructor(private val repository: AuthRepository) {
    operator fun invoke() = repository.logout()
}
