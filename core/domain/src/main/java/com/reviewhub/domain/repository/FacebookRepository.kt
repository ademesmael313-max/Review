package com.reviewhub.domain.repository

import com.reviewhub.domain.model.FacebookStatus
import com.reviewhub.domain.model.FacebookSyncResult
import com.reviewhub.domain.model.ManualAction
import kotlinx.coroutines.flow.Flow

/**
 * Facebook Login for Business, Page selection, recommendation sync and the copy/open
 * fallback. Recommendation reading and replying are capability-gated on the server.
 */
interface FacebookRepository {
    fun observeStatus(): Flow<FacebookStatus>

    /** Returns the Facebook consent URL, or an empty string in demo mode. */
    suspend fun authUrl(): String

    suspend fun refreshPages(): FacebookStatus
    suspend fun setPages(pageIds: List<String>): FacebookStatus
    suspend fun sync(): FacebookSyncResult
    suspend fun disconnect()

    /** Records that the owner copied or opened a recommendation; never marks a reply posted. */
    suspend fun recordManualAction(reviewId: String, action: ManualAction)
}
