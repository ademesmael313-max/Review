package com.reviewhub.domain.repository

import com.reviewhub.domain.model.ConnectedAccount
import com.reviewhub.domain.model.NotificationSettings
import com.reviewhub.domain.model.ReviewLocation
import com.reviewhub.domain.model.ThemePreference
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    fun observeTheme(): Flow<ThemePreference>
    suspend fun setTheme(preference: ThemePreference)

    fun observeNotifications(): Flow<NotificationSettings>
    suspend fun setNotifications(settings: NotificationSettings)

    fun observeAccounts(): Flow<List<ConnectedAccount>>
    suspend fun setAccountConnected(source: com.reviewhub.domain.model.ReviewSource, connected: Boolean)

    fun observeLocations(): Flow<List<ReviewLocation>>
}
