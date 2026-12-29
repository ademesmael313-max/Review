package com.reviewhub.domain.model

/** Mirrors the Phase 0 feasibility outcome; the UI must never imply an unavailable action worked. */
enum class CapabilityState {
    CONFIRMED,
    NEEDS_APPROVAL,
    UNAVAILABLE,
}

data class FacebookPage(
    val id: String,
    val name: String,
    val category: String? = null,
    val selected: Boolean = false,
)

data class FacebookSyncFailure(
    val pageId: String,
    val reason: String,
)

enum class FacebookSyncStatus {
    SYNCED,
    UNAVAILABLE,
    NOT_CONNECTED,
}

data class FacebookSyncResult(
    val status: FacebookSyncStatus,
    val synced: Int = 0,
    val pages: Int = 0,
    val reason: String? = null,
    val failures: List<FacebookSyncFailure> = emptyList(),
)

data class FacebookStatus(
    val connected: Boolean = false,
    val needsReconnect: Boolean = false,
    val expiresAtEpochMillis: Long = 0L,
    val pages: List<FacebookPage> = emptyList(),
    val readCapability: CapabilityState = CapabilityState.UNAVAILABLE,
    val readReason: String = "",
    val replyCapability: CapabilityState = CapabilityState.UNAVAILABLE,
    val replyReason: String = "",
    val scopes: List<String> = emptyList(),
)

enum class ManualAction { COPIED, OPENED }
