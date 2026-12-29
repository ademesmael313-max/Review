package com.reviewhub.domain.model

/** A single entry in a review's timeline. Rendered from [type] plus a timestamp. */
data class ReviewEvent(
    val type: ReviewEventType,
    val timestampEpochMillis: Long,
)

enum class ReviewEventType {
    RECEIVED,
    REPLIED,
    MARKED_HANDLED,
    REOPENED,
}
