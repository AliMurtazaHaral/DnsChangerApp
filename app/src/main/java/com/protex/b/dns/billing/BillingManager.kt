package com.protex.b.dns.billing

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.android.billingclient.api.*
import com.protex.b.dns.data.model.SubscriptionPlan
import com.protex.b.dns.utils.state.PremiumSessionManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** One application-owned Play connection shared by every subscription entry point. */
class BillingManager(context: Context) {
    data class Offer(val price: String, val token: String, val details: ProductDetails, val recurring: Boolean)
    data class State(
        val offers: Map<SubscriptionPlan, Offer> = emptyMap(),
        val loading: Boolean = false,
        val premium: Boolean = false,
        val checkedPurchases: Boolean = false,
        val pendingPurchase: Boolean = false,
        val message: String = ""
    )

    private val session = PremiumSessionManager()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val mutableState = MutableStateFlow(State(premium = session.isPremium()))
    val state = mutableState.asStateFlow()
    private var connecting: Deferred<Unit>? = null
    private var operation: Job? = null
    private var billingSheetOpen = false
    private var sheetTimeout: Job? = null
    private val client = BillingClient.newBuilder(context.applicationContext)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().enablePrepaidPlans().build())
        .enableAutoServiceReconnection()
        .setListener { result, purchases ->
            // Billing callbacks may arrive while another request is finishing.
            scope.launch(Dispatchers.Main) {
                billingSheetOpen = false
                sheetTimeout?.cancel()
                when (result.responseCode) {
                    BillingClient.BillingResponseCode.OK -> processPurchaseUpdate(purchases.orEmpty())
                    BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> { operation?.join(); refresh(true) }
                    BillingClient.BillingResponseCode.USER_CANCELED -> update { it.copy(loading = false, message = "Purchase canceled.") }
                    else -> update { it.copy(loading = false, message = billingError(result)) }
                }
            }
        }
        .build()

    private fun processPurchaseUpdate(purchases: List<Purchase>) {
        val previous = operation
        val next = scope.launch(start = CoroutineStart.LAZY) {
            previous?.join()
            update { it.copy(loading = true, message = "") }
            try {
                ensureConnected()
                // Confirm callback tokens against Play's current ownership list. Never grant
                // from an unsolicited callback or a persisted local premium flag alone.
                var owned = ownedPurchases()
                if (purchases.any { it.purchaseState == Purchase.PurchaseState.PURCHASED } &&
                    purchases.none { update -> owned.any { it.purchaseToken == update.purchaseToken } }) {
                    delay(1_000)
                    owned = ownedPurchases()
                }
                reconcile(owned)
                update { it.copy(message = when {
                    session.isPremium() -> "Premium is active. Ads are disabled."
                    it.pendingPurchase -> "Payment is pending. Premium will activate when Google Play confirms payment."
                    else -> "No completed subscription found. Tap Restore to retry."
                }) }
            } catch (error: CancellationException) {
                if (error !is TimeoutCancellationException) throw error
                update { it.copy(message = "Google Play timed out. Tap Restore to retry.") }
            } catch (error: Exception) {
                update { it.copy(message = error.message ?: "Purchase confirmation failed. Tap Restore to retry.") }
            } finally {
                update { it.copy(loading = false, premium = session.isPremium()) }
            }
        }
        operation = next
        next.start()
    }
    fun refresh(restore: Boolean = false) {
        if (billingSheetOpen || operation?.isActive == true) return
        operation = scope.launch {
            update { it.copy(loading = true, message = "") }
            try {
                ensureConnected()
                val purchases = ownedPurchases()
                val pending = reconcile(purchases)
                update { it.copy(premium = session.isPremium(), checkedPurchases = true,
                    message = when {
                        session.isPremium() && restore -> "Premium is active. Ads are disabled."
                        pending -> "Payment is pending. Premium will activate when Google Play confirms payment."
                        restore -> "No active subscription found for this Google Play account."
                        else -> ""
                    }) }
                val offers = loadOffers()
                update { it.copy(offers = offers, message = if (offers.isEmpty() && !it.premium)
                    "Plans are unavailable. Check your Play account and try again." else it.message) }
            } catch (error: TimeoutCancellationException) {
                update { it.copy(message = "Google Play timed out. Please check your connection and retry.") }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                update { it.copy(premium = session.isPremium(), message = error.message ?: "Google Play is unavailable. Please retry.") }
            } finally {
                update { it.copy(loading = false, premium = session.isPremium()) }
            }
        }
    }

    fun buy(activity: Activity, plan: SubscriptionPlan) {
        if (billingSheetOpen || operation?.isActive == true || state.value.premium) return
        val displayed = state.value.offers[plan] ?: return
        operation = scope.launch {
            update { it.copy(loading = true, message = "") }
            try {
                ensureConnected()
                val pending = reconcile(ownedPurchases())
                update { it.copy(premium = session.isPremium(), checkedPurchases = true) }
                if (session.isPremium()) {
                    update { it.copy(message = "You already have Premium. Manage it in Google Play.") }
                    return@launch
                }
                if (pending) {
                    update { it.copy(message = "You have a pending payment. Complete or cancel it in Google Play before purchasing again.") }
                    return@launch
                }
                val fresh = loadOffers()
                update { it.copy(offers = fresh) }
                val offer = fresh[plan] ?: throw IllegalStateException("This plan is currently unavailable.")
                if (offer.price != displayed.price || offer.token != displayed.token) {
                    update { it.copy(message = "The offer has changed. Review the updated price and tap Buy again.") }
                    return@launch
                }
                if (activity.isFinishing || activity.isDestroyed) return@launch
                val params = BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(offer.details)
                        .setOfferToken(offer.token).build()
                )).build()
                billingSheetOpen = true
                val result = client.launchBillingFlow(activity, params)
                if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                    billingSheetOpen = false
                    throw IllegalStateException(billingError(result))
                }
                // Recover if Play is interrupted without delivering its completion callback.
                sheetTimeout = scope.launch {
                    delay(120_000)
                    billingSheetOpen = false
                    refresh(true)
                }
            } catch (error: TimeoutCancellationException) {
                billingSheetOpen = false
                update { it.copy(message = "Google Play timed out. Please check your connection and retry.") }
            } catch (error: CancellationException) {
                billingSheetOpen = false
                throw error
            } catch (error: Exception) {
                billingSheetOpen = false
                update { it.copy(message = error.message ?: "Unable to start purchase. Please retry.") }
            } finally {
                if (!billingSheetOpen) update { it.copy(loading = false, premium = session.isPremium()) }
            }
        }
    }

    private suspend fun ensureConnected() {
        if (client.isReady) return
        val connection = connecting?.takeIf { it.isActive } ?: scope.async {
            withTimeout(20_000) {
                suspendCancellableCoroutine<Unit> { continuation ->
                    client.startConnection(object : BillingClientStateListener {
                        override fun onBillingSetupFinished(result: BillingResult) {
                            if (!continuation.isActive) return
                            if (result.responseCode == BillingClient.BillingResponseCode.OK) continuation.resume(Unit)
                            else continuation.resumeWithException(IllegalStateException(billingError(result)))
                        }
                        override fun onBillingServiceDisconnected() = Unit
                    })
                }
            }
        }.also { connecting = it }
        connection.await()
    }

    private suspend fun ownedPurchases(): List<Purchase> = withTimeout(20_000) {
        suspendCancellableCoroutine { continuation ->
            client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()) { result, purchases ->
                if (!continuation.isActive) return@queryPurchasesAsync
                if (result.responseCode == BillingClient.BillingResponseCode.OK) continuation.resume(purchases)
                else continuation.resumeWithException(IllegalStateException(billingError(result)))
            }
        }
    }

    private suspend fun reconcile(purchases: List<Purchase>, authoritative: Boolean = true): Boolean {
        val processor = PurchaseProcessor(SubscriptionPlan.entries.map { it.productId }.toSet())
        val result = processor.process(purchases.filter { it.packageName == "com.protex.b.dns" }.map { purchase ->
            PurchaseProcessor.Item(purchase.purchaseToken, purchase.products, when (purchase.purchaseState) {
                Purchase.PurchaseState.PURCHASED -> PurchaseProcessor.Status.PURCHASED
                Purchase.PurchaseState.PENDING -> PurchaseProcessor.Status.PENDING
                else -> PurchaseProcessor.Status.UNSPECIFIED
            }, purchase.isAcknowledged)
        }, ::acknowledge)
        if (result.activeProducts.isNotEmpty()) session.recordPlayResult(true, result.activeProducts.joinToString(","))
        else if (authoritative && !result.hasPurchased) session.recordPlayResult(false)
        // Callback lists are incremental; only a complete query can revoke an entitlement.
        update { it.copy(premium = session.isPremium(), checkedPurchases = it.checkedPurchases || authoritative,
            pendingPurchase = if (authoritative) result.pending else it.pendingPurchase || result.pending) }
        if (result.activeProducts.isNotEmpty()) update { it.copy(pendingPurchase = false) }
        if (result.acknowledgementError != null && result.activeProducts.isEmpty())
            throw IllegalStateException(result.acknowledgementError)
        return result.pending
    }
    private suspend fun acknowledge(token: String) = withTimeout(20_000) {
        suspendCancellableCoroutine<Unit> { continuation ->
            client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(token).build()) { result ->
                if (!continuation.isActive) return@acknowledgePurchase
                if (result.responseCode == BillingClient.BillingResponseCode.OK) continuation.resume(Unit)
                else continuation.resumeWithException(IllegalStateException("Payment received; confirmation is not finished. Tap Restore to retry. (${result.responseCode})"))
            }
        }
    }

    private suspend fun loadOffers(): Map<SubscriptionPlan, Offer> = withTimeout(20_000) {
        suspendCancellableCoroutine { continuation ->
            val query = QueryProductDetailsParams.newBuilder().setProductList(listOf(
                QueryProductDetailsParams.Product.newBuilder().setProductId(SubscriptionPlan.PRODUCT_ID)
                    .setProductType(BillingClient.ProductType.SUBS).build()
            )).build()
            client.queryProductDetailsAsync(query) { result, details ->
                if (!continuation.isActive) return@queryProductDetailsAsync
                if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                    continuation.resumeWithException(IllegalStateException(billingError(result)))
                    return@queryProductDetailsAsync
                }
                val offers = mutableMapOf<SubscriptionPlan, Offer>()
                for (plan in SubscriptionPlan.entries) {
                    val product = details.productDetailsList.firstOrNull { it.productId == plan.productId } ?: continue
                    val available = product.subscriptionOfferDetails.orEmpty()
                    val candidates = available.mapNotNull { offer ->
                        val phases = offer.pricingPhases.pricingPhaseList
                        val phase = phases.singleOrNull() ?: return@mapNotNull null
                        PlanOfferPolicy.Candidate(offer.basePlanId, offer.offerId, phase.billingPeriod, phases.size,
                            phase.recurrenceMode == ProductDetails.RecurrenceMode.INFINITE_RECURRING,
                            phase.recurrenceMode == ProductDetails.RecurrenceMode.NON_RECURRING, offer.offerToken)
                    }
                    val selected = PlanOfferPolicy.select(plan, candidates) ?: continue
                    val offer = available.first { it.offerToken == selected.token }
                    offers[plan] = Offer(offer.pricingPhases.pricingPhaseList.single().formattedPrice,
                        offer.offerToken, product, selected.recurring)
                }
                continuation.resume(offers)
            }
        }
    }

    fun manageSubscriptions(activity: Activity) {
        val uri = Uri.parse("https://play.google.com/store/account/subscriptions").buildUpon()
            .appendQueryParameter("sku", SubscriptionPlan.PRODUCT_ID)
            .appendQueryParameter("package", activity.packageName).build()
        try { activity.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
        catch (_: Exception) { update { it.copy(message = "Open Google Play → Payments & subscriptions → Subscriptions.") } }
    }

    private fun update(transform: (State) -> State) {
        mutableState.value = transform(mutableState.value)
    }

    private fun billingError(result: BillingResult): String = when (result.responseCode) {
        BillingClient.BillingResponseCode.BILLING_UNAVAILABLE -> "Google Play billing is unavailable. Sign in to the Play Store and install the app from Google Play."
        BillingClient.BillingResponseCode.NETWORK_ERROR, BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
        BillingClient.BillingResponseCode.SERVICE_DISCONNECTED -> "Cannot reach Google Play. Check your connection and tap Restore to retry."
        BillingClient.BillingResponseCode.ITEM_UNAVAILABLE -> "This subscription is not available for your Google Play account or country."
        else -> "Google Play could not complete this request (code ${result.responseCode}). Please retry."
    }
}



