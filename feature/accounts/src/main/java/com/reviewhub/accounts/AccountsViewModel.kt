package com.reviewhub.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reviewhub.domain.model.BusinessLocation
import com.reviewhub.domain.model.ReplyState
import com.reviewhub.domain.model.SignInResult
import com.reviewhub.domain.model.CapabilityState
import com.reviewhub.domain.model.FacebookPage
import com.reviewhub.domain.model.FacebookStatus
import com.reviewhub.domain.repository.AccountRepository
import com.reviewhub.domain.repository.FacebookRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AccountsViewModel @Inject constructor(
    private val accountRepository: AccountRepository,
    private val facebookRepository: FacebookRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AccountsUiState())
    val uiState: StateFlow<AccountsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                accountRepository.observeUser(),
                accountRepository.observeConnection(),
                accountRepository.observeLocations(),
                accountRepository.observeReplyStates(),
                facebookRepository.observeStatus(),
            ) { user, connection, locations, replies, facebook ->
                AccountsUiState(
                    user = user,
                    connection = connection,
                    locations = locations,
                    replyStates = replies,
                    facebook = facebook,
                    isLoaded = true,
                )
            }.collect { state ->
                val previous = _uiState.value
                _uiState.value = state.copy(
                    isBusy = previous.isBusy,
                    message = previous.message,
                    errorMessage = previous.errorMessage,
                )
            }
        }
    }

    fun onSignIn() = run("sign-in") {
        when (val result = accountRepository.signInWithGoogle()) {
            is SignInResult.Success -> _uiState.update { it.copy(message = "Signed in as ${result.user.email ?: result.user.uid}") }
            SignInResult.Cancelled -> Unit
            is SignInResult.Failure -> _uiState.update { it.copy(errorMessage = result.message) }
        }
    }

    fun onSignOut() = run("sign-out") {
        accountRepository.signOut()
        _uiState.update { it.copy(message = "Signed out") }
    }

    fun onConnect() = run("connect") {
        val url = accountRepository.googleAuthUrl()
        _uiState.update {
            it.copy(
                message = url.ifBlank { "Demo mode: configure Firebase to connect Google." },
            )
        }
    }

    fun onRefreshLocations() = run("locations") {
        val locations = accountRepository.refreshLocations()
        _uiState.update { it.copy(message = "${locations.size} locations found") }
    }

    fun onLocationToggled(location: BusinessLocation, selected: Boolean) {
        val current = _uiState.value.selectedLocationIds
        val updated = if (selected) current + location.id else current - location.id
        run("locations") {
            _uiState.update { state ->
                state.copy(locations = accountRepository.setLocations(updated))
            }
        }
    }

    fun onSync() = run("sync") {
        val summary = accountRepository.syncReviews()
        _uiState.update { state ->
            state.copy(
                message = buildString {
                    append("Synced ${summary.synced} reviews across ${summary.locations} locations")
                    if (summary.truncated) append(" — more pages available, sync again")
                },
            )
        }
    }

    fun onReplySubmitted(reviewId: String, comment: String) = run("reply") {
        val state = accountRepository.submitReply(reviewId, comment)
        _uiState.update { current ->
            current.copy(
                message = when (state.status) {
                    com.reviewhub.domain.model.ReplyStatus.APPROVED -> "Reply posted to Google"
                    com.reviewhub.domain.model.ReplyStatus.REJECTED -> state.reason ?: "Reply rejected"
                    com.reviewhub.domain.model.ReplyStatus.PENDING -> "Reply is pending"
                },
            )
        }
    }

    fun onReplyDeleted(reviewId: String) = run("delete") {
        accountRepository.deleteReply(reviewId)
        _uiState.update { it.copy(message = "Reply deleted") }
    }

    fun onFacebookConnect() = run("facebook-connect") {
        val url = facebookRepository.authUrl()
        _uiState.update { it.copy(message = url.ifBlank { "Demo mode: configure Firebase to connect Facebook." }) }
    }

    fun onFacebookRefresh() = run("facebook-pages") {
        val status = facebookRepository.refreshPages()
        _uiState.update { it.copy(message = "${status.pages.size} Pages found") }
    }

    fun onFacebookPageToggled(page: FacebookPage, selected: Boolean) {
        val current = _uiState.value.facebook.pages.filter { it.selected }.map { it.id }
        val updated = if (selected) current + page.id else current - page.id
        run("facebook-pages") {
            facebookRepository.setPages(updated)
        }
    }

    fun onFacebookSync() = run("facebook-sync") {
        val result = facebookRepository.sync()
        _uiState.update { state ->
            val message = when (result.status.name) {
                "SYNCED" -> buildString {
                    append("Synced ${result.synced} recommendations across ${result.pages} Pages")
                    if (result.failures.isNotEmpty()) {
                        append(" — ${result.failures.size} Page(s) failed")
                    }
                }
                "UNAVAILABLE" -> result.reason ?: state.facebook.readReason
                else -> result.reason ?: "Connect Facebook first"
            }
            state.copy(message = message)
        }
    }

    fun onFacebookDisconnect() = run("facebook-disconnect") {
        facebookRepository.disconnect()
        _uiState.update { it.copy(message = "Facebook disconnected") }
    }

    fun capabilityLabel(state: CapabilityState): String = when (state) {
        CapabilityState.CONFIRMED -> "Available"
        CapabilityState.NEEDS_APPROVAL -> "Needs approval"
        CapabilityState.UNAVAILABLE -> "Unavailable"
    }

    fun onDeleteAccount() = run("delete-account") {
        accountRepository.deleteAccount()
        _uiState.update { it.copy(message = "Account deleted") }
    }

    fun onMessageShown() = _uiState.update { it.copy(message = null) }

    fun onErrorShown() = _uiState.update { it.copy(errorMessage = null) }

    private fun run(label: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, errorMessage = null) }
            try {
                block()
            } catch (error: Exception) {
                _uiState.update { it.copy(errorMessage = error.message ?: "$label failed") }
            } finally {
                _uiState.update { it.copy(isBusy = false) }
            }
        }
    }
}
