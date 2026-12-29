package com.reviewhub.data.drafts

import com.reviewhub.domain.model.DraftReplyRequest
import com.reviewhub.domain.model.DraftReplyResult
import com.reviewhub.domain.repository.DraftReplyClient
import kotlinx.coroutines.delay
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Offline/demo client so the drafting UI is usable without Firebase configuration.
 * Production builds inject [HttpDraftReplyClient] when an endpoint is configured.
 */
@Singleton
class DemoDraftReplyClient @Inject constructor() : DraftReplyClient {
    override suspend fun draft(request: DraftReplyRequest): DraftReplyResult {
        delay(450)
        val name = request.businessName.ifBlank { "our team" }
        val serious = request.reviewText.contains("poison", ignoreCase = true) ||
            request.reviewText.contains("injur", ignoreCase = true) ||
            request.reviewText.contains("discriminat", ignoreCase = true)
        val drafts = when {
            serious -> listOf(
                "Thank you for telling us. We take this seriously and would like to look into it properly. Please contact $name privately so we can help.",
                "We are sorry to read this. Please reach out to our team privately so we can understand what happened.",
                "Thank you for bringing this to our attention. We would like to speak with you privately as soon as possible.",
            )

            (request.rating ?: 5) <= 2 -> listOf(
                "Thank you for the honest feedback. We are sorry this visit fell short and would like to make it right.",
                "We appreciate you taking the time to tell us. Our team is reviewing what went wrong.",
                "Sorry we missed the mark. We would welcome the chance to speak with you directly.",
            )

            else -> listOf(
                "Thank you for the kind words. We are glad you enjoyed your visit and hope to see you again soon.",
                "We really appreciate you taking the time to share this. It made our team's day.",
                "Thanks for visiting $name. We are happy you had a good experience.",
            )
        }
        return DraftReplyResult(
            drafts = drafts,
            language = "en",
            warning = if (serious) {
                "This review may describe a serious incident. Do not speculate or admit fault; move the conversation to a private channel."
            } else {
                null
            },
            seriousAllegation = serious,
            model = "demo",
        )
    }
}
