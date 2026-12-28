package com.reviewhub.domain.model

data class Review(
    val id: String,
    val reviewerName: String,
    val avatarUrl: String?,
    val rating: Int,
    val comment: String,
    val createdAtEpochMillis: Long,
    val reply: OwnerReply?,
) {
    init {
        require(rating in MIN_RATING..MAX_RATING) { "Rating must be between one and five." }
    }

    val needsAttention: Boolean
        get() = rating <= LOW_RATING_THRESHOLD && reply == null

    companion object {
        const val MIN_RATING = 1
        const val MAX_RATING = 5
        const val LOW_RATING_THRESHOLD = 2
    }
}

data class OwnerReply(
    val comment: String,
    val updatedAtEpochMillis: Long,
)
