package com.reviewhub.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reviewhub.domain.model.ReviewFilter
import com.reviewhub.domain.repository.ReviewRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val repository: ReviewRepository,
) : ViewModel() {
    private val refreshTick = MutableStateFlow(0)
    private val hasFilterError = MutableStateFlow(false)

    val uiState: StateFlow<DashboardUiState> = refreshTick
        .flatMapLatest {
            combine(
                repository.observeReviews(),
                repository.observeFilter(),
                hasFilterError,
            ) { reviews, filter, filterError ->
                DashboardUiState(
                    reviews = reviews,
                    filter = filter,
                    isLoading = false,
                    hasError = filterError,
                )
            }.catch {
                emit(DashboardUiState(isLoading = false, hasError = true))
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = DashboardUiState(),
        )

    fun onFilterSelected(filter: ReviewFilter) {
        viewModelScope.launch {
            runCatching { repository.setFilter(filter) }
                .onFailure { hasFilterError.value = true }
        }
    }

    fun onRetry() {
        hasFilterError.value = false
        refreshTick.update { it + 1 }
    }
}
