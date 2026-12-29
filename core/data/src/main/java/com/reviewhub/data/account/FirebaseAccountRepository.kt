package com.reviewhub.data.account

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.reviewhub.domain.model.AccountException
import com.reviewhub.domain.model.BusinessLocation
import com.reviewhub.domain.model.GoogleConnection
import com.reviewhub.domain.model.ReplyState
import com.reviewhub.domain.model.ReplyStatus
import com.reviewhub.domain.model.SignInResult
import com.reviewhub.domain.model.SignInUser
import com.reviewhub.domain.model.SyncSummary
import com.reviewhub.data.crash.CrashReporter
import com.reviewhub.data.crash.NoOpCrashReporter
import com.reviewhub.domain.repository.AccountRepository
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import javax.inject.Inject
import javax.inject.Singleton

data class FunctionsConfig(val projectId: String, val region: String = "us-central1") {
    val baseUrl: String
        get() = "https://$region-$projectId.cloudfunctions.net"
}

/**
 * Firebase-backed [AccountRepository]: Firebase Auth for identity, Cloud Functions for
 * everything Google related (OAuth tokens, sync, reply moderation).
 */
@Singleton
class FirebaseAccountRepository @Inject constructor(
    private val idTokenProvider: GoogleIdTokenProvider,
    private val functionsConfig: FunctionsConfig,
    private val crashReporter: CrashReporter = NoOpCrashReporter(),
) : AccountRepository {

    private val auth = FirebaseAuth.getInstance()
    private val connectionState = MutableStateFlow(GoogleConnection())
    private val locations = MutableStateFlow<List<BusinessLocation>>(emptyList())
    private val replyStates = MutableStateFlow<List<ReplyState>>(emptyList())

    /** Exposes the current Firebase ID token for shared callable clients. */
    suspend fun currentIdToken(): String? = auth.currentUser?.getIdToken(false)?.await()?.token

    override fun observeUser(): Flow<SignInUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val current = firebaseAuth.currentUser
            crashReporter.setUserId(current?.uid)
            trySend(
                current?.let {
                    SignInUser(
                        uid = it.uid,
                        email = it.email,
                        displayName = it.displayName,
                        photoUrl = it.photoUrl?.toString(),
                    )
                },
            )
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    override suspend fun signInWithGoogle(): SignInResult {
        val idToken = try {
            idTokenProvider.getIdToken()
        } catch (error: Exception) {
            return SignInResult.Failure(error.message ?: "Google sign-in failed.")
        }
        if (idToken.isNullOrBlank()) return SignInResult.Cancelled

        return try {
            val result = auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
            val user = result.user ?: return SignInResult.Failure("Firebase did not return a user.")
            refreshAccountStatus()
            SignInResult.Success(SignInUser(user.uid, user.email, user.displayName, user.photoUrl?.toString()))
        } catch (error: Exception) {
            Log.w(TAG, "Firebase sign-in failed", error)
            SignInResult.Failure(error.message ?: "Firebase sign-in failed.")
        }
    }

    override suspend fun signOut() {
        auth.signOut()
        connectionState.value = GoogleConnection()
        locations.value = emptyList()
        replyStates.value = emptyList()
    }

    override fun observeConnection(): Flow<GoogleConnection> = connectionState

    override suspend fun googleAuthUrl(): String {
        val result = call("getGoogleAuthUrl", JSONObject())
        return result.optString("url").ifBlank {
            throw AccountException("The backend did not return a consent URL.")
        }
    }

    override fun observeLocations(): Flow<List<BusinessLocation>> = locations

    override suspend fun refreshLocations(): List<BusinessLocation> {
        val result = call("listGoogleLocations", JSONObject())
        val parsed = result.optJSONArray("locations").parseLocations()
        locations.value = parsed
        return parsed
    }

    override suspend fun setLocations(locationIds: List<String>): List<BusinessLocation> {
        val result = call("setGoogleLocations", JSONObject().put("locationIds", JSONArray(locationIds)))
        val parsed = result.optJSONArray("locations").parseLocations()
        locations.value = parsed
        return parsed
    }

    override suspend fun syncReviews(): SyncSummary {
        val result = call("syncGoogleReviews", JSONObject())
        val summary = SyncSummary(
            synced = result.optInt("synced"),
            locations = result.optInt("locations"),
            pages = result.optInt("pages"),
            truncated = result.optBoolean("truncated"),
        )
        refreshReplyStates()
        return summary
    }

    override fun observeReplyStates(): Flow<List<ReplyState>> = replyStates

    override suspend fun submitReply(reviewId: String, comment: String): ReplyState {
        val result = call(
            "submitGoogleReply",
            JSONObject().put("reviewId", reviewId).put("comment", comment),
        )
        return result.toReplyState().also { upsertReplyState(it) }
    }

    override suspend fun updateReply(reviewId: String, comment: String): ReplyState {
        val result = call(
            "updateGoogleReply",
            JSONObject().put("reviewId", reviewId).put("comment", comment),
        )
        return result.toReplyState().also { upsertReplyState(it) }
    }

    override suspend fun deleteReply(reviewId: String): ReplyState {
        val result = call("deleteGoogleReply", JSONObject().put("reviewId", reviewId))
        return ReplyState(reviewId, ReplyStatus.PENDING).also {
            if (result.has("status")) upsertReplyState(result.toReplyState())
            else upsertReplyState(it)
        }
    }

    override suspend fun deleteAccount() {
        call("deleteAccount", JSONObject())
        auth.signOut()
        connectionState.value = GoogleConnection()
        locations.value = emptyList()
        replyStates.value = emptyList()
    }

    private suspend fun refreshAccountStatus() {
        runCatching {
            val result = call("getAccountStatus", JSONObject())
            connectionState.value = GoogleConnection(
                connected = result.optBoolean("connected"),
                accountEmail = result.optString("email").ifBlank { null },
                connectedAtEpochMillis = result.optLong("connectedAt"),
            )
            locations.value = result.optJSONArray("locations").parseLocations()
            replyStates.value = result.optJSONArray("replies").parseReplyStates()
        }.onFailure { Log.w(TAG, "Could not refresh account status", it) }
    }

    private suspend fun refreshReplyStates() {
        runCatching {
            val result = call("listGoogleReplyStates", JSONObject())
            replyStates.value = result.optJSONArray("replies").parseReplyStates()
        }.onFailure { Log.w(TAG, "Could not refresh reply states", it) }
    }

    private fun upsertReplyState(state: ReplyState) {
        replyStates.value = replyStates.value.filterNot { it.reviewId == state.reviewId } + state
    }

    /** Calls a v2 callable function and returns its `result` payload. */
    private suspend fun call(name: String, data: JSONObject): JSONObject {
        val idToken = auth.currentUser?.getIdToken(false)?.await()?.token
            ?: throw AccountException("Sign in again to continue.")
        val connection = (URL("${functionsConfig.baseUrl}/$name").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 30_000
            readTimeout = 60_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Authorization", "Bearer $idToken")
        }
        return try {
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

    private fun JSONArray?.parseLocations(): List<BusinessLocation> {
        val array = this ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            BusinessLocation(
                id = item.optString("id"),
                name = item.optString("locationName"),
                title = item.optString("title"),
                address = item.optString("address").ifBlank { null },
                selected = item.optBoolean("selected"),
            )
        }
    }

    private fun JSONArray?.parseReplyStates(): List<ReplyState> {
        val array = this ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            ReplyState(
                reviewId = item.optString("reviewId"),
                status = runCatching { ReplyStatus.valueOf(item.optString("status").uppercase()) }
                    .getOrDefault(ReplyStatus.PENDING),
                reason = item.optString("reason").ifBlank { null },
                replyComment = item.optString("replyComment").ifBlank { null },
                errorMessage = item.optString("errorMessage").ifBlank { null },
            )
        }
    }

    private fun JSONObject.toReplyState(): ReplyState = ReplyState(
        reviewId = optString("reviewId"),
        status = runCatching { ReplyStatus.valueOf(optString("status").uppercase()) }
            .getOrDefault(ReplyStatus.PENDING),
        reason = optString("reason").ifBlank { null },
        replyComment = optString("replyComment").ifBlank { null },
    )

    private companion object {
        const val TAG = "FirebaseAccountRepo"
    }
}
