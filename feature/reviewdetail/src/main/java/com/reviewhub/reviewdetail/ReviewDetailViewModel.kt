package com.reviewhub.reviewdetail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reviewhub.domain.model.ConnectionState
import com.reviewhub.domain.model.DemoScenario
import com.reviewhub.domain.model.ScreenState
import com.reviewhub.domain.model.resolveScreenState
import com.reviewhub.domain.model.ManualAction
import com.reviewhub.domain.repository.FacebookRepository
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
class ReviewDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ReviewRepository,
    private val facebookRepository: FacebookRepository,
) : ViewModel() {
    private val reviewId: String = savedStateHandle.get<String>(REVIEW_ID_ARG).orEmpty()
    private val _uiState = MutableStateFlow(ReviewDetailUiState())
    val uiState: StateFlow<ReviewDetailUiState> = _uiState.asStateFlow()

    init {
        if (reviewId.isBlank()) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    isNotFound = true,
                    screenState = ScreenState.EMPTY,
                )
            }
        } else {
            viewModelScope.launch {
                combine(
                    repository.observeReview(reviewId),
                    repository.observeScenario(),
                    repository.observeConnectionState(),
                ) { review, scenario, connection -> Triple(review, scenario, connection) }
                    .collect { (review, scenario, connection) ->
                        val screenState = resolveScreenState(scenario, hasContent = review != null)
                        _uiState.update { current ->
                            current.copy(
                                review = review,
                                draftReply = if (review == null) {
                                    current.draftReply
                                } else {
                                    current.draftReply.ifEmpty { review.reply?.comment.orEmpty() }
                                },
                                isLoading = false,
                                isNotFound = review == null && scenario == DemoScenario.NORMAL,
                                screenState = screenState,
                                connectionState = connection,
                                errorMessage = if (scenario == DemoScenario.ERROR) {
                                    "This review could not be loaded. Check your connection and try again."
                                } else {
                                    null
                                },
                            )
                        }
                    }
            }
        }
    }

    /**
     * Facebook recommendations cannot be replied to through the API, so the UI copies the
     * draft and opens Facebook. This records that the owner used the fallback.
     */
    fun onManualAction(reviewId: String, action: ManualAction) {
        if (!reviewId.startsWith("fb_")) return
        viewModelScope.launch {
            runCatching { facebookRepository.recordManualAction(reviewId, action) }
        }
    }

    fun onDraftChanged(reply: String) {
        _uiState.update { current ->
            current.copy(
                draftReply = reply,
                sendStatus = if (current.sendStatus == ReplySendStatus.SENDING) {
                    current.sendStatus
                } else {
                    ReplySendStatus.IDLE
                },
            )
        }
    }

    fun onSendClicked() {
        val currentState = _uiState.value
        if (!currentState.canSend) return

        _uiState.update { it.copy(sendStatus = ReplySendStatus.SENDING) }
        viewModelScope.launch {
            runCatching {
                repository.saveReply(reviewId, currentState.draftReply)
            }.onSuccess {
                _uiState.update { it.copy(sendStatus = ReplySendStatus.SENT) }
            }.onFailure {
                _uiState.update { it.copy(sendStatus = ReplySendStatus.FAILED) }
            }
        }
    }

    fun onRefresh() {
        viewModelScope.launch {
            repository.refresh()
            _uiState.update { it.copy(isLoading = false) }
        }
    }
}
