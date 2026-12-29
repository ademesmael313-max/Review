package com.reviewhub.domain.model

enum class PlanTier(val wireName: String) {
    TRIAL("trial"),
    LOCATIONS_1("locations_1"),
    LOCATIONS_3("locations_3"),
    LOCATIONS_10("locations_10"),
}

/** Prices are never hardcoded: they come from Play's product details. */
data class Plan(
    val productId: String,
    val tier: PlanTier,
    val locations: Int,
    val trialDays: Int,
    val formattedPrice: String? = null,
    val offerToken: String? = null,
)

data class Entitlement(
    val tier: PlanTier? = null,
    val locations: Int = 0,
    val trialActive: Boolean = false,
    val expiresAtEpochMillis: Long = 0L,
    val productId: String? = null,
) {
    val isActive: Boolean
        get() = tier != null
}

enum class PurchaseState {
    IDLE,
    PENDING,
    SUCCESS,
    CANCELLED,
    FAILED,
}

data class PurchaseResult(
    val state: PurchaseState,
    val message: String? = null,
    val entitlement: Entitlement? = null,
)

data class AlertSettings(
    val pushEnabled: Boolean = true,
    val badReviewAlerts: Boolean = true,
    val weeklyDigest: Boolean = true,
    val quietHoursEnabled: Boolean = false,
    val quietStartHour: Int = 22,
    val quietEndHour: Int = 7,
    val timeZone: String = "UTC",
)
