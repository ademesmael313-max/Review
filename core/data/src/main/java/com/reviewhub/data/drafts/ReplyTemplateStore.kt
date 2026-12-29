package com.reviewhub.data.drafts

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.reviewhub.domain.model.ReplyTemplate
import com.reviewhub.domain.model.ReplyTone
import com.reviewhub.domain.repository.ReplyTemplateRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReplyTemplateStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : ReplyTemplateRepository {

    override fun observeTemplates(): Flow<List<ReplyTemplate>> = dataStore.data.map { preferences ->
        val raw = preferences[TEMPLATES_KEY].orEmpty()
        if (raw.isBlank()) emptyList() else decode(raw)
    }

    override suspend fun saveTemplate(template: ReplyTemplate) {
        dataStore.edit { preferences ->
            val current = decode(preferences[TEMPLATES_KEY].orEmpty()).toMutableList()
            val withoutDuplicate = current.filterNot { it.id == template.id }
            val updated = (withoutDuplicate + template).takeLast(MAX_TEMPLATES)
            preferences[TEMPLATES_KEY] = encode(updated)
        }
    }

    override suspend fun deleteTemplate(templateId: String) {
        dataStore.edit { preferences ->
            val current = decode(preferences[TEMPLATES_KEY].orEmpty())
            preferences[TEMPLATES_KEY] = encode(current.filterNot { it.id == templateId })
        }
    }

    private fun decode(raw: String): List<ReplyTemplate> = runCatching {
        val array = JSONArray(raw)
        (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            ReplyTemplate(
                id = item.optString("id"),
                text = item.optString("text"),
                tone = runCatching { ReplyTone.valueOf(item.optString("tone")) }
                    .getOrDefault(ReplyTone.WARM),
                createdAtEpochMillis = item.optLong("createdAt", 0L),
            )
        }.filter { it.id.isNotBlank() && it.text.isNotBlank() }
    }.getOrDefault(emptyList())

    private fun encode(templates: List<ReplyTemplate>): String {
        val array = JSONArray()
        templates.forEach { template ->
            array.put(
                JSONObject()
                    .put("id", template.id)
                    .put("text", template.text)
                    .put("tone", template.tone.name)
                    .put("createdAt", template.createdAtEpochMillis),
            )
        }
        return array.toString()
    }

    private companion object {
        val TEMPLATES_KEY = stringPreferencesKey("reply_templates")
        const val MAX_TEMPLATES = 50
    }
}
