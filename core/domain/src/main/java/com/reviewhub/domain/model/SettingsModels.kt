package com.reviewhub.domain.model

enum class ThemePreference {
    SYSTEM,
    LIGHT,
    DARK,
}

data class NotificationSettings(
    val pushEnabled: Boolean = true,
    val lowRatingAlerts: Boolean = true,
    val weeklyDigest: Boolean = false,
)

data class ConnectedAccount(
    val source: ReviewSource,
    val accountName: String,
    val connected: Boolean,
)
