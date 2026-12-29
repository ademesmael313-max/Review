package com.reviewhub.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.reviewhub.domain.model.ConnectionState
import com.reviewhub.domain.model.DemoScenario
import com.reviewhub.domain.model.InboxFilters
import com.reviewhub.domain.model.RatingBand
import com.reviewhub.domain.model.ReviewFilter
import com.reviewhub.domain.model.ReviewSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

interface ReviewPreferences {
    val filter: Flow<ReviewFilter>
    val inboxFilters: Flow<InboxFilters>
    val scenario: Flow<DemoScenario>
    val connectionState: Flow<ConnectionState>
    suspend fun setFilter(filter: ReviewFilter)
    suspend fun setInboxFilters(filters: InboxFilters)
    suspend fun setScenario(scenario: DemoScenario)
}

@Singleton
class ReviewPreferenceStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : ReviewPreferences {

    override val filter: Flow<ReviewFilter> = dataStore.data.map { preferences ->
        preferences[FILTER_KEY]
            ?.let { value -> ReviewFilter.entries.firstOrNull { it.name == value } }
            ?: ReviewFilter.ALL
    }

    override val inboxFilters: Flow<InboxFilters> = dataStore.data.map { preferences ->
        InboxFilters(
            source = preferences[SOURCE_KEY]
                ?.takeIf { it.isNotEmpty() }
                ?.let { value -> ReviewSource.entries.firstOrNull { it.name == value } },
            locationId = preferences[LOCATION_KEY]?.takeIf { it.isNotEmpty() },
            ratingBand = preferences[RATING_BAND_KEY]
                ?.takeIf { it.isNotEmpty() }
                ?.let { value -> RatingBand.entries.firstOrNull { it.name == value } },
            unansweredOnly = preferences[UNANSWERED_KEY] ?: false,
        )
    }

    override val scenario: Flow<DemoScenario> = dataStore.data.map { preferences ->
        preferences[SCENARIO_KEY]
            ?.let { value -> DemoScenario.entries.firstOrNull { it.name == value } }
            ?: DemoScenario.NORMAL
    }

    override val connectionState: Flow<ConnectionState> = scenario.map { scenario ->
        if (scenario == DemoScenario.OFFLINE) ConnectionState.OFFLINE else ConnectionState.ONLINE
    }

    override suspend fun setFilter(filter: ReviewFilter) {
        dataStore.edit { preferences -> preferences[FILTER_KEY] = filter.name }
    }

    override suspend fun setInboxFilters(filters: InboxFilters) {
        dataStore.edit { preferences ->
            preferences[SOURCE_KEY] = filters.source?.name.orEmpty()
            preferences[LOCATION_KEY] = filters.locationId.orEmpty()
            preferences[RATING_BAND_KEY] = filters.ratingBand?.name.orEmpty()
            preferences[UNANSWERED_KEY] = filters.unansweredOnly
        }
    }

    override suspend fun setScenario(scenario: DemoScenario) {
        dataStore.edit { preferences -> preferences[SCENARIO_KEY] = scenario.name }
    }

    private companion object {
        val FILTER_KEY = stringPreferencesKey("review_filter")
        val SOURCE_KEY = stringPreferencesKey("inbox_source")
        val LOCATION_KEY = stringPreferencesKey("inbox_location")
        val RATING_BAND_KEY = stringPreferencesKey("inbox_rating_band")
        val UNANSWERED_KEY = booleanPreferencesKey("inbox_unanswered")
        val SCENARIO_KEY = stringPreferencesKey("demo_scenario")
    }
}

private val android.content.Context.reviewDataStore by preferencesDataStore(name = "review_settings")

internal fun reviewDataStore(context: android.content.Context) = context.reviewDataStore
