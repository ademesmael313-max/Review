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
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

/** Calls the Facebook callables; capability states always come from the server. */
@Singleton
class HttpFacebookRepository @Inject constructor(
    private val callableClient: CallableClient,
) : FacebookRepository {

    private val status = MutableStateFlow(FacebookStatus())

    override fun observeStatus(): Flow<FacebookStatus> = status

    override suspend fun authUrl(): String {
        val result = callableClient.call("getFacebookAuthUrl")
        return result.optString("url")
    }

    override suspend fun refreshPages(): FacebookStatus {
        val result = callableClient.call("listFacebookPages")
        val current = status.value
        val updated = current.copy(
            connected = true,
            needsReconnect = result.optBoolean("needsReconnect"),
            pages = result.optJSONArray("pages").parsePages(),
        )
        status.value = updated
        return updated
    }

    override suspend fun setPages(pageIds: List<String>): FacebookStatus {
        val result = callableClient.call(
            "setFacebookPages",
            JSONObject().put("pageIds", JSONArray(pageIds)),
        )
        val updated = status.value.copy(pages = result.optJSONArray("pages").parsePages())
        status.value = updated
        return updated
    }

    override suspend fun sync(): FacebookSyncResult {
        val result = callableClient.call("syncFacebookReviews")
        val summary = FacebookSyncResult(
            status = when (result.optString("status")) {
                "synced" -> FacebookSyncStatus.SYNCED
                "not-connected" -> FacebookSyncStatus.NOT_CONNECTED
                else -> FacebookSyncStatus.UNAVAILABLE
            },
            synced = result.optInt("synced"),
            pages = result.optInt("pages"),
            reason = result.optString("reason").ifBlank { null },
            failures = result.optJSONArray("failures").parseFailures(),
        )
        refreshStatus()
        return summary
    }

    override suspend fun disconnect() {
        callableClient.call("disconnectFacebookAccount")
        status.value = FacebookStatus(
            readCapability = status.value.readCapability,
            readReason = status.value.readReason,
            replyCapability = status.value.replyCapability,
            replyReason = status.value.replyReason,
        )
    }

    override suspend fun recordManualAction(reviewId: String, action: ManualAction) {
        runCatching {
            callableClient.call(
                "recordFacebookManualAction",
                JSONObject()
                    .put("reviewId", reviewId)
                    .put("action", action.name.lowercase()),
            )
        }
    }

    suspend fun refreshStatus() {
        runCatching {
            val result = callableClient.call("facebookStatus")
            status.value = FacebookStatus(
                connected = result.optBoolean("connected"),
                needsReconnect = result.optBoolean("needsReconnect"),
                expiresAtEpochMillis = result.optLong("expiresAt"),
                pages = result.optJSONArray("pages").parsePages(),
                readCapability = result.optString("readCapability").toCapability(),
                readReason = result.optString("readReason"),
                replyCapability = result.optString("replyCapability").toCapability(),
                replyReason = result.optString("replyReason"),
                scopes = result.optJSONArray("scopes").parseStrings(),
            )
        }
    }

    private fun JSONArray?.parsePages(): List<FacebookPage> {
        val array = this ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            FacebookPage(
                id = item.optString("id"),
                name = item.optString("name"),
                category = item.optString("category").ifBlank { null },
                selected = item.optBoolean("selected"),
            )
        }
    }

    private fun JSONArray?.parseFailures(): List<FacebookSyncFailure> {
        val array = this ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            FacebookSyncFailure(pageId = item.optString("pageId"), reason = item.optString("reason"))
        }
    }

    private fun JSONArray?.parseStrings(): List<String> {
        val array = this ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            array.optString(index).ifBlank { null }
        }
    }

    private fun String.toCapability(): CapabilityState = when (lowercase()) {
        "confirmed" -> CapabilityState.CONFIRMED
        "needs-approval" -> CapabilityState.NEEDS_APPROVAL
        else -> CapabilityState.UNAVAILABLE
    }
}
