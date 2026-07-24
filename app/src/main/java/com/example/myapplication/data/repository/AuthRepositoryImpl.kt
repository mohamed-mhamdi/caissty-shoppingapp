package com.example.myapplication.data.repository

import android.content.Context
import android.provider.Settings
import com.example.myapplication.data.local.TokenManager
import com.example.myapplication.data.remote.ApiService
import com.example.myapplication.data.remote.model.LoginRequest
import com.example.myapplication.domain.model.SubscriptionStatus
import com.example.myapplication.domain.repository.AuthRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val api: ApiService,
    private val tokenManager: TokenManager,
    @ApplicationContext private val context: Context
) : AuthRepository {

    private val deviceId: String by lazy {
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
    }

    override suspend fun login(email: String, pass: String): Result<String> {
        return try {
            val response = api.login(LoginRequest(email, pass, deviceId))
            if (response.isSuccessful && response.body() != null) {
                val token = response.body()!!.token
                tokenManager.saveToken(token)
                tokenManager.saveLastSyncTime(System.currentTimeMillis())
                Result.success(token)
            } else {
                Result.failure(Exception("Login failed: ${response.code()}"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun checkStatus(): Flow<SubscriptionStatus> = flow {
        val token = tokenManager.getToken()
        if (token == null) {
            emit(SubscriptionStatus.Unauthorized)
            return@flow
        }

        try {
            // 1. Check App Version first
            val versionResponse = api.checkAppVersion()
            if (versionResponse.isSuccessful) {
                val currentVersion = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0.0.0"
                val minVersion = versionResponse.body()?.minRequiredVersion ?: ""
                if (isUpdateRequired(currentVersion, minVersion)) {
                    emit(SubscriptionStatus.UpdateRequired(minVersion))
                    return@flow
                }
            }

            // 2. Check Subscription
            val response = api.checkSubscription("Bearer $token")
            if (response.isSuccessful && response.body() != null) {
                val body = response.body()!!
                if (body.isActive) {
                    tokenManager.saveLastSyncTime(System.currentTimeMillis())
                    emit(SubscriptionStatus.Active)
                } else {
                    emit(SubscriptionStatus.Expired)
                }
            } else if (response.code() == 401) {
                emit(SubscriptionStatus.Unauthorized)
            } else {
                handleOfflineGrace(this)
            }
        } catch (e: Exception) {
            handleOfflineGrace(this)
        }
    }

    private suspend fun handleOfflineGrace(collector: kotlinx.coroutines.flow.FlowCollector<SubscriptionStatus>) {
        val lastSync = tokenManager.getLastSyncTime()
        val now = System.currentTimeMillis()
        val diffDays = (now - lastSync) / (1000 * 60 * 60 * 24)
        
        if (diffDays < 3) {
            collector.emit(SubscriptionStatus.OfflineGrace(3 - diffDays.toInt()))
        } else {
            collector.emit(SubscriptionStatus.OfflineBlocked)
        }
    }

    override fun logout() {
        tokenManager.deleteToken()
    }

    override fun isUserLoggedIn(): Boolean {
        return tokenManager.getToken() != null
    }

    private fun isUpdateRequired(current: String, min: String): Boolean {
        // Simple version comparison logic (mocked)
        return false 
    }
}
