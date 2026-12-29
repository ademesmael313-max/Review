package com.reviewhub.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reviewhub.domain.model.DemoScenario
import com.reviewhub.domain.model.InboxFilters
import com.reviewhub.domain.model.RatingBand
import com.reviewhub.domain.model.RefreshResult
import com.reviewhub.domain.model.Review
import com.reviewhub.domain.model.ScreenState
import com.reviewhub.domain.model.applyInboxFilters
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

@HiltViewModel
class InboxViewModel @Inject constructor(
    private val repository: ReviewRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(InboxUiState())
    val uiState: StateFlow<InboxUiState> = _uiState.asStateFlow()

    private var lastReviews: List<Review> = emptyList()
    private var lastScenario: DemoScenario = DemoScenario.NORMAL

    init {
        viewModelScope.launch {
            combine(
                repository.observeReviews(),
                repository.observeFilters(),
                repository.observeConnectionState(),
                repository.observeScenario(),
            ) { reviews, filters, connection, scenario ->
                InboxSnapshot(reviews, filters, connection, scenario)
            }.collect { snapshot ->
                lastReviews = snapshot.reviews
                lastScenario = snapshot.scenario
                _uiState.update { current ->
                    current.copy(
                        allReviews = snapshot.reviews,
                        filters = snapshot.filters,
                        connectionState = snapshot.connection,
                        screenState = resolveScreenState(snapshot.scenario, snapshot.reviews.isNotEmpty()),
                        errorMessage = if (snapshot.scenario == DemoScenario.ERROR) {
                            "Reviews could not be loaded. Check your connection and try again."
                        } else {
                            null
                        },
                        isRefreshing = snapshot.scenario == DemoScenario.LOADING,
                    ).withVisible()
                }
            }
        }
    }

    fun onQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query).withVisible() }
    }

    fun onSourceSelected(source: com.reviewhub.domain.model.ReviewSource?) {
        updateFilters { it.copy(source = source) }
    }

    fun onLocationSelected(locationId: String?) {
        updateFilters { it.copy(locationId = locationId) }
    }

    fun onRatingBandSelected(band: RatingBand?) {
        updateFilters { it.copy(ratingBand = band) }
    }

    fun onUnansweredToggled() {
        updateFilters { it.copy(unansweredOnly = !it.unansweredOnly) }
    }

    fun onClearFilters() {
        _uiState.update { it.copy(searchQuery = "").withVisible() }
        updateFilters { InboxFilters() }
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
                ).withVisible()
            }
        }
    }

    fun onMarkHandled(review: Review) {
        viewModelScope.launch {
            repository.setHandled(review.id, true)
            _uiState.update { it.copy(lastHandled = review) }
        }
    }

    fun onUndoHandled() {
        val handled = _uiState.value.lastHandled ?: return
        viewModelScope.launch {
            repository.setHandled(handled.id, false)
            _uiState.update { it.copy(lastHandled = null) }
        }
    }

    fun onHandledMessageShown() {
        _uiState.update { it.copy(lastHandled = null) }
    }

    private fun updateFilters(transform: (InboxFilters) -> InboxFilters) {
        val updated = transform(_uiState.value.filters)
        _uiState.update { it.copy(filters = updated).withVisible() }
        viewModelScope.launch { repository.setFilters(updated) }
    }

    private fun InboxUiState.withVisible(): InboxUiState {
        val effective = filters.copy(query = searchQuery)
        return copy(visibleReviews = allReviews.applyInboxFilters(effective))
    }
}

private data class InboxSnapshot(
    val reviews: List<Review>,
    val filters: InboxFilters,
    val connection: com.reviewhub.domain.model.ConnectionState,
    val scenario: DemoScenario,
)
