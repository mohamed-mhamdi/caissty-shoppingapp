package com.example.myapplication.domain.model

sealed class SubscriptionStatus {
    object Active : SubscriptionStatus()
    object Expired : SubscriptionStatus()
    object Suspended : SubscriptionStatus()
    object Unauthorized : SubscriptionStatus()
    data class UpdateRequired(val minVersion: String) : SubscriptionStatus()
    data class OfflineGrace(val remainingDays: Int) : SubscriptionStatus()
    object OfflineBlocked : SubscriptionStatus()
}
