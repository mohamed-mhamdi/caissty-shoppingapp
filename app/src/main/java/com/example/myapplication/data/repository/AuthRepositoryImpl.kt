package com.example.myapplication.data.repository

import com.example.myapplication.data.local.TokenManager
import com.example.myapplication.data.remote.ApiService
import com.example.myapplication.data.remote.model.BadgeRequest
import com.example.myapplication.data.remote.model.LoginRequest
import com.example.myapplication.data.remote.model.LoginResponse
import com.example.myapplication.domain.model.SubscriptionStatus
import com.example.myapplication.domain.repository.AuthRepository
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import retrofit2.Response
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val api: ApiService,
    private val tokenManager: TokenManager
) : AuthRepository {
    override suspend fun login(email: String, pass: String): Result<String> =
        authenticate("Email ou mot de passe incorrect.") { api.login(LoginRequest(email.trim(), pass)) }

    suspend fun loginBadge(code: String): Result<String> =
        authenticate("Badge invalide ou désactivé.") { api.loginBadge(BadgeRequest(code)) }

    private suspend fun authenticate(
        invalidMessage: String,
        request: suspend () -> Response<LoginResponse>
    ): Result<String> {
        return try {
            val response = request()
            val login = response.body()
            if (response.isSuccessful && login != null) {
                tokenManager.saveIdentity(login.user.id, login.user.role)
                tokenManager.saveToken(login.token)
                tokenManager.saveLastSyncTime(System.currentTimeMillis())
                Result.success(login.token)
            } else {
                Result.failure(IllegalStateException(
                    if (response.code() in 400..499) invalidMessage else "Serveur indisponible."
                ))
            }
        } catch (_: IOException) {
            Result.failure(IllegalStateException("Impossible de joindre le serveur Caissty. Vérifiez son adresse et le réseau."))
        } catch (_: SecurityException) {
            Result.failure(IllegalStateException("Connexion au serveur non autorisée."))
        }
    }

    override suspend fun checkStatus(): Flow<SubscriptionStatus> = flow {
        val token = tokenManager.getToken()
        if (token == null || token == "mock_token_123") {
            emit(SubscriptionStatus.Unauthorized)
            return@flow
        }

        val response = try {
            api.checkSubscription("Bearer $token")
        } catch (_: IOException) {
            null
        }
        val subscription = response?.body()?.subscription
        val status = when {
            subscription != null -> {
                tokenManager.saveLastSyncTime(System.currentTimeMillis())
                if (subscription.accessGranted) SubscriptionStatus.Active else SubscriptionStatus.Expired
            }
            response?.code() == 401 -> {
                tokenManager.deleteToken()
                SubscriptionStatus.Unauthorized
            }
            else -> {
                val days = (System.currentTimeMillis() - tokenManager.getLastSyncTime()) / 86_400_000L
                if (days < 3) SubscriptionStatus.OfflineGrace(3 - days.toInt()) else SubscriptionStatus.OfflineBlocked
            }
        }
        emit(status)
    }

    override fun logout() { tokenManager.deleteToken() }

    override fun isUserLoggedIn(): Boolean = tokenManager.getToken() != null
}
