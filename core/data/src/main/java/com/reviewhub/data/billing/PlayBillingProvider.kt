package com.reviewhub.data.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.reviewhub.data.account.CallableClient
import com.reviewhub.domain.model.Entitlement
import com.reviewhub.domain.model.Plan
import com.reviewhub.domain.model.PlanTier
import com.reviewhub.domain.model.PurchaseResult
import com.reviewhub.domain.model.PurchaseState
import com.reviewhub.domain.repository.BillingProvider
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * Google Play Billing. Product ids and tiers come from the server's store configuration;
 * Play supplies the localized prices. Every purchase is verified server-side before the
 * entitlement is granted.
 */
@Singleton
class PlayBillingProvider @Inject constructor(
    @ApplicationContext private val context: Context,
    private val callableClient: CallableClient,
) : BillingProvider {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val entitlement = MutableStateFlow(Entitlement())
    @Volatile private var activity: Activity? = null

    private val purchasesUpdatedListener = PurchasesUpdatedListener { result, purchases ->
        val pending = pendingPurchase
        pendingPurchase = null
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                val purchase = purchases?.firstOrNull()
                if (purchase == null) {
                    pending?.complete(PurchaseResult(PurchaseState.FAILED, "Play returned no purchase."))
                } else {
                    verifyAndComplete(purchase, pending)
                }
            }

            BillingClient.BillingResponseCode.USER_CANCELED ->
                pending?.complete(PurchaseResult(PurchaseState.CANCELLED, "Purchase cancelled."))

            else ->
                pending?.complete(
                    PurchaseResult(PurchaseState.FAILED, "Play returned ${result.responseCode}."),
                )
        }
    }

    @Volatile private var pendingPurchase: kotlinx.coroutines.CompletableDeferred<PurchaseResult>? = null

    private val client: BillingClient by lazy {
        BillingClient.newBuilder(context)
            .setListener(purchasesUpdatedListener)
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder()
                    .enableOneTimeProducts()
                    .build(),
            )
            .build()
    }

    fun attachActivity(activity: Activity) {
        this.activity = activity
    }

    fun detachActivity(activity: Activity) {
        if (this.activity === activity) this.activity = null
    }

    override fun observeEntitlement(): Flow<Entitlement> = entitlement

    override suspend fun loadPlans(): List<Plan> {
        val productIds = queryProductIds()
        if (productIds.isEmpty()) return emptyList()
        val details = queryProductDetails(productIds.map { it.productId })
        return productIds.mapNotNull { product ->
            val offer = details[product.productId]?.firstOrNull()?.subscriptionOfferDetails?.firstOrNull()
            Plan(
                productId = product.productId,
                tier = product.tier,
                locations = product.locations,
                trialDays = product.trialDays,
                formattedPrice = offer?.pricingPhases?.pricingPhaseList?.firstOrNull()?.formattedPrice,
                offerToken = offer?.offerToken,
            )
        }
    }

    override suspend fun purchase(plan: Plan): PurchaseResult {
        val host = activity ?: return PurchaseResult(PurchaseState.FAILED, "Open the screen to continue.")
        connect()
        val details = queryProductDetails(listOf(plan.productId))[plan.productId]?.firstOrNull()
            ?: return PurchaseResult(PurchaseState.FAILED, "This plan is not available in your country.")
        val offerToken = plan.offerToken
            ?: details.subscriptionOfferDetails?.firstOrNull()?.offerToken
            ?: return PurchaseResult(PurchaseState.FAILED, "No subscription offer is available.")

        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offerToken)
            .build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .build()

        val deferred = kotlinx.coroutines.CompletableDeferred<PurchaseResult>()
        pendingPurchase = deferred
        val result = client.launchBillingFlow(host, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            pendingPurchase = null
            return PurchaseResult(PurchaseState.FAILED, "Play could not start the purchase (${result.responseCode}).")
        }
        return withTimeoutOrNull(PURCHASE_TIMEOUT_MS) { deferred.await() }
            ?: PurchaseResult(PurchaseState.PENDING, "Purchase is still processing.")
    }

    override suspend fun restore(): PurchaseResult {
        val refreshed = refreshEntitlement()
        return if (refreshed.isActive) {
            PurchaseResult(PurchaseState.SUCCESS, "Restored", refreshed)
        } else {
            PurchaseResult(PurchaseState.FAILED, "No active subscription found", refreshed)
        }
    }

    override suspend fun refreshEntitlement(): Entitlement {
        connect()
        queryOwnedPurchases()
        return runCatching {
            parseEntitlement(callableClient.call("billingEntitlement")).also { entitlement.value = it }
        }.getOrElse { error ->
            Log.w(TAG, "Could not refresh entitlement", error)
            entitlement.value
        }
    }

    private fun verifyAndComplete(
        purchase: Purchase,
        pending: kotlinx.coroutines.CompletableDeferred<PurchaseResult>?,
    ) {
        scope.launch {
            val productId = purchase.products.firstOrNull().orEmpty()
            val verified = runCatching {
                val response = callableClient.call(
                    "verifyPlayPurchase",
                    JSONObject()
                        .put("purchaseToken", purchase.purchaseToken)
                        .put("productId", productId),
                )
                parseEntitlement(response.optJSONObject("entitlement"))
            }.getOrElse { error ->
                Log.w(TAG, "Purchase verification failed", error)
                null
            }
            if (verified == null) {
                pending?.complete(
                    PurchaseResult(PurchaseState.FAILED, "Google Play could not verify this purchase. Try again."),
                )
            } else {
                entitlement.value = verified
                pending?.complete(PurchaseResult(PurchaseState.SUCCESS, entitlement = verified))
            }
        }
    }

    private suspend fun queryProductIds(): List<ProductConfig> {
        val result = callableClient.call("billingPlans")
        val array = result.optJSONArray("plans") ?: JSONArray()
        return (0 until array.length()).mapNotNull { index ->
            val item = array.optJSONObject(index) ?: return@mapNotNull null
            ProductConfig(
                productId = item.optString("productId"),
                tier = runCatching { PlanTier.valueOf(item.optString("tier").uppercase()) }
                    .getOrDefault(PlanTier.LOCATIONS_1),
                locations = item.optInt("locations", 1),
                trialDays = item.optInt("trialDays", 14),
            )
        }
    }

    private suspend fun queryProductDetails(productIds: List<String>): Map<String, List<ProductDetails>> {
        connect()
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                productIds.map { id ->
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(id)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build()
                },
            )
            .build()
        return suspendCancellableCoroutine { continuation ->
            client.queryProductDetailsAsync(params) { _, detailsResult ->
                continuation.resume(detailsResult.productDetailsList.groupBy { it.productId })
            }
        }
    }

    private fun queryOwnedPurchases() {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        client.queryPurchasesAsync(params) { _, _ -> }
    }

    private fun connect() {
        if (client.isReady) return
        runCatching {
            client.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(billingResult: BillingResult) = Unit
                override fun onBillingServiceDisconnected() = Unit
            })
        }
    }

    private fun parseEntitlement(json: JSONObject?): Entitlement {
        json ?: return Entitlement()
        return Entitlement(
            tier = json.optString("tier").ifBlank { null }
                ?.let { runCatching { PlanTier.valueOf(it.uppercase()) }.getOrNull() },
            locations = json.optInt("locations", 0),
            trialActive = json.optBoolean("trialActive"),
            expiresAtEpochMillis = json.optLong("expiresAt"),
            productId = json.optString("productId").ifBlank { null },
        )
    }

    private data class ProductConfig(
        val productId: String,
        val tier: PlanTier,
        val locations: Int,
        val trialDays: Int,
    )

    private companion object {
        const val TAG = "PlayBilling"
        const val PURCHASE_TIMEOUT_MS = 10 * 60 * 1000L
    }
}
