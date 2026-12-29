package com.reviewhub.home

import com.reviewhub.domain.model.ConnectionState
import com.reviewhub.domain.model.Review
import com.reviewhub.domain.model.ScreenState

data class HomeUiState(
    val reviews: List<Review> = emptyList(),
    val screenState: ScreenState = ScreenState.LOADING,
    val averageRating: Double? = null,
    val ratedReviewCount: Int = 0,
    val trend: List<Double> = emptyList(),
    val needsAttention: List<Review> = emptyList(),
    val unansweredCount: Int = 0,
    val totalReviewCount: Int = 0,
    val connectionState: ConnectionState = ConnectionState.ONLINE,
    val errorMessage: String? = null,
    val isRefreshing: Boolean = false,
)
