package com.reviewhub.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.reviewhub.domain.model.ConnectedAccount
import com.reviewhub.domain.model.NotificationSettings
import com.reviewhub.domain.model.ReviewLocation
import com.reviewhub.domain.model.ReviewLocations
import com.reviewhub.domain.model.ReviewSource
import com.reviewhub.domain.repository.SettingsRepository
import com.reviewhub.domain.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    override fun observeTheme(): Flow<ThemePreference> = dataStore.data.map { preferences ->
        preferences[THEME_KEY]
            ?.let { value -> ThemePreference.entries.firstOrNull { it.name == value } }
            ?: ThemePreference.SYSTEM
    }

    override suspend fun setTheme(preference: ThemePreference) {
        dataStore.edit { preferences -> preferences[THEME_KEY] = preference.name }
    }

    override fun observeNotifications(): Flow<NotificationSettings> = dataStore.data.map { preferences ->
        NotificationSettings(
            pushEnabled = preferences[PUSH_KEY] ?: true,
            lowRatingAlerts = preferences[LOW_RATING_KEY] ?: true,
            weeklyDigest = preferences[DIGEST_KEY] ?: false,
        )
    }

    override suspend fun setNotifications(settings: NotificationSettings) {
        dataStore.edit { preferences ->
            preferences[PUSH_KEY] = settings.pushEnabled
            preferences[LOW_RATING_KEY] = settings.lowRatingAlerts
            preferences[DIGEST_KEY] = settings.weeklyDigest
        }
    }

    override fun observeAccounts(): Flow<List<ConnectedAccount>> = dataStore.data.map { preferences ->
        val googleConnected = preferences[GOOGLE_CONNECTED_KEY] ?: true
        val facebookConnected = preferences[FACEBOOK_CONNECTED_KEY] ?: true
        listOf(
            ConnectedAccount(ReviewSource.GOOGLE, "ReviewHub Café", googleConnected),
            ConnectedAccount(ReviewSource.FACEBOOK, "ReviewHub Café", facebookConnected),
        )
    }

    override suspend fun setAccountConnected(source: ReviewSource, connected: Boolean) {
        dataStore.edit { preferences ->
            when (source) {
                ReviewSource.GOOGLE -> preferences[GOOGLE_CONNECTED_KEY] = connected
                ReviewSource.FACEBOOK -> preferences[FACEBOOK_CONNECTED_KEY] = connected
            }
        }
    }

    override fun observeLocations(): Flow<List<ReviewLocation>> =
        kotlinx.coroutines.flow.flowOf(ReviewLocations.all)

    private companion object {
        val THEME_KEY = stringPreferencesKey("theme_preference")
        val PUSH_KEY = booleanPreferencesKey("notifications_push")
        val LOW_RATING_KEY = booleanPreferencesKey("notifications_low_rating")
        val DIGEST_KEY = booleanPreferencesKey("notifications_digest")
        val GOOGLE_CONNECTED_KEY = booleanPreferencesKey("account_google_connected")
        val FACEBOOK_CONNECTED_KEY = booleanPreferencesKey("account_facebook_connected")
    }
}
