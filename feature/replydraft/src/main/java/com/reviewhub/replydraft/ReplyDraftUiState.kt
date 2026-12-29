package com.reviewhub.replydraft

import com.reviewhub.domain.model.ReplyTemplate
import com.reviewhub.domain.model.ReplyTone
import com.reviewhub.domain.model.Review

data class ReplyDraftUiState(
    val reviewId: String = "",
    val review: Review? = null,
    val businessName: String = "ReviewHub Café",
    val tone: ReplyTone = ReplyTone.WARM,
    val ownerNotes: String = "",
    val drafts: List<String> = emptyList(),
    val language: String = "en",
    val warning: String? = null,
    val seriousAllegation: Boolean = false,
    val isGenerating: Boolean = false,
    val errorMessage: String? = null,
    val isLoadingReview: Boolean = true,
    val savedTemplates: List<ReplyTemplate> = emptyList(),
    val lastSavedTemplateId: String? = null,
) {
    val canGenerate: Boolean
        get() = review != null && review.comment.isNotBlank() && !isGenerating
}
