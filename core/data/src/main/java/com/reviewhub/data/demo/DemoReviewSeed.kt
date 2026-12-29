package com.reviewhub.data.demo

import android.content.Context
import androidx.annotation.StringRes
import com.reviewhub.core.data.R
import com.reviewhub.domain.model.FacebookRecommendation
import com.reviewhub.domain.model.OwnerReply
import com.reviewhub.domain.model.Review
import com.reviewhub.domain.model.ReviewLocation
import com.reviewhub.domain.model.ReviewLocations
import com.reviewhub.domain.model.ReviewSource

/**
 * Deterministic demo data: 60 reviews across three locations and two sources.
 * Ratings follow a realistic spread, Facebook entries carry a recommendation instead of stars,
 * and a handful of reviews already have replies so the inbox has both states to show.
 */
object DemoReviewSeed {

    private val names = listOf(
        R.string.demo_reviewer_1,
        R.string.demo_reviewer_2,
        R.string.demo_reviewer_3,
        R.string.demo_reviewer_4,
        R.string.demo_reviewer_5,
        R.string.demo_reviewer_6,
        R.string.demo_reviewer_7,
        R.string.demo_reviewer_8,
        R.string.demo_reviewer_9,
        R.string.demo_reviewer_10,
        R.string.demo_reviewer_11,
        R.string.demo_reviewer_12,
        R.string.demo_reviewer_13,
        R.string.demo_reviewer_14,
        R.string.demo_reviewer_15,
        R.string.demo_reviewer_16,
        R.string.demo_reviewer_17,
        R.string.demo_reviewer_18,
        R.string.demo_reviewer_19,
        R.string.demo_reviewer_20,
        R.string.demo_reviewer_21,
        R.string.demo_reviewer_22,
        R.string.demo_reviewer_23,
        R.string.demo_reviewer_24,
        R.string.demo_reviewer_25,
        R.string.demo_reviewer_26,
        R.string.demo_reviewer_27,
        R.string.demo_reviewer_28,
        R.string.demo_reviewer_29,
        R.string.demo_reviewer_30,
    )

    private val lowComments = listOf(
        R.string.demo_comment_low_1,
        R.string.demo_comment_low_2,
        R.string.demo_comment_low_3,
        R.string.demo_comment_low_4,
        R.string.demo_comment_low_5,
        R.string.demo_comment_low_6,
        R.string.demo_comment_low_7,
        R.string.demo_comment_low_8,
        R.string.demo_comment_low_9,
        R.string.demo_comment_low_10,
        R.string.demo_comment_low_11,
        R.string.demo_comment_low_12,
    )

    private val midComments = listOf(
        R.string.demo_comment_mid_1,
        R.string.demo_comment_mid_2,
        R.string.demo_comment_mid_3,
        R.string.demo_comment_mid_4,
        R.string.demo_comment_mid_5,
        R.string.demo_comment_mid_6,
        R.string.demo_comment_mid_7,
        R.string.demo_comment_mid_8,
        R.string.demo_comment_mid_9,
        R.string.demo_comment_mid_10,
    )

    private val highComments = listOf(
        R.string.demo_comment_high_1,
        R.string.demo_comment_high_2,
        R.string.demo_comment_high_3,
        R.string.demo_comment_high_4,
        R.string.demo_comment_high_5,
        R.string.demo_comment_high_6,
        R.string.demo_comment_high_7,
        R.string.demo_comment_high_8,
        R.string.demo_comment_high_9,
        R.string.demo_comment_high_10,
        R.string.demo_comment_high_11,
        R.string.demo_comment_high_12,
        R.string.demo_comment_high_13,
        R.string.demo_comment_high_14,
        R.string.demo_comment_high_15,
        R.string.demo_comment_high_16,
        R.string.demo_comment_high_17,
        R.string.demo_comment_high_18,
        R.string.demo_comment_high_19,
        R.string.demo_comment_high_20,
    )

    private val facebookRecommended = listOf(
        R.string.demo_comment_facebook_rec_1,
        R.string.demo_comment_facebook_rec_2,
        R.string.demo_comment_facebook_rec_3,
        R.string.demo_comment_facebook_rec_4,
        R.string.demo_comment_facebook_rec_5,
        R.string.demo_comment_facebook_rec_6,
        R.string.demo_comment_facebook_rec_7,
        R.string.demo_comment_facebook_rec_8,
        R.string.demo_comment_facebook_rec_9,
        R.string.demo_comment_facebook_rec_10,
    )

