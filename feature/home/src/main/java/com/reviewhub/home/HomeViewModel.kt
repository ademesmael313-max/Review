package com.reviewhub.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reviewhub.domain.model.ConnectionState
import com.reviewhub.domain.model.DemoScenario
import com.reviewhub.domain.model.RefreshResult
import com.reviewhub.domain.model.Review
import com.reviewhub.domain.model.ScreenState
import com.reviewhub.domain.model.averageRating
import com.reviewhub.domain.model.ratingTrend
import com.reviewhub.domain.model.resolveScreenState
import com.reviewhub.domain.repository.ReviewRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val TREND_DAYS = 7
private const val ATTENTION_PREVIEW_LIMIT = 3

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: ReviewRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private var lastReviews: List<Review> = emptyList()
    private var lastScenario: DemoScenario = DemoScenario.NORMAL

    init {
        viewModelScope.launch {
            combine(
                repository.observeReviews(),
                repository.observeConnectionState(),
                repository.observeScenario(),
            ) { reviews, connection, scenario -> Triple(reviews, connection, scenario) }
                .collect { (reviews, connection, scenario) ->
                    lastReviews = reviews
                    lastScenario = scenario
                    _uiState.update { current ->
                        current.copy(
                            reviews = reviews,
                            connectionState = connection,
                            screenState = resolveScreenState(scenario, hasContent = reviews.isNotEmpty()),
                            errorMessage = if (scenario == DemoScenario.ERROR) {
                                "Reviews could not be loaded. Check your connection and try again."
                            } else {
                                null
                            },
                            isRefreshing = scenario == DemoScenario.LOADING,
                        ).withSummary()
                    }
                }
        }
    }

    fun onRefresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRefreshing = true) }
            val result = repository.refresh()
            _uiState.update { current ->
                current.copy(
                    isRefreshing = false,
                    screenState = when (result) {
                        RefreshResult.SUCCESS -> resolveScreenState(
                            lastScenario,
                            hasContent = lastReviews.isNotEmpty(),
                        )
                        RefreshResult.FAILED -> ScreenState.ERROR
                        RefreshResult.OFFLINE -> ScreenState.OFFLINE
                    },
                    errorMessage = if (result == RefreshResult.FAILED) {
                        "We could not refresh reviews. Check your connection and try again."
                    } else {
                        null
                    },
                ).withSummary()
            }
        }
    }

    private fun HomeUiState.withSummary(): HomeUiState {
        val rated = reviews.filter { it.rating != null }
        return copy(
            averageRating = rated.averageRating(),
            ratedReviewCount = rated.count { it.rating != null },
            trend = reviews.ratingTrend(TREND_DAYS, System.currentTimeMillis()),
            needsAttention = reviews.filter { it.needsAttention }.take(ATTENTION_PREVIEW_LIMIT),
            unansweredCount = reviews.count { it.reply == null && !it.handled },
            totalReviewCount = reviews.size,
        )
    }
}
