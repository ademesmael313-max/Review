package com.reviewhub.data.billing

import com.reviewhub.domain.model.AlertSettings
import com.reviewhub.domain.repository.AlertsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DemoAlertsRepository @Inject constructor() : AlertsRepository {

    private val settings = MutableStateFlow(AlertSettings())

    override fun observeSettings(): Flow<AlertSettings> = settings

    override suspend fun updateSettings(settings: AlertSettings): AlertSettings {
        this.settings.value = settings
        return settings
    }

    override suspend fun registerDeviceToken(token: String) = Unit

    override suspend fun unregisterDeviceToken(token: String) = Unit
}