    private val facebookNotRecommended = listOf(
        R.string.demo_comment_facebook_not_rec_1,
        R.string.demo_comment_facebook_not_rec_2,
        R.string.demo_comment_facebook_not_rec_3,
        R.string.demo_comment_facebook_not_rec_4,
        R.string.demo_comment_facebook_not_rec_5,
        R.string.demo_comment_facebook_not_rec_6,
        R.string.demo_comment_facebook_not_rec_7,
        R.string.demo_comment_facebook_not_rec_8,
    )

    private val replyComments = listOf(
        R.string.demo_reply_1,
        R.string.demo_reply_2,
        R.string.demo_reply_3,
        R.string.demo_reply_4,
        R.string.demo_reply_5,
        R.string.demo_reply_6,
    )

    private val locationCycle = listOf(
        ReviewLocations.DOWNTOWN,
        ReviewLocations.DOWNTOWN,
        ReviewLocations.DOWNTOWN,
        ReviewLocations.RIVERSIDE,
        ReviewLocations.RIVERSIDE,
        ReviewLocations.AIRPORT,
        ReviewLocations.DOWNTOWN,
        ReviewLocations.RIVERSIDE,
        ReviewLocations.AIRPORT,
    )

    /** 1-5 spread that skews positive, with enough low ratings to fill the attention queue. */
    private val ratingCycle = listOf(5, 5, 4, 5, 3, 5, 4, 2, 5, 4, 1, 5, 4, 3, 5, 2, 5, 4, 5, 3)

    private const val HOUR_MILLIS = 60L * 60L * 1000L
    const val REVIEW_COUNT = 60

    fun build(context: Context, nowEpochMillis: Long): List<Review> {
        var lowCursor = 0
        var midCursor = 0
        var highCursor = 0
        var facebookRecCursor = 0
        var facebookNotRecCursor = 0

        return (0 until REVIEW_COUNT).map { index ->
            val isFacebook = index % 5 == 2 || index % 7 == 5
            val locationId = locationCycle[index % locationCycle.size]
            val createdAt = nowEpochMillis - (index * 7L + 2L) * HOUR_MILLIS - (index % 5) * 41L * 60L * 1000L
            val replied = index % 4 == 1 || index % 9 == 4
            val handled = !replied && index % 13 == 6
            val reply = if (replied) {
                OwnerReply(
                    comment = context.getString(replyComments[index % replyComments.size]),
                    updatedAtEpochMillis = createdAt + 3L * HOUR_MILLIS,
                )
            } else {
                null
            }

            if (isFacebook) {
                val notRecommended = index % 10 == 2
                val commentRes = if (notRecommended) {
                    facebookNotRecommended[facebookNotRecCursor++ % facebookNotRecommended.size]
                } else {
                    facebookRecommended[facebookRecCursor++ % facebookRecommended.size]
                }
                Review(
                    id = "demo-review-${index + 1}",
                    reviewerName = context.getString(names[index % names.size]),
                    avatarUrl = null,
                    source = ReviewSource.FACEBOOK,
                    locationId = locationId,
                    rating = null,
                    recommendation = if (notRecommended) {
                        FacebookRecommendation.NOT_RECOMMENDED
                    } else {
                        FacebookRecommendation.RECOMMENDED
                    },
                    comment = context.getString(commentRes),
                    createdAtEpochMillis = createdAt,
                    reply = reply,
                    handled = handled,
                )
            } else {
                val rating = ratingCycle[index % ratingCycle.size]
                val commentRes = when (rating) {
                    in 1..2 -> lowComments[lowCursor++ % lowComments.size]
                    3 -> midComments[midCursor++ % midComments.size]
                    else -> highComments[highCursor++ % highComments.size]
                }
                Review(
                    id = "demo-review-${index + 1}",
                    reviewerName = context.getString(names[index % names.size]),
                    avatarUrl = null,
                    source = ReviewSource.GOOGLE,
                    locationId = locationId,
                    rating = rating,
                    recommendation = null,
                    comment = context.getString(commentRes),
                    createdAtEpochMillis = createdAt,
                    reply = reply,
                    handled = handled,
                )
            }
        }
    }

    val locations: List<ReviewLocation> = ReviewLocations.all
}
