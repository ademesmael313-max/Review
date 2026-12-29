package com.reviewhub.replydraft

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reviewhub.domain.model.DraftReplyException
import com.reviewhub.domain.model.DraftReplyRequest
import com.reviewhub.domain.model.ReplyTemplate
import com.reviewhub.domain.model.ReplyTone
import com.reviewhub.domain.repository.DraftReplyClient
import com.reviewhub.domain.repository.ReplyTemplateRepository
import com.reviewhub.domain.repository.ReviewRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class ReplyDraftViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val reviewRepository: ReviewRepository,
    private val draftReplyClient: DraftReplyClient,
    private val templateRepository: ReplyTemplateRepository,
) : ViewModel() {

    private val reviewId: String = savedStateHandle.get<String>(REPLY_DRAFT_REVIEW_ID_ARG).orEmpty()
    private val _uiState = MutableStateFlow(ReplyDraftUiState(reviewId = reviewId))
    val uiState: StateFlow<ReplyDraftUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                reviewRepository.observeReview(reviewId),
                templateRepository.observeTemplates(),
            ) { review, templates -> review to templates }
                .collect { (review, templates) ->
                    _uiState.update {
                        it.copy(
                            review = review,
                            isLoadingReview = false,
                            savedTemplates = templates,
                        )
                    }
                }
        }
    }

    fun onToneSelected(tone: ReplyTone) {
        _uiState.update { it.copy(tone = tone) }
    }

    fun onOwnerNotesChanged(notes: String) {
        _uiState.update { it.copy(ownerNotes = notes) }
    }

    fun onGenerate() {
        val state = _uiState.value
        val review = state.review ?: return
        if (review.comment.isBlank() || state.isGenerating) return

        _uiState.update { it.copy(isGenerating = true, errorMessage = null) }
        viewModelScope.launch {
            runCatching {
                draftReplyClient.draft(
                    DraftReplyRequest(
                        reviewText = review.comment,
                        rating = review.rating,
                        businessName = state.businessName,
                        tone = state.tone,
                        ownerNotes = state.ownerNotes,
                    ),
                )
            }.onSuccess { result ->
                _uiState.update {
                    it.copy(
                        drafts = result.drafts,
                        language = result.language,
                        warning = result.warning,
                        seriousAllegation = result.seriousAllegation,
                        isGenerating = false,
                    )
                }
            }.onFailure { error ->
                val message = (error as? DraftReplyException)?.message
                    ?: "Drafts could not be generated. Please try again."
                _uiState.update { it.copy(isGenerating = false, errorMessage = message) }
            }
        }
    }

    fun onDraftChanged(index: Int, text: String) {
        _uiState.update { current ->
            val updated = current.drafts.toMutableList()
            if (index in updated.indices) {
                updated[index] = text
            }
            current.copy(drafts = updated)
        }
    }

    fun onSaveDraft(index: Int) {
        val state = _uiState.value
        val text = state.drafts.getOrNull(index)?.trim().orEmpty()
        if (text.isBlank()) return
        val template = ReplyTemplate(
            id = UUID.randomUUID().toString(),
            text = text,
            tone = state.tone,
            createdAtEpochMillis = System.currentTimeMillis(),
        )
        _uiState.update { it.copy(lastSavedTemplateId = template.id) }
        viewModelScope.launch { templateRepository.saveTemplate(template) }
    }

    fun onTemplateSavedShown() {
        _uiState.update { it.copy(lastSavedTemplateId = null) }
    }

    fun onApplyTemplate(template: ReplyTemplate) {
        _uiState.update { current ->
            val updated = current.drafts.toMutableList()
            if (updated.isEmpty()) {
                updated += template.text
            } else {
                updated[0] = template.text
            }
            current.copy(drafts = updated)
        }
    }

    fun onDeleteTemplate(template: ReplyTemplate) {
        viewModelScope.launch { templateRepository.deleteTemplate(template.id) }
    }
}

const val REPLY_DRAFT_REVIEW_ID_ARG = "reviewId"
const val REPLY_DRAFT_ROUTE = "reply/{$REPLY_DRAFT_REVIEW_ID_ARG}"

fun replyDraftRoute(reviewId: String) = "reply/$reviewId"
