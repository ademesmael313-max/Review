package com.reviewhub.data.demo

import androidx.annotation.StringRes
import com.reviewhub.data.R

internal data class DemoReviewSeed(
    val id: String,
    @StringRes val reviewerNameRes: Int,
    @StringRes val commentRes: Int,
    val rating: Int,
    val ageMillis: Long,
    @StringRes val replyRes: Int? = null,
    val replyAgeMillis: Long? = null,
)

private const val MINUTE = 60_000L
private const val HOUR = 60 * MINUTE
private const val DAY = 24 * HOUR

internal val demoReviews = listOf(
    DemoReviewSeed(
        id = "demo-1042",
        reviewerNameRes = R.string.demo_reviewer_sara,
        commentRes = R.string.demo_review_sara,
        rating = 1,
        ageMillis = 2 * HOUR,
    ),
    DemoReviewSeed(
        id = "demo-1041",
        reviewerNameRes = R.string.demo_reviewer_daniel,
        commentRes = R.string.demo_review_daniel,
        rating = 2,
        ageMillis = 5 * HOUR,
    ),
    DemoReviewSeed(
        id = "demo-1039",
        reviewerNameRes = R.string.demo_reviewer_maya,
        commentRes = R.string.demo_review_maya,
        rating = 5,
        ageMillis = DAY,
        replyRes = R.string.demo_reply_maya,
        replyAgeMillis = 12 * HOUR,
    ),
    DemoReviewSeed(
        id = "demo-1037",
        reviewerNameRes = R.string.demo_reviewer_alex,
        commentRes = R.string.demo_review_alex,
        rating = 2,
        ageMillis = 2 * DAY,
        replyRes = R.string.demo_reply_alex,
        replyAgeMillis = DAY,
    ),
    DemoReviewSeed(
        id = "demo-1035",
        reviewerNameRes = R.string.demo_reviewer_leyla,
        commentRes = R.string.demo_review_leyla,
        rating = 4,
        ageMillis = 3 * DAY,
    ),
    DemoReviewSeed(
        id = "demo-1033",
        reviewerNameRes = R.string.demo_reviewer_noah,
        commentRes = R.string.demo_review_noah,
        rating = 5,
        ageMillis = 4 * DAY,
    ),
    DemoReviewSeed(
        id = "demo-1031",
        reviewerNameRes = R.string.demo_reviewer_hana,
        commentRes = R.string.demo_review_hana,
        rating = 3,
        ageMillis = 5 * DAY,
    ),
    DemoReviewSeed(
        id = "demo-1028",
        reviewerNameRes = R.string.demo_reviewer_sam,
        commentRes = R.string.demo_review_sam,
        rating = 4,
        ageMillis = 7 * DAY,
    ),
)
