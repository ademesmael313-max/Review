package com.reviewhub.reviewdetail

import com.reviewhub.domain.model.FacebookStatus
import com.reviewhub.domain.model.FacebookSyncResult
import com.reviewhub.domain.model.ManualAction
import com.reviewhub.domain.repository.FacebookRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Minimal Facebook stand-in for review detail tests. */
class FakeFacebookRepository : FacebookRepository {

    val manualActions = mutableListOf<Pair<String, ManualAction>>()
    private val status = MutableStateFlow(FacebookStatus())

    override fun observeStatus(): Flow<FacebookStatus> = status.map { it }

    override suspend fun authUrl(): String = ""

    override suspend fun refreshPages(): FacebookStatus = status.value

    override suspend fun setPages(pageIds: List<String>): FacebookStatus = status.value

    override suspend fun sync(): FacebookSyncResult = FacebookSyncResult(
        status = com.reviewhub.domain.model.FacebookSyncStatus.UNAVAILABLE,
    )

    override suspend fun disconnect() {
        status.value = FacebookStatus()
    }

    override suspend fun recordManualAction(reviewId: String, action: ManualAction) {
        manualActions += reviewId to action
    }
}
