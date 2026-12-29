package com.reviewhub.domain.repository

import com.reviewhub.domain.model.AlertSettings
import kotlinx.coroutines.flow.Flow

interface AlertsRepository {
    fun observeSettings(): Flow<AlertSettings>
    suspend fun updateSettings(settings: AlertSettings): AlertSettings
    suspend fun registerDeviceToken(token: String)
    suspend fun unregisterDeviceToken(token: String)
}
