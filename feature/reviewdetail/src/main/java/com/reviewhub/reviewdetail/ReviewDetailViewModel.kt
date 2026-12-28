package com.reviewhub.reviewdetail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reviewhub.domain.repository.ReviewRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ReviewDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ReviewRepository,
) : ViewModel() {
    private val reviewId: String = savedStateHandle.get<String>(REVIEW_ID_ARG).orEmpty()
    private val _uiState = MutableStateFlow(ReviewDetailUiState())
    val uiState: StateFlow<ReviewDetailUiState> = _uiState.asStateFlow()

    init {
        if (reviewId.isBlank()) {
            _uiState.update {
                it.copy(isLoading = false, isNotFound = true)
            }
        } else {
            viewModelScope.launch {
                repository.observeReview(reviewId).collect { review ->
                    _uiState.update { current ->
                        current.copy(
                            review = review,
                            draftReply = if (review == null) {
                                current.draftReply
                            } else {
                                current.draftReply.ifEmpty { review.reply?.comment.orEmpty() }
                            },
                            isLoading = false,
                            isNotFound = review == null,
                        )
                    }
                }
            }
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
}
