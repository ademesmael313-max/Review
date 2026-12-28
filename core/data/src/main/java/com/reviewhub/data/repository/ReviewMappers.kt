package com.reviewhub.data.repository

import com.reviewhub.data.local.ReviewEntity
import com.reviewhub.domain.model.OwnerReply
import com.reviewhub.domain.model.Review

internal fun ReviewEntity.toDomain(): Review = Review(
    id = id,
    reviewerName = reviewerName,
    avatarUrl = avatarUrl,
    rating = rating,
    comment = comment,
    createdAtEpochMillis = createdAtEpochMillis,
    reply = replyComment?.let { comment ->
        OwnerReply(
            comment = comment,
            updatedAtEpochMillis = replyUpdatedAtEpochMillis ?: createdAtEpochMillis,
        )
    },
)
