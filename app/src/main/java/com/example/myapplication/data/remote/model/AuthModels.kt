package com.example.myapplication.data.remote.model

data class LoginRequest(val email: String, val password: String)
data class BadgeRequest(val code: String)
data class LoginResponse(val token: String, val user: UserRemote)
data class UserRemote(val id: String, val email: String, val role: String, val displayName: String, val shopId: String?, val organizationName: String)
data class SubscriptionResponse(val subscription: SubscriptionRemote)
data class SubscriptionRemote(val accessGranted: Boolean)
data class SalesBatch(val deviceId: String, val sales: List<RemoteSale>)
data class RemoteSale(val id: String, val soldAt: String, val paymentMethod: String, val lines: List<RemoteLine>)
data class RemoteLine(val barcode: String, val productName: String, val quantity: Int, val unitPrice: Double)
data class SalesReceipt(val acceptedIds: List<String>)

data class StaffRequest(val firstName: String, val lastName: String, val shopId: String?)
data class StaffAccount(
    val displayName: String,
    val email: String,
    val password: String,
    val badgeBars: String
)

data class ShopRemote(val id: String, val name: String, val region: String, val located: Int)
data class TeamMember(val displayName: String, val role: String, val shopId: String?)
data class ProfileResponse(val user: UserRemote, val shops: List<ShopRemote>, val team: List<TeamMember>)
data class ShopRequest(val latitude: Double, val longitude: Double, val name: String? = null, val region: String? = null)
data class NearbyTrends(val radiusKm: Int, val located: Boolean, val products: List<RankedProduct>)
data class RankedProduct(val productName: String, val rank: Int)

data class SavedShop(val id: String)
