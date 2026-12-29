package com.reviewhub.data.account

import com.reviewhub.domain.model.CapabilityState
import com.reviewhub.domain.model.FacebookPage
import com.reviewhub.domain.model.FacebookStatus
import com.reviewhub.domain.model.FacebookSyncFailure
import com.reviewhub.domain.model.FacebookSyncResult
import com.reviewhub.domain.model.FacebookSyncStatus
import com.reviewhub.domain.model.ManualAction
import com.reviewhub.domain.repository.FacebookRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/** Offline stand-in: demonstrates Page selection, sync and the reconnect banner. */
@Singleton
class DemoFacebookRepository @Inject constructor() : FacebookRepository {

    private val status = MutableStateFlow(
        FacebookStatus(
            connected = false,
            readCapability = CapabilityState.UNAVAILABLE,
            readReason = "Meta deprecated Recommendation fields for Graph v22.0 and later (error 12). Phase 0 did not run a real-Page test.",
            replyCapability = CapabilityState.UNAVAILABLE,
            replyReason = "No Graph recommendation reply operation is documented. Use Copy and open in Facebook.",
        ),
    )

    override fun observeStatus(): Flow<FacebookStatus> = status

    override suspend fun authUrl(): String = ""

    override suspend fun refreshPages(): FacebookStatus {
        val connected = FacebookStatus(
            connected = true,
            pages = listOf(
                FacebookPage("page-1", "Café Downtown", "Cafe", selected = true),
                FacebookPage("page-2", "Café Riverside", "Cafe"),
            ),
            readCapability = CapabilityState.UNAVAILABLE,
            readReason = status.value.readReason,
            replyCapability = CapabilityState.UNAVAILABLE,
            replyReason = status.value.replyReason,
            scopes = listOf("pages_show_list", "pages_read_user_content"),
        )
        status.value = connected
        return connected
    }

    override suspend fun setPages(pageIds: List<String>): FacebookStatus {
        val updated = status.value.copy(pages = status.value.pages.map { it.copy(selected = it.id in pageIds) })
        status.value = updated
        return updated
    }

    override suspend fun sync(): FacebookSyncResult {
        // Reading is unavailable for the current Graph contract, so the demo reports the
        // capability state instead of inventing recommendations.
        return FacebookSyncResult(
            status = FacebookSyncStatus.UNAVAILABLE,
            reason = status.value.readReason,
            failures = emptyList(),
        )
    }

    override suspend fun disconnect() {
        status.update { it.copy(connected = false, pages = emptyList(), needsReconnect = false) }
    }

    override suspend fun recordManualAction(reviewId: String, action: ManualAction) {
        // Demo data is local only.
    }
}
