package com.reviewhub.accounts

import com.reviewhub.domain.model.BusinessLocation
import com.reviewhub.domain.model.FacebookStatus
import com.reviewhub.domain.model.GoogleConnection
import com.reviewhub.domain.model.ReplyState
import com.reviewhub.domain.model.SignInUser

data class AccountsUiState(
    val user: SignInUser? = null,
    val connection: GoogleConnection = GoogleConnection(),
    val locations: List<BusinessLocation> = emptyList(),
    val replyStates: List<ReplyState> = emptyList(),
    val facebook: FacebookStatus = FacebookStatus(),
    val isBusy: Boolean = false,
    val message: String? = null,
    val errorMessage: String? = null,
    val isLoaded: Boolean = false,
) {
    val selectedLocationIds: List<String>
        get() = locations.filter { it.selected }.map { it.id }
}
