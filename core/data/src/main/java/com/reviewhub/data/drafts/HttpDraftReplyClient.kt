package com.reviewhub.data.drafts

import com.reviewhub.domain.model.DraftReplyException
import com.reviewhub.domain.model.DraftReplyRequest
import com.reviewhub.domain.model.DraftReplyResult
import com.reviewhub.domain.repository.DraftReplyClient
import com.reviewhub.domain.repository.DraftReplyConfig
import org.json.JSONObject
import java.io.BufferedReader
import java.io.IOException
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Calls the ReviewHub `draftReply` callable Cloud Function. Auth and App Check tokens are
 * attached by [DraftReplyConfig]; the function enforces both again on the server.
 */
class HttpDraftReplyClient @Inject constructor(
    private val config: DraftReplyConfig,
) : DraftReplyClient {

    override suspend fun draft(request: DraftReplyRequest): DraftReplyResult = withContext(Dispatchers.IO) {
        val endpoint = config.endpoint?.takeIf { it.isNotBlank() }
            ?: throw DraftReplyException("Draft replies are not configured in this build.")

        val payload = JSONObject().apply {
            put("data", JSONObject().apply {
                put("reviewText", request.reviewText)
                if (request.rating == null) put("rating", JSONObject.NULL) else put("rating", request.rating)
                put("businessName", request.businessName)
                put("tone", request.tone.apiValue)
                put("ownerNotes", request.ownerNotes)
                request.languageHint?.let { put("languageHint", it) }
            })
        }

        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 30_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            config.idToken()?.let { setRequestProperty("Authorization", "Bearer $it") }
            config.appCheckToken()?.let { setRequestProperty("X-Firebase-AppCheck", it) }
        }

        try {
            connection.outputStream.use { output ->
                output.write(payload.toString().toByteArray(Charsets.UTF_8))
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.use { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
            }.orEmpty()

            if (code !in 200..299) {
                throw DraftReplyException(parseError(body) ?: "Draft replies failed ($code).")
            }

            val root = JSONObject(body)
            val result = root.optJSONObject("result")
                ?: throw DraftReplyException("Draft replies returned an unexpected response.")
            val drafts = result.optJSONArray("drafts")
                ?.let { array -> (0 until array.length()).map { array.optString(it, "") }.filter { it.isNotBlank() } }
                ?: emptyList()
            if (drafts.size < 3) {
                throw DraftReplyException("Draft replies returned fewer than three drafts.")
            }
            return DraftReplyResult(
                drafts = drafts,
                language = result.optString("language", "en"),
                warning = result.optString("warning", "").takeIf { it.isNotBlank() },
                seriousAllegation = result.optBoolean("seriousAllegation", false),
                model = result.optString("model", ""),
            )
        } catch (error: IOException) {
            throw DraftReplyException("Draft replies could not reach the server. Check your connection.", error)
        } finally {
            connection.disconnect()
        }
    }

    private fun parseError(body: String): String? = runCatching {
        val error = JSONObject(body).optJSONObject("error") ?: return null
        val message = error.optString("message", "")
        val status = error.optString("status", "")
        if (message.isBlank()) return null
        return if (status.isBlank()) message else "$message ($status)"
    }.getOrNull()

}

