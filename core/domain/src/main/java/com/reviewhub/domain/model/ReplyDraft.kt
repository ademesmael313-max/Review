package com.reviewhub.domain.model

enum class ReplyTone(val apiValue: String) {
    WARM("Warm"),
    PROFESSIONAL("Professional"),
    SHORT("Short"),
}

data class DraftReplyRequest(
    val reviewText: String,
    val rating: Int?,
    val businessName: String,
    val tone: ReplyTone,
    val ownerNotes: String = "",
    val languageHint: String? = null,
)

data class DraftReplyResult(
    val drafts: List<String>,
    val language: String,
    val warning: String?,
    val seriousAllegation: Boolean,
    val model: String,
)

class DraftReplyException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

data class ReplyTemplate(
    val id: String,
    val text: String,
    val tone: ReplyTone,
    val createdAtEpochMillis: Long,
)
