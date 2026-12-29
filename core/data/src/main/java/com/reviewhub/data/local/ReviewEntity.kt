package com.reviewhub.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reviews")
data class ReviewEntity(
    @PrimaryKey val id: String,
    val reviewerName: String,
    val avatarUrl: String?,
    val source: String,
    val locationId: String,
    val rating: Int?,
    val recommendation: String?,
    val comment: String,
    val createdAtEpochMillis: Long,
    val replyComment: String?,
    val replyUpdatedAtEpochMillis: Long?,
    val handled: Boolean,
)
