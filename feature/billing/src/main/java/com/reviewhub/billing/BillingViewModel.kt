package com.reviewhub.billing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.reviewhub.domain.model.AlertSettings
import com.reviewhub.domain.model.Entitlement
import com.reviewhub.domain.model.PurchaseState
import com.reviewhub.domain.repository.AlertsRepository
import com.reviewhub.domain.repository.BillingProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BillingViewModel @Inject constructor(
    private val billingProvider: BillingProvider,
    private val alertsRepository: AlertsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BillingUiState())
    val uiState: StateFlow<BillingUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(billingProvider.observeEntitlement(), alertsRepository.observeSettings()) { entitlement, alerts ->
                entitlement to alerts
            }.collect { (entitlement, alerts) ->
                _uiState.update { it.copy(entitlement = entitlement, alerts = alerts) }
            }
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val plans = runCatching { billingProvider.loadPlans() }.getOrDefault(emptyList())
            val entitlement = runCatching { billingProvider.refreshEntitlement() }
                .getOrDefault(_uiState.value.entitlement)
            _uiState.update { it.copy(plans = plans, entitlement = entitlement, isLoading = false) }
        }
    }

    fun onSubscribe(planId: String) {
        val plan = _uiState.value.plans.firstOrNull { it.productId == planId } ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isPurchasing = true, errorMessage = null) }
            val result = runCatching { billingProvider.purchase(plan) }
                .getOrElse { error ->
                    com.reviewhub.domain.model.PurchaseResult(PurchaseState.FAILED, error.message)
                }
            _uiState.update { state ->
                when (result.state) {
                    PurchaseState.SUCCESS -> state.copy(isPurchasing = false, message = "Subscription active")
                    PurchaseState.CANCELLED -> state.copy(isPurchasing = false, message = "Purchase cancelled")
                    PurchaseState.PENDING -> state.copy(isPurchasing = false, message = "Purchase is still processing")
                    else -> state.copy(
                        isPurchasing = false,
                        errorMessage = result.message ?: "Purchase failed",
                    )
                }
            }
        }
    }

    fun onRestore() {
        viewModelScope.launch {
            val result = runCatching { billingProvider.restore() }
                .getOrElse { error ->
                    com.reviewhub.domain.model.PurchaseResult(PurchaseState.FAILED, error.message)
                }
            _uiState.update { state ->
                if (result.state == PurchaseState.SUCCESS) {
                    state.copy(message = "Purchases restored")
                } else {
                    state.copy(errorMessage = result.message ?: "No purchases found")
                }
            }
        }
    }

    fun onAlertsChanged(settings: AlertSettings) {
        viewModelScope.launch {
            runCatching { alertsRepository.updateSettings(settings) }
                .onSuccess { _uiState.update { it.copy(alerts = it.alerts, message = "Alert settings saved") } }
                .onFailure { error -> _uiState.update { it.copy(errorMessage = error.message) } }
        }
    }

    fun onMessageShown() = _uiState.update { it.copy(message = null) }

    fun onErrorShown() = _uiState.update { it.copy(errorMessage = null) }

    fun trialDaysLeft(entitlement: Entitlement): Long {
        if (!entitlement.trialActive || entitlement.expiresAtEpochMillis <= 0L) return 0
        val millis = entitlement.expiresAtEpochMillis - System.currentTimeMillis()
        return (millis / (24 * 60 * 60 * 1000)).coerceAtLeast(0)
    }
}
