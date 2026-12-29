package com.reviewhub.data.account

import com.reviewhub.domain.model.AccountException
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Shared v2 callable-function client: attaches the Firebase ID token and unwraps `result`. */
@Singleton
class CallableClient @Inject constructor(
    private val functionsConfig: FunctionsConfig,
    private val idTokenProvider: suspend () -> String?,
) {
    suspend fun call(name: String, data: JSONObject = JSONObject()): JSONObject = withContext(Dispatchers.IO) {
        val token = idTokenProvider()
            ?: throw AccountException("Sign in again to continue.")
        val connection = (URL("${functionsConfig.baseUrl}/$name").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 30_000
            readTimeout = 60_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer $token")
        }
        try {
            connection.outputStream.use { output ->
                output.write(JSONObject().put("data", data).toString().toByteArray(Charsets.UTF_8))
            }
            val stream = if (connection.responseCode in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.use { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
            }.orEmpty()
            if (connection.responseCode !in 200..299) {
                val message = runCatching {
                    JSONObject(body).optJSONObject("error")?.optString("message")
                }.getOrNull()
                throw AccountException(message?.ifBlank { "The request failed (${connection.responseCode})." }
                    ?: "The request failed (${connection.responseCode}).")
            }
            JSONObject(body).optJSONObject("result") ?: JSONObject()
        } catch (error: AccountException) {
            throw error
        } catch (error: Exception) {
            throw AccountException("Could not reach the server. Check your connection.", error)
        } finally {
            connection.disconnect()
        }
    }
}
