package com.reviewhub.domain.model

import kotlin.math.round

fun List<Review>.applyFilter(filter: ReviewFilter): List<Review> = when (filter) {
    ReviewFilter.ALL -> this
    ReviewFilter.NEEDS_ATTENTION -> filter(Review::needsAttention)
    ReviewFilter.LOW_RATINGS -> filter { it.isNegative }
}

fun List<Review>.sortedForTriage(): List<Review> = sortedWith(
    compareByDescending<Review> { it.needsAttention }
        .thenBy { it.rating ?: Int.MAX_VALUE }
        .thenByDescending(Review::createdAtEpochMillis),
)

/**
 * Average of Google star ratings only. Facebook reviews carry a recommendation rather than a
 * star value, so they are skipped entirely instead of being folded into the star average.
 */
fun List<Review>.averageRating(): Double? {
    val ratings = mapNotNull(Review::rating)
    return if (ratings.isEmpty()) null else ratings.sumOf { it.toDouble() } / ratings.size
}

fun List<Review>.needsAttentionCount(): Int = count(Review::needsAttention)

fun Double.roundedToOneDecimal(): Double = round(this * 10.0) / 10.0

/** Chronological average star rating per day, oldest first, for the home trend chart. */
fun List<Review>.ratingTrend(dayCount: Int, nowEpochMillis: Long): List<Double> {
    val dayMillis = 24 * 60 * 60 * 1000L
    val buckets = DoubleArray(dayCount)
    val counts = IntArray(dayCount)
    forEach { review ->
        val rating = review.rating ?: return@forEach
        val age = (nowEpochMillis - review.createdAtEpochMillis).coerceAtLeast(0L)
        val dayIndex = (age / dayMillis).toInt()
        if (dayIndex in 0 until dayCount) {
            val slot = dayCount - 1 - dayIndex
            buckets[slot] += rating
            counts[slot]++
        }
    }
    return (0 until dayCount).map { index ->
        if (counts[index] == 0) 0.0 else buckets[index] / counts[index]
    }
}
