package com.reviewhub.dashboard

import com.reviewhub.domain.model.Review
import com.reviewhub.domain.model.ReviewFilter
import com.reviewhub.domain.model.applyFilter
import com.reviewhub.domain.model.averageRating
import com.reviewhub.domain.model.needsAttentionCount
import com.reviewhub.domain.model.sortedForTriage

data class DashboardUiState(
    val reviews: List<Review> = emptyList(),
    val filter: ReviewFilter = ReviewFilter.ALL,
    val isLoading: Boolean = true,
    val hasError: Boolean = false,
) {
    val visibleReviews: List<Review> = reviews.applyFilter(filter).sortedForTriage()
    val attentionCount: Int = reviews.needsAttentionCount()
    val averageRating: Double? = reviews.averageRating()
}
