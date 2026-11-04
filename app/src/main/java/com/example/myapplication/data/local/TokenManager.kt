package com.example.myapplication.data.local

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TokenManager @Inject constructor(@ApplicationContext context: Context) {
    private val masterKey = MasterKey.Builder(context)
        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
        .build()

    private val prefs = EncryptedSharedPreferences.create(
        context,
        "secure_prefs",
        masterKey,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun getServer(): String = prefs.getString("server", "http://192.168.1.18:8787")!!

    fun setServer(server: String) {
        if (getServer() != server) {
            prefs.edit().remove("jwt_token").remove("user_id").remove("role")
                .remove("last_sync").putString("server", server).apply()
        }
    }

    fun saveIdentity(userId: String, role: String) {
        prefs.edit().putString("user_id", userId).putString("role", role).apply()
    }

    fun getRole(): String? = prefs.getString("role", null)

    fun getSyncAccount(): String? = prefs.getString("user_id", null)?.let { getServer() + "|" + it }

    fun saveToken(token: String) {
        prefs.edit().putString("jwt_token", token).apply()
    }

    fun getToken(): String? {
        return prefs.getString("jwt_token", null)
    }

    fun deleteToken() {
        prefs.edit().remove("jwt_token").remove("user_id").remove("role").remove("last_sync").apply()
    }

    fun saveLastSyncTime(timestamp: Long) {
        prefs.edit().putLong("last_sync", timestamp).apply()
    }

    fun getLastSyncTime(): Long {
        return prefs.getLong("last_sync", 0L)
    }
}
