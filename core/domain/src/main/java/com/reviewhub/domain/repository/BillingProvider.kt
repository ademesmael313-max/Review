package com.reviewhub.domain.repository

import com.reviewhub.domain.model.Entitlement
import com.reviewhub.domain.model.Plan
import com.reviewhub.domain.model.PurchaseResult
import kotlinx.coroutines.flow.Flow

/**
 * Subscription access. The Play implementation owns the BillingClient; the demo
 * implementation keeps the UI usable without a store connection.
 */
interface BillingProvider {
    fun observeEntitlement(): Flow<Entitlement>
    suspend fun loadPlans(): List<Plan>
    suspend fun purchase(plan: Plan): PurchaseResult
    suspend fun restore(): PurchaseResult
    suspend fun refreshEntitlement(): Entitlement
}
