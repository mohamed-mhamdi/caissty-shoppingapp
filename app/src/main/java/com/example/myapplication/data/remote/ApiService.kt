package com.example.myapplication.data.remote

import com.example.myapplication.data.remote.model.*
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Header
import retrofit2.http.Url
import retrofit2.http.Path
import retrofit2.http.PUT

interface ApiService {
    @POST("auth/login")
    suspend fun login(@Body request: LoginRequest): Response<LoginResponse>

    @POST("auth/badge")
    suspend fun loginBadge(@Body request: BadgeRequest): Response<LoginResponse>

    @GET("subscription")
    suspend fun checkSubscription(
        @Header("Authorization") token: String
    ): Response<SubscriptionResponse>

    @POST
    suspend fun syncSales(
        @Url url: String,
        @Header("Authorization") token: String,
        @Body batch: SalesBatch
    ): Response<SalesReceipt>

    @GET("profile")
    suspend fun profile(@Header("Authorization") token: String): Response<ProfileResponse>

    @POST("shops")
    suspend fun createShop(@Header("Authorization") token: String, @Body request: ShopRequest): Response<SavedShop>

    @PUT("shops/{id}/location")
    suspend fun updateShopLocation(@Header("Authorization") token: String, @Path("id") id: String,
        @Body request: ShopRequest): Response<SavedShop>

    @GET("shops/{id}/trends")
    suspend fun nearbyTrends(@Header("Authorization") token: String, @Path("id") id: String): Response<NearbyTrends>

    @POST("employees")
    suspend fun createStaff(
        @Header("Authorization") token: String,
        @Body request: StaffRequest
    ): Response<StaffAccount>

    @POST("auth/logout")
    suspend fun logout(@Header("Authorization") token: String): Response<Unit>
}
