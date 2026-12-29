package com.reviewhub.app

import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * One-shot navigation requests coming from outside the Compose tree, such as a push
 * notification that should open a specific review.
 */
@Singleton
class ReviewNavigator @Inject constructor() {
    val pendingReviewId = MutableStateFlow<String?>(null)

    fun openReview(reviewId: String) {
        pendingReviewId.value = reviewId
    }

    fun consume() {
        pendingReviewId.value = null
    }
}
