package com.reviewhub.data.billing

import com.reviewhub.data.account.CallableClient
import com.reviewhub.domain.model.AlertSettings
import com.reviewhub.domain.repository.AlertsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

/** Quiet hours and digest switches live on the server so the scheduler can honour them. */
@Singleton
class HttpAlertsRepository @Inject constructor(
    private val callableClient: CallableClient,
) : AlertsRepository {

    private val settings = MutableStateFlow(AlertSettings())

    override fun observeSettings(): Flow<AlertSettings> = settings

    override suspend fun updateSettings(settings: AlertSettings): AlertSettings {
        val result = callableClient.call(
            "saveAlertSettings",
            JSONObject()
                .put("pushEnabled", settings.pushEnabled)
                .put("badReviewAlerts", settings.badReviewAlerts)
                .put("weeklyDigest", settings.weeklyDigest)
                .put("quietHoursEnabled", settings.quietHoursEnabled)
                .put("quietStartHour", settings.quietStartHour)
                .put("quietEndHour", settings.quietEndHour)
                .put("timeZone", settings.timeZone),
        )
        val updated = parse(result.optJSONObject("prefs")) ?: settings
        this.settings.value = updated
        return updated
    }

    override suspend fun registerDeviceToken(token: String) {
        runCatching {
            callableClient.call("registerPushToken", JSONObject().put("token", token).put("platform", "android"))
        }
    }

    override suspend fun unregisterDeviceToken(token: String) {
        runCatching {
            callableClient.call("unregisterPushToken", JSONObject().put("token", token))
        }
    }

    suspend fun load(): AlertSettings {
        val result = callableClient.call("alertSettings")
        val loaded = parse(result.optJSONObject("prefs")) ?: AlertSettings()
        settings.value = loaded
        return loaded
    }

    private fun parse(json: JSONObject?): AlertSettings? {
        json ?: return null
        return AlertSettings(
            pushEnabled = json.optBoolean("pushEnabled", true),
            badReviewAlerts = json.optBoolean("badReviewAlerts", true),
            weeklyDigest = json.optBoolean("weeklyDigest", true),
            quietHoursEnabled = json.optBoolean("quietHoursEnabled", false),
            quietStartHour = json.optInt("quietStartHour", 22),
            quietEndHour = json.optInt("quietEndHour", 7),
            timeZone = json.optString("timeZone", "UTC"),
        )
    }
}
