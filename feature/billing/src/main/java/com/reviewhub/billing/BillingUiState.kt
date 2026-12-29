package com.reviewhub.billing

import com.reviewhub.domain.model.AlertSettings
import com.reviewhub.domain.model.Entitlement
import com.reviewhub.domain.model.Plan

data class BillingUiState(
    val plans: List<Plan> = emptyList(),
    val entitlement: Entitlement = Entitlement(),
    val alerts: AlertSettings = AlertSettings(),
    val isLoading: Boolean = true,
    val isPurchasing: Boolean = false,
    val message: String? = null,
    val errorMessage: String? = null,
)
