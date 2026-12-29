package com.reviewhub.domain.model

data class Review(
    val id: String,
    val reviewerName: String,
    val avatarUrl: String?,
    val source: ReviewSource,
    val locationId: String,
    /** 1-5 for Google reviews. Always null for Facebook reviews, which have no star scale. */
    val rating: Int?,
    /** Set only for Facebook reviews. */
    val recommendation: FacebookRecommendation?,
    val comment: String,
    val createdAtEpochMillis: Long,
    val reply: OwnerReply?,
    val handled: Boolean = false,
    val history: List<ReviewEvent> = emptyList(),
) {
    init {
        require(rating == null || rating in MIN_RATING..MAX_RATING) {
            "Rating must be between one and five."
        }
        require(source != ReviewSource.FACEBOOK || recommendation != null) {
            "Facebook reviews must carry a recommendation."
        }
    }

    /** A review the owner still has to act on: negative and unanswered. */
    val needsAttention: Boolean
        get() = !handled && reply == null && isNegative

    /** Low star rating on Google, or a "not recommended" on Facebook. */
    val isNegative: Boolean
        get() = when (source) {
            ReviewSource.GOOGLE -> (rating ?: MAX_RATING) <= LOW_RATING_THRESHOLD
            ReviewSource.FACEBOOK -> recommendation == FacebookRecommendation.NOT_RECOMMENDED
        }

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
