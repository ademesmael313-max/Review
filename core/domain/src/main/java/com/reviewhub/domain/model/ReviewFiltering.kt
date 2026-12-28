package com.reviewhub.domain.model

import kotlin.math.round

fun List<Review>.applyFilter(filter: ReviewFilter): List<Review> = when (filter) {
    ReviewFilter.ALL -> this
    ReviewFilter.NEEDS_ATTENTION -> filter(Review::needsAttention)
    ReviewFilter.LOW_RATINGS -> filter { it.rating <= Review.LOW_RATING_THRESHOLD }
}

fun List<Review>.sortedForTriage(): List<Review> = sortedWith(
    compareByDescending<Review> { it.needsAttention }
        .thenBy(Review::rating)
        .thenByDescending(Review::createdAtEpochMillis),
)

fun List<Review>.averageRating(): Double? =
    if (isEmpty()) null else sumOf { it.rating.toDouble() } / size

fun List<Review>.needsAttentionCount(): Int = count(Review::needsAttention)

fun Double.roundedToOneDecimal(): Double = round(this * 10.0) / 10.0
