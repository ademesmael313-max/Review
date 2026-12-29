package com.reviewhub.data.repository

import com.reviewhub.data.local.ReviewEntity
import com.reviewhub.domain.model.FacebookRecommendation
import com.reviewhub.domain.model.OwnerReply
import com.reviewhub.domain.model.Review
import com.reviewhub.domain.model.ReviewEvent
import com.reviewhub.domain.model.ReviewEventType
import com.reviewhub.domain.model.ReviewSource

fun ReviewEntity.toDomain(): Review {
    val source = runCatching { ReviewSource.valueOf(source) }.getOrDefault(ReviewSource.GOOGLE)
    val recommendation = this.recommendation?.let {
        runCatching { FacebookRecommendation.valueOf(it) }.getOrNull()
    }
    val reply = replyComment?.let { comment ->
        OwnerReply(
            comment = comment,
            updatedAtEpochMillis = replyUpdatedAtEpochMillis ?: createdAtEpochMillis,
        )
    }
    val events = buildList {
        add(ReviewEvent(ReviewEventType.RECEIVED, timestampEpochMillis = createdAtEpochMillis))
        reply?.let { add(ReviewEvent(ReviewEventType.REPLIED, timestampEpochMillis = it.updatedAtEpochMillis)) }
        if (handled) {
            add(
                ReviewEvent(
                    ReviewEventType.MARKED_HANDLED,
                    timestampEpochMillis = reply?.updatedAtEpochMillis ?: createdAtEpochMillis,
                ),
            )
        }
    }
    return Review(
        id = id,
        reviewerName = reviewerName,
        avatarUrl = avatarUrl,
        source = source,
        locationId = locationId,
        rating = rating,
        recommendation = recommendation,
        comment = comment,
        createdAtEpochMillis = createdAtEpochMillis,
        reply = reply,
        handled = handled,
        history = events,
    )
}

fun Review.toEntity(): ReviewEntity = ReviewEntity(
    id = id,
    reviewerName = reviewerName,
    avatarUrl = avatarUrl,
    source = source.name,
    locationId = locationId,
    rating = rating,
    recommendation = recommendation?.name,
    comment = comment,
    createdAtEpochMillis = createdAtEpochMillis,
    replyComment = reply?.comment,
    replyUpdatedAtEpochMillis = reply?.updatedAtEpochMillis,
    handled = handled,
)
