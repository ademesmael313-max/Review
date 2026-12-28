package com.reviewhub.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.reviewhub.domain.model.ReviewFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

interface ReviewFilterStore {
    val selectedFilter: Flow<ReviewFilter>
    suspend fun setFilter(filter: ReviewFilter)
}

private val android.content.Context.reviewDataStore by preferencesDataStore(name = "review_settings")

@Singleton
class ReviewPreferenceStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : ReviewFilterStore {
    override val selectedFilter: Flow<ReviewFilter> = dataStore.data.map { preferences ->
        preferences[FILTER_KEY]
            ?.let(ReviewFilter::valueOf)
            ?: ReviewFilter.ALL
    }

    override suspend fun setFilter(filter: ReviewFilter) {
        dataStore.edit { preferences ->
            preferences[FILTER_KEY] = filter.name
        }
    }

    internal companion object {
        val FILTER_KEY = stringPreferencesKey("selected_review_filter")
    }
}

internal fun reviewDataStore(context: android.content.Context) = context.reviewDataStore
