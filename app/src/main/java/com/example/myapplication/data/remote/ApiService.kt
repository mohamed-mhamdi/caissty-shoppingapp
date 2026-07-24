package com.example.myapplication.data.remote

import com.example.myapplication.data.remote.model.*
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Header

interface ApiService {
    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): Response<LoginResponse>

    @GET("subscription/status")
    suspend fun checkSubscription(
        @Header("Authorization") token: String
    ): Response<SubscriptionResponse>

    @GET("app/version")
    suspend fun checkAppVersion(): Response<VersionResponse>
}
