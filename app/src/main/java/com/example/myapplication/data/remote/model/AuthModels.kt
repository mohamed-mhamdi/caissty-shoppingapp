package com.example.myapplication.data.remote.model

data class LoginRequest(val email: String, val pass: String, val deviceId: String)
data class LoginResponse(val token: String, val user: UserRemote)
data class UserRemote(val id: Int, val email: String, val role: String)

data class SubscriptionResponse(
    val isActive: Boolean,
    val expiryDate: String,
    val minAppVersion: String,
    val deviceId: String?
)

data class VersionResponse(val latestVersion: String, val minRequiredVersion: String)
