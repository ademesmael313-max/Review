package com.reviewhub.data.billing

import com.reviewhub.domain.model.Entitlement
import com.reviewhub.domain.model.Plan
import com.reviewhub.domain.model.PlanTier
import com.reviewhub.domain.model.PurchaseResult
import com.reviewhub.domain.model.PurchaseState
import com.reviewhub.domain.repository.BillingProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Offline plans so the billing screen works without a Play connection. */
@Singleton
class DemoBillingProvider @Inject constructor() : BillingProvider {

    private val entitlement = MutableStateFlow(
        Entitlement(
            tier = PlanTier.TRIAL,
            locations = 3,
            trialActive = true,
            expiresAtEpochMillis = System.currentTimeMillis() + 14L * 24 * 60 * 60 * 1000,
        ),
    )

    private val plans = listOf(
        Plan("reviewhub_locations_1", PlanTier.LOCATIONS_1, locations = 1, trialDays = 14, formattedPrice = "$9.99/mo"),
        Plan("reviewhub_locations_3", PlanTier.LOCATIONS_3, locations = 3, trialDays = 14, formattedPrice = "$19.99/mo"),
        Plan("reviewhub_locations_10", PlanTier.LOCATIONS_10, locations = 10, trialDays = 14, formattedPrice = "$49.99/mo"),
    )

    override fun observeEntitlement(): Flow<Entitlement> = entitlement

    override suspend fun loadPlans(): List<Plan> {
        delay(200)
        return plans
    }

    override suspend fun purchase(plan: Plan): PurchaseResult {
        delay(400)
        entitlement.value = Entitlement(
            tier = plan.tier,
            locations = plan.locations,
            trialActive = false,
            expiresAtEpochMillis = System.currentTimeMillis() + 30L * 24 * 60 * 60 * 1000,
            productId = plan.productId,
        )
        return PurchaseResult(PurchaseState.SUCCESS, entitlement = entitlement.value)
    }

    override suspend fun restore(): PurchaseResult {
        delay(200)
        return PurchaseResult(
            if (entitlement.value.isActive) PurchaseState.SUCCESS else PurchaseState.FAILED,
            message = if (entitlement.value.isActive) "Restored" else "No purchases found",
            entitlement = entitlement.value,
        )
    }

    override suspend fun refreshEntitlement(): Entitlement = entitlement.value
}
