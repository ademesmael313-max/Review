package com.reviewhub.domain.model

/**
 * A business location that reviews belong to. Display labels live in string resources so the
 * UI stays translation-ready; the id is the stable key stored alongside each review.
 */
data class ReviewLocation(
    val id: String,
)

object ReviewLocations {
    const val DOWNTOWN = "location_downtown"
    const val RIVERSIDE = "location_riverside"
    const val AIRPORT = "location_airport"

    val all: List<ReviewLocation> = listOf(
        ReviewLocation(DOWNTOWN),
        ReviewLocation(RIVERSIDE),
        ReviewLocation(AIRPORT),
    )
}
