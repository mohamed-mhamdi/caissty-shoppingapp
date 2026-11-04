package com.example.myapplication.presentation.auth

import com.example.myapplication.data.local.TokenManager
import com.example.myapplication.data.remote.ApiService
import com.example.myapplication.data.remote.model.StaffAccount
import com.example.myapplication.data.remote.model.StaffRequest
import com.example.myapplication.data.remote.model.ProfileResponse
import com.example.myapplication.data.remote.model.NearbyTrends
import com.example.myapplication.data.remote.model.ShopRequest
import java.io.IOException
import com.example.myapplication.data.repository.AuthRepositoryImpl
import com.example.myapplication.data.repository.SalesSync
import kotlinx.coroutines.delay
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.myapplication.domain.model.SubscriptionStatus
import com.example.myapplication.domain.usecase.CheckSubscriptionUseCase
import com.example.myapplication.domain.usecase.LoginUseCase
import com.example.myapplication.domain.usecase.LogoutUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AuthViewModel @Inject constructor(
    private val loginUseCase: LoginUseCase,
    private val checkSubscriptionUseCase: CheckSubscriptionUseCase,
    private val logoutUseCase: LogoutUseCase,
    private val repository: AuthRepositoryImpl,
    private val tokens: TokenManager,
    private val salesSync: SalesSync,
    private val api: ApiService
) : ViewModel() {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Initial)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private val _subscriptionStatus = MutableStateFlow<SubscriptionStatus?>(null)
    val subscriptionStatus: StateFlow<SubscriptionStatus?> = _subscriptionStatus.asStateFlow()

    val serverAddress: String get() = tokens.getServer()
    val isOwner: Boolean get() = tokens.getRole() == "owner"

    fun login(email: String, pass: String, address: String) =
        signIn(address) { loginUseCase(email, pass) }

    fun loginBadge(code: String, address: String) {
        if (!Regex("^CS-[A-Za-z0-9_-]{22}$").matches(code)) {
            _authState.value = AuthState.Error("Ce code ne correspond pas à un badge Caissty.")
            return
        }
        signIn(address) { repository.loginBadge(code) }
    }

    private fun signIn(address: String, authenticate: suspend () -> Result<String>) {
        if (_authState.value == AuthState.Loading) return
        val url = address.trim().toHttpUrlOrNull()
        if (url == null || url.username.isNotEmpty() || url.password.isNotEmpty() ||
            url.encodedPath != "/" || url.query != null || url.fragment != null
        ) {
            _authState.value = AuthState.Error("Saisissez l’adresse du serveur, par exemple http://192.168.1.18:8787.")
            return
        }
        tokens.setServer(url.toString().trimEnd('/'))
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            val result = authenticate()
            if (result.isSuccess) {
                _authState.value = AuthState.Authenticated
                checkSubscription()
            } else {
                _authState.value = AuthState.Error(result.exceptionOrNull()?.message ?: "Unknown error")
            }
        }
    }

    private fun authorization(): String =
        tokens.getToken()?.let { "Bearer $it" } ?: error("Reconnectez-vous pour continuer.")

    private suspend fun <T> readAccountData(request: suspend () -> retrofit2.Response<T>): T {
        val response = try {
            request()
        } catch (_: IOException) {
            error("Impossible de joindre le serveur Caissty.")
        }
        return response.body() ?: error("Données indisponibles. Vérifiez votre connexion.")
    }

    suspend fun profile(): ProfileResponse = readAccountData { api.profile(authorization()) }

    suspend fun trends(shopId: String): NearbyTrends =
        readAccountData { api.nearbyTrends(authorization(), shopId) }

    suspend fun saveShop(id: String?, request: ShopRequest): String {
        val response = try {
            if (id == null) api.createShop(authorization(), request)
            else api.updateShopLocation(authorization(), id, request)
        } catch (_: IOException) {
            error("Impossible de joindre le serveur Caissty.")
        }
        return response.body()?.id ?: error("Le magasin n’a pas pu être enregistré.")
    }

    suspend fun createStaff(firstName: String, lastName: String, shopId: String?): StaffAccount {
        val token = tokens.getToken() ?: error("Reconnectez-vous pour continuer.")
        val response = try {
            api.createStaff("Bearer $token", StaffRequest(firstName.trim(), lastName.trim(), shopId))
        } catch (_: IOException) {
            error("Impossible de joindre le serveur Caissty.")
        }
        return response.body() ?: error(
            if (response.code() in listOf(401, 403)) "Reconnectez-vous avec le compte propriétaire."
            else "Le compte n’a pas pu être créé."
        )
    }

    suspend fun syncWhileOpen() {
        while (true) {
            salesSync.uploadPending()
            delay(15_000)
        }
    }

    fun logout() {
        logoutUseCase()
        _authState.value = AuthState.Initial
        _subscriptionStatus.value = SubscriptionStatus.Unauthorized
    }

    fun checkSubscription() {
        viewModelScope.launch {
            checkSubscriptionUseCase().collect { status ->
                _subscriptionStatus.value = status
            }
        }
    }
}

sealed class AuthState {
    object Initial : AuthState()
    object Loading : AuthState()
    object Authenticated : AuthState()
    data class Error(val message: String) : AuthState()
}
