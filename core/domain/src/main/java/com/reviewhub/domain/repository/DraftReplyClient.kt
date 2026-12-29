package com.reviewhub.domain.repository

import com.reviewhub.domain.model.DraftReplyRequest
import com.reviewhub.domain.model.DraftReplyResult
import com.reviewhub.domain.model.ReplyTemplate
import kotlinx.coroutines.flow.Flow

interface DraftReplyClient {
    suspend fun draft(request: DraftReplyRequest): DraftReplyResult
}

interface ReplyTemplateRepository {
    fun observeTemplates(): Flow<List<ReplyTemplate>>
    suspend fun saveTemplate(template: ReplyTemplate)
    suspend fun deleteTemplate(templateId: String)
}

/**
 * Endpoint and auth providers for the callable Cloud Function. The app supplies these; the
 * demo build leaves the endpoint blank and uses canned drafts.
 */
interface DraftReplyConfig {
    val endpoint: String?
    suspend fun idToken(): String?
    suspend fun appCheckToken(): String?
}
