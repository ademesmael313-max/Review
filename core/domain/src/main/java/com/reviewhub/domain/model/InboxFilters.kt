package com.reviewhub.domain.model

/** Star band used by the inbox rating filter. Facebook reviews have no band. */
enum class RatingBand {
    LOW,
    MID,
    HIGH,
}

data class InboxFilters(
    val source: ReviewSource? = null,
    val locationId: String? = null,
    val ratingBand: RatingBand? = null,
    val unansweredOnly: Boolean = false,
    val query: String = "",
) {
    val isActive: Boolean
        get() = source != null ||
            locationId != null ||
            ratingBand != null ||
            unansweredOnly ||
            query.isNotBlank()

    val activeFilterCount: Int
        get() = listOfNotNull(
            source,
            locationId,
            ratingBand,
        ).size + if (unansweredOnly) 1 else 0
}

fun Review.ratingBandOrNull(): RatingBand? {
    val value = rating ?: return null
    return when (value) {
        in 1..2 -> RatingBand.LOW
        3 -> RatingBand.MID
        else -> RatingBand.HIGH
    }
}

fun List<Review>.applyInboxFilters(filters: InboxFilters): List<Review> = asSequence()
    .filter { review -> filters.source == null || review.source == filters.source }
    .filter { review -> filters.locationId == null || review.locationId == filters.locationId }
    .filter { review ->
        filters.ratingBand == null || review.ratingBandOrNull() == filters.ratingBand
    }
    .filter { review -> !filters.unansweredOnly || review.reply == null }
    .filter { review ->
        filters.query.isBlank() ||
            review.reviewerName.contains(filters.query.trim(), ignoreCase = true) ||
            review.comment.contains(filters.query.trim(), ignoreCase = true)
    }
    .sortedForTriage()
    .toList()
