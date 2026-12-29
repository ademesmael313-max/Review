package com.reviewhub.domain.model

/**
 * Where a review came from.
 *
 * Facebook Pages expose recommendations instead of star ratings, so a review's [Review.source]
 * decides which value is meaningful: [Review.rating] for Google, [Review.recommendation] for
 * Facebook. Facebook reviews are deliberately excluded from the star average.
 */
enum class ReviewSource {
    GOOGLE,
    FACEBOOK,
}

/** Facebook Page recommendation value. Facebook has no 1-5 star scale. */
enum class FacebookRecommendation {
    RECOMMENDED,
    NOT_RECOMMENDED,
}
