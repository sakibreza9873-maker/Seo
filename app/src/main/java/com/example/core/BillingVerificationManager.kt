package com.example.core

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.example.R
import com.example.data.model.BillingEnvironmentConfig
import com.example.data.model.BillingLaunchResult
import com.example.data.model.BillingSyncSummary
import com.example.data.model.BillingTransaction
import com.example.data.model.PlayOfferPricingInfo
import com.example.data.model.SubscriptionPlanConfig
import com.example.data.model.TrialEligibilityState
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.functions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.coroutines.resume

sealed class BillingEvent {
    data class Success(
        val type: String,
        val planId: String,
        val isAutoPay: Boolean,
        val message: String
    ) : BillingEvent()

    data class Pending(
        val type: String,
        val message: String
    ) : BillingEvent()

    data class Failure(
        val type: String,
        val cancelled: Boolean,
        val message: String
    ) : BillingEvent()
}

private data class ActivePlayAttempt(
    val txId: String,
    val uid: String,
    val planId: String,
    val planName: String,
    val durationDays: Int,
    val aiCredits: Int,
    val amountInr: Int,
    val productId: String,
    val promoCode: String = ""
)

/**
 * Unified real billing & server-side verification manager using official Google Play Billing KTX
 * (`SUBS` AutoPay subscriptions only).
 *
 * ZERO fake unlocks: access is granted ONLY when `purchaseState == PURCHASED` AND server-side
 * `verifyPlaySubscription` confirms the purchase token with Google Play Developer API.
 */
object BillingVerificationManager : PurchasesUpdatedListener {

    private const val TAG = "BillingVerificationMgr"
    private const val PENDING_MSG =
        "Payment pending confirmation — it will activate automatically once confirmed."

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _billingConfig = MutableStateFlow(BillingEnvironmentConfig())
    val billingConfig: StateFlow<BillingEnvironmentConfig> = _billingConfig.asStateFlow()

    private val _transactions = MutableStateFlow<List<BillingTransaction>>(emptyList())
    val transactions: StateFlow<List<BillingTransaction>> = _transactions.asStateFlow()

    private val _events = MutableSharedFlow<BillingEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<BillingEvent> = _events.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private var appContext: Context? = null
    private var billingClient: BillingClient? = null
    private var configListener: ListenerRegistration? = null
    private var txListener: ListenerRegistration? = null
    private var currentUid: String = ""
    private var activeAttempt: ActivePlayAttempt? = null

    private fun getDb(context: Context): FirebaseFirestore =
        runCatching {
            FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))
        }.getOrElse {
            FirebaseFirestore.getInstance()
        }

    fun attach(context: Context, uid: String) {
        val ctx = context.applicationContext
        appContext = ctx
        currentUid = uid
        ensureBillingClient(ctx)
        startConfigSync(ctx)
        startTransactionsSync(ctx, uid)
    }

    fun detach() {
        configListener?.remove()
        configListener = null
        txListener?.remove()
        txListener = null
        currentUid = ""
        activeAttempt = null
    }

    private fun ensureBillingClient(context: Context): BillingClient {
        val existing = billingClient
        if (existing != null) return existing
        val pendingParams = PendingPurchasesParams.newBuilder()
            .enableOneTimeProducts()
            .enablePrepaidPlans()
            .build()
        val client = BillingClient.newBuilder(context.applicationContext)
            .setListener(this)
            .enablePendingPurchases(pendingParams)
            .build()
        billingClient = client
        return client
    }

    private suspend fun ensureConnected(context: Context): Boolean {
        val client = ensureBillingClient(context)
        if (client.isReady) return true
        repeat(2) { attemptIdx ->
            val ok = suspendCancellableCoroutine { cont ->
                client.startConnection(object : BillingClientStateListener {
                    override fun onBillingSetupFinished(result: BillingResult) {
                        if (cont.isActive) {
                            cont.resume(result.responseCode == BillingClient.BillingResponseCode.OK)
                        }
                    }

                    override fun onBillingServiceDisconnected() {
                        if (cont.isActive) cont.resume(false)
                    }
                })
            }
            if (ok) return true
            if (attemptIdx == 0) delay(650L)
        }
        return false
    }

    private fun startConfigSync(context: Context) {
        if (configListener != null || !isFirebaseInitialized(context)) return
        runCatching {
            val db = getDb(context)
            configListener = db.collection("app_config").document("billing_config")
                .addSnapshotListener { snap, error ->
                    if (error != null) {
                        Log.w(TAG, "billing_config sync error: ${error.message}")
                        return@addSnapshotListener
                    }
                    val payload = snap?.get("payload") as? Map<*, *> ?: return@addSnapshotListener
                    val allowlistRaw = payload["testUserAllowlist"] as? List<*>
                    val allowlist = allowlistRaw?.mapNotNull {
                        (it as? String)?.trim()?.takeIf { s -> s.isNotEmpty() }
                    }.orEmpty()
                    _billingConfig.value = BillingEnvironmentConfig(
                        googlePlayEnabled = payload["googlePlayEnabled"] != false,
                        environmentMode = (payload["environmentMode"] as? String)?.lowercase().orEmpty()
                            .ifBlank { "live" },
                        taxMode = (payload["taxMode"] as? String)?.lowercase().orEmpty()
                            .ifBlank { "add_gst" },
                        testUserAllowlist = allowlist
                    )
                }
        }
    }

    private suspend fun callFunction(
        name: String,
        data: Map<String, Any?> = emptyMap()
    ): Result<Map<String, Any?>> = withContext(Dispatchers.IO) {
        runCatching {
            val result = Firebase.functions("us-central1")
                .getHttpsCallable(name)
                .call(data)
                .await()
            @Suppress("UNCHECKED_CAST")
            result.data as? Map<String, Any?> ?: emptyMap()
        }.recoverCatching { err ->
            val fnErr = err as? FirebaseFunctionsException
            val msg = fnErr?.message?.takeIf { it.isNotBlank() }
                ?: err.localizedMessage
                ?: "Server call '$name' failed."
            throw IllegalStateException(msg, err)
        }
    }

    suspend fun checkTrialEligibility(): Result<TrialEligibilityState> =
        callFunction("checkTrialEligibility").map { res ->
            TrialEligibilityState(
                loading = false,
                checked = true,
                eligible = res["eligible"] == true,
                hasUsedTrial = res["hasUsedTrial"] == true,
                reason = (res["reason"] as? String).orEmpty()
            )
        }

    suspend fun verifyPlaySubscription(
        purchaseToken: String,
        productId: String,
        planId: String,
        txId: String = "",
        amountInr: Int = 0
    ): Result<Map<String, Any?>> = callFunction(
        "verifyPlaySubscription",
        mapOf(
            "purchaseToken" to purchaseToken.trim(),
            "productId" to productId.trim(),
            "planId" to planId.trim(),
            "txId" to txId.trim(),
            "amountInr" to amountInr
        )
    )

    private fun startTransactionsSync(context: Context, uid: String) {
        txListener?.remove()
        txListener = null
        if (uid.isBlank() || !isFirebaseInitialized(context)) {
            _transactions.value = emptyList()
            return
        }
        runCatching {
            val db = getDb(context)
            txListener = db.collection("users").document(uid)
                .collection("transactions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .addSnapshotListener { snap, error ->
                    if (error != null) {
                        Log.w(TAG, "transactions sync error: ${error.message}")
                        return@addSnapshotListener
                    }
                    val list = snap?.documents.orEmpty().mapNotNull { doc ->
                        runCatching {
                            doc.toObject(BillingTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                                ?.let { if (it.txId.isBlank()) it.copy(txId = doc.id) else it }
                        }.getOrNull()
                    }
                    _transactions.value = list
                }
        }
    }

    /**
     * Step 1 of the strict state machine: write a pre-payment `PENDING` transaction in Firestore
     * before launching Google Play Billing.
     */
    suspend fun createPendingTransaction(
        context: Context,
        uid: String,
        planId: String,
        planName: String,
        amountInr: Int,
        productId: String = "",
        basePlanId: String = "",
        promoCode: String = "",
        explicitTxId: String = "",
        isRenewal: Boolean = false
    ): String {
        val txId = explicitTxId.ifBlank { "tx_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}" }
        if (uid.isBlank() || !isFirebaseInitialized(context)) return txId
        runCatching {
            val db = getDb(context)
            val data = hashMapOf(
                "txId" to txId,
                "type" to BillingTransaction.TYPE_SUBSCRIPTION,
                "gateway" to BillingTransaction.GATEWAY_GOOGLE_PLAY,
                "planId" to planId.take(80),
                "planName" to planName.take(100),
                "productId" to productId.take(100),
                "basePlanId" to basePlanId.take(100),
                "billingType" to BillingTransaction.BILLING_AUTOPAY,
                "amountInr" to amountInr.coerceAtLeast(0),
                "status" to BillingTransaction.STATUS_PENDING,
                "purchaseToken" to "",
                "promoCode" to promoCode.trim().uppercase().take(32),
                "failureReason" to "",
                "isRenewal" to isRenewal,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid)
                .collection("transactions").document(txId)
                .set(data, SetOptions.merge()).await()
        }.onFailure { err ->
            Log.w(TAG, "createPendingTransaction warning: ${err.message}")
        }
        return txId
    }

    suspend fun markTransactionCancelled(
        context: Context,
        uid: String,
        txId: String,
        reason: String = "Cancelled by user"
    ) {
        if (uid.isBlank() || txId.isBlank() || !isFirebaseInitialized(context)) return
        runCatching {
            getDb(context).collection("users").document(uid)
                .collection("transactions").document(txId)
                .set(
                    mapOf(
                        "status" to BillingTransaction.STATUS_CANCELLED,
                        "failureReason" to reason.take(240),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
        }
    }

    suspend fun markTransactionFailed(
        context: Context,
        uid: String,
        txId: String,
        reason: String
    ) {
        if (uid.isBlank() || txId.isBlank() || !isFirebaseInitialized(context)) return
        runCatching {
            getDb(context).collection("users").document(uid)
                .collection("transactions").document(txId)
                .set(
                    mapOf(
                        "status" to BillingTransaction.STATUS_FAILED,
                        "failureReason" to reason.take(240),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                ).await()
        }
    }

    private suspend fun isPurchaseTokenAlreadyProcessed(
        context: Context,
        uid: String,
        purchaseToken: String
    ): Boolean {
        if (uid.isBlank() || purchaseToken.isBlank()) return false
        return runCatching {
            val snap = getDb(context).collection("users").document(uid)
                .collection("transactions")
                .whereEqualTo("purchaseToken", purchaseToken)
                .whereEqualTo("status", BillingTransaction.STATUS_SUCCESS)
                .limit(1)
                .get()
                .await()
            !snap.isEmpty
        }.getOrDefault(false)
    }

    /**
     * Queries the live Google Play localized `formattedPrice` for the chosen subscription offer
     * from `ProductDetails.subscriptionOfferDetails.pricingPhases` so Checkout always displays
     * the exact price Google Play will charge.
     */
    suspend fun queryPlayOfferPricing(
        context: Context,
        plan: SubscriptionPlanConfig,
        isTrialEligible: Boolean
    ): PlayOfferPricingInfo? = withContext(Dispatchers.IO) {
        val productId = plan.googlePlayProductId.trim()
        val desiredBasePlanId = plan.autoPayBasePlanId.trim()
        if (productId.isBlank() || desiredBasePlanId.isBlank()) return@withContext null
        runCatching {
            if (!ensureConnected(context)) return@runCatching null
            val queryParams = QueryProductDetailsParams.newBuilder()
                .setProductList(
                    listOf(
                        QueryProductDetailsParams.Product.newBuilder()
                            .setProductId(productId)
                            .setProductType(BillingClient.ProductType.SUBS)
                            .build()
                    )
                )
                .build()
            val pdResult = ensureBillingClient(context).queryProductDetails(queryParams)
            val details = pdResult.productDetailsList?.firstOrNull() ?: return@runCatching null
            val offer = selectSubscriptionOffer(
                productDetails = details,
                desiredBasePlanId = desiredBasePlanId,
                promoOfferId = plan.promoOfferId.trim(),
                trialOfferId = plan.googlePlayTrialOfferId.trim(),
                isTrialEligible = isTrialEligible && plan.trialEnabled
            ) ?: return@runCatching null
            val phases = offer.pricingPhases.pricingPhaseList
            if (phases.isEmpty()) return@runCatching null
            val hasTrialPhase = isTrialEligible && plan.trialEnabled && phases.size >= 2
            val basePrice = phases.last().formattedPrice
            val trialPrice = if (hasTrialPhase) phases.first().formattedPrice else ""
            PlayOfferPricingInfo(
                baseFormattedPrice = basePrice,
                trialFormattedPrice = trialPrice,
                hasIntroTrialOffer = hasTrialPhase && trialPrice.isNotBlank()
            )
        }.getOrNull()
    }

    suspend fun queryLocalizedSubscriptionPrice(
        context: Context,
        plan: SubscriptionPlanConfig,
        isTrialEligible: Boolean = false
    ): String? {
        val info = queryPlayOfferPricing(context, plan, isTrialEligible) ?: return null
        return if (info.hasIntroTrialOffer) {
            info.trialFormattedPrice.ifBlank { info.baseFormattedPrice }
        } else {
            info.baseFormattedPrice.ifBlank { null }
        }
    }

    /**
     * Launch Google Play AutoPay Subscriptions checkout (`ProductType.SUBS`).
     */
    suspend fun launchSubscriptionPurchase(
        activity: Activity,
        uid: String,
        userEmail: String,
        plan: SubscriptionPlanConfig,
        isTrialEligible: Boolean = false,
        appliedPromoCode: String = "",
        expectedFinalAmountInr: Int = 0
    ): BillingLaunchResult = withContext(Dispatchers.Main) {
        val cfg = _billingConfig.value
        if (!cfg.googlePlayEnabled || !plan.googlePlayEnabled) {
            return@withContext BillingLaunchResult(false, "Google Play Billing is disabled for this plan.")
        }
        if (!cfg.canUserTransact(uid, userEmail)) {
            return@withContext BillingLaunchResult(
                false,
                "Billing is currently in Test Mode (restricted to approved test accounts)."
            )
        }
        val productId = plan.googlePlayProductId.trim()
        if (productId.isBlank()) {
            return@withContext BillingLaunchResult(
                false,
                "Google Play Product ID is not configured for ${plan.name} in Admin Panel."
            )
        }
        val desiredBasePlanId = plan.autoPayBasePlanId.trim()
        if (desiredBasePlanId.isBlank()) {
            return@withContext BillingLaunchResult(
                false,
                "Google Play AutoPay Base Plan ID is not configured yet for ${plan.name}."
            )
        }
        val applyTrial = isTrialEligible && plan.hasValidIntroTrial
        val txAmountInr = when {
            applyTrial -> plan.trialFeeInr
            expectedFinalAmountInr > 0 -> expectedFinalAmountInr
            plan.googlePlayDisplayPriceInr > 0 -> plan.googlePlayDisplayPriceInr
            else -> plan.effectiveRecurringPriceInr
        }

        _isBusy.value = true
        val txId = withContext(Dispatchers.IO) {
            createPendingTransaction(
                context = activity,
                uid = uid,
                planId = plan.id,
                planName = plan.name,
                amountInr = txAmountInr,
                productId = productId,
                basePlanId = desiredBasePlanId,
                promoCode = appliedPromoCode
            )
        }

        val connected = withContext(Dispatchers.IO) { ensureConnected(activity) }
        if (!connected) {
            _isBusy.value = false
            withContext(Dispatchers.IO) {
                markTransactionFailed(activity, uid, txId, "Google Play Billing service unavailable.")
            }
            return@withContext BillingLaunchResult(false, "Google Play Billing is currently unavailable.", txId)
        }

        val queryParams = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(productId)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build()
                )
            )
            .build()

        val pdResult = withContext(Dispatchers.IO) {
            ensureBillingClient(activity).queryProductDetails(queryParams)
        }
        val productDetails = pdResult.productDetailsList?.firstOrNull()
        if (pdResult.billingResult.responseCode != BillingClient.BillingResponseCode.OK || productDetails == null) {
            _isBusy.value = false
            val errMsg = "Product '$productId' not found on Google Play. Check Play Console setup."
            withContext(Dispatchers.IO) { markTransactionFailed(activity, uid, txId, errMsg) }
            return@withContext BillingLaunchResult(false, errMsg, txId)
        }

        val offerDetails = selectSubscriptionOffer(
            productDetails = productDetails,
            desiredBasePlanId = desiredBasePlanId,
            promoOfferId = plan.promoOfferId.trim(),
            trialOfferId = plan.googlePlayTrialOfferId.trim(),
            isTrialEligible = applyTrial
        )
        if (offerDetails == null) {
            _isBusy.value = false
            val errMsg = "AutoPay base plan '$desiredBasePlanId' is not active on Google Play yet."
            withContext(Dispatchers.IO) { markTransactionFailed(activity, uid, txId, errMsg) }
            return@withContext BillingLaunchResult(false, errMsg, txId)
        }

        activeAttempt = ActivePlayAttempt(
            txId = txId,
            uid = uid,
            planId = plan.id,
            planName = plan.name,
            durationDays = if (applyTrial) plan.trialDays else plan.durationDays,
            aiCredits = plan.effectiveAiCredits,
            amountInr = txAmountInr,
            productId = productId,
            promoCode = appliedPromoCode
        )

        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(productDetails)
            .setOfferToken(offerDetails.offerToken)
            .build()

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .setObfuscatedAccountId(uid.take(64))
            .build()

        val billingResult = ensureBillingClient(activity).launchBillingFlow(activity, flowParams)
        if (billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
            activeAttempt = null
            _isBusy.value = false
            val msg = billingResult.debugMessage.ifBlank { "Unable to open Google Play checkout." }
            withContext(Dispatchers.IO) { markTransactionFailed(activity, uid, txId, msg) }
            return@withContext BillingLaunchResult(false, msg, txId)
        }
        BillingLaunchResult(true, "Opening Google Play AutoPay...", txId)
    }

    private fun selectSubscriptionOffer(
        productDetails: ProductDetails,
        desiredBasePlanId: String,
        promoOfferId: String,
        trialOfferId: String = "",
        isTrialEligible: Boolean = false
    ): ProductDetails.SubscriptionOfferDetails? {
        val offers = productDetails.subscriptionOfferDetails.orEmpty()
        val matchingBase = offers.filter { it.basePlanId.equals(desiredBasePlanId, ignoreCase = true) }
        if (matchingBase.isEmpty()) return null

        // Introductory trial offer is ONLY selectable when email is eligible
        if (isTrialEligible && trialOfferId.isNotBlank()) {
            matchingBase.firstOrNull { it.offerId.equals(trialOfferId, ignoreCase = true) }?.let { return it }
        }

        // Never pick the trial offer for ineligible emails
        val nonTrialOffers = if (trialOfferId.isNotBlank()) {
            matchingBase.filterNot { it.offerId.equals(trialOfferId, ignoreCase = true) }
        } else {
            matchingBase
        }
        val pool = nonTrialOffers.ifEmpty { matchingBase }
        if (promoOfferId.isNotBlank() && !promoOfferId.equals(trialOfferId, ignoreCase = true)) {
            pool.firstOrNull { it.offerId.equals(promoOfferId, ignoreCase = true) }?.let { return it }
        }
        return pool.firstOrNull { it.offerId.isNullOrBlank() } ?: pool.first()
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        val ctx = appContext ?: return
        val attempt = activeAttempt
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                if (purchases.isNullOrEmpty()) {
                    _isBusy.value = false
                    activeAttempt = null
                    return
                }
                scope.launch {
                    purchases.forEach { purchase ->
                        processPurchase(ctx, purchase, attempt)
                    }
                    _isBusy.value = false
                    activeAttempt = null
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                scope.launch {
                    if (attempt != null) {
                        markTransactionCancelled(ctx, attempt.uid, attempt.txId, "Cancelled by user")
                    }
                    _isBusy.value = false
                    activeAttempt = null
                    _events.emit(
                        BillingEvent.Failure(
                            type = BillingTransaction.TYPE_SUBSCRIPTION,
                            cancelled = true,
                            message = "Payment cancelled. No access was unlocked."
                        )
                    )
                }
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                scope.launch {
                    _isBusy.value = false
                    activeAttempt = null
                    val summary = syncAndRecoverPurchases(
                        context = ctx,
                        uid = attempt?.uid.orEmpty(),
                        profile = null,
                        availablePlans = emptyList()
                    )
                    _events.emit(
                        BillingEvent.Pending(
                            type = BillingTransaction.TYPE_SUBSCRIPTION,
                            message = "Already owned on Google Play — syncing purchase (${summary.message})"
                        )
                    )
                }
            }
            BillingClient.BillingResponseCode.ITEM_UNAVAILABLE -> {
                scope.launch {
                    val reason = "Product not yet active in Google Play Console."
                    if (attempt != null) markTransactionFailed(ctx, attempt.uid, attempt.txId, reason)
                    _isBusy.value = false
                    activeAttempt = null
                    _events.emit(
                        BillingEvent.Failure(
                            type = BillingTransaction.TYPE_SUBSCRIPTION,
                            cancelled = false,
                            message = reason
                        )
                    )
                }
            }
            BillingClient.BillingResponseCode.NETWORK_ERROR,
            BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE,
            BillingClient.BillingResponseCode.SERVICE_DISCONNECTED -> {
                scope.launch {
                    val reason = "Google Play is temporarily unavailable. Check your internet and try again."
                    if (attempt != null) markTransactionFailed(ctx, attempt.uid, attempt.txId, reason)
                    _isBusy.value = false
                    activeAttempt = null
                    _events.emit(
                        BillingEvent.Failure(
                            type = BillingTransaction.TYPE_SUBSCRIPTION,
                            cancelled = false,
                            message = reason
                        )
                    )
                }
            }
            else -> {
                val reason = billingResult.debugMessage.ifBlank { "Play Billing error (${billingResult.responseCode})" }
                scope.launch {
                    if (attempt != null) {
                        markTransactionFailed(ctx, attempt.uid, attempt.txId, reason)
                    }
                    _isBusy.value = false
                    activeAttempt = null
                    _events.emit(
                        BillingEvent.Failure(
                            type = BillingTransaction.TYPE_SUBSCRIPTION,
                            cancelled = false,
                            message = "Payment failed: $reason"
                        )
                    )
                }
            }
        }
    }

    private suspend fun processPurchase(
        context: Context,
        purchase: Purchase,
        attempt: ActivePlayAttempt?
    ) {
        val uid = attempt?.uid.orEmpty().ifBlank { currentUid }
        if (uid.isBlank()) return

        when (purchase.purchaseState) {
            Purchase.PurchaseState.PENDING -> {
                _events.emit(
                    BillingEvent.Pending(
                        type = BillingTransaction.TYPE_SUBSCRIPTION,
                        message = PENDING_MSG
                    )
                )
            }
            Purchase.PurchaseState.PURCHASED -> {
                val token = purchase.purchaseToken
                if (isPurchaseTokenAlreadyProcessed(context, uid, token)) {
                    Log.i(TAG, "Purchase token already processed (idempotency).")
                    if (!purchase.isAcknowledged) {
                        acknowledgeSubSafely(context, token)
                    }
                    return
                }

                val productId = purchase.products.firstOrNull().orEmpty()
                val isAutoPay = purchase.isAutoRenewing
                val txId = attempt?.txId.orEmpty().ifBlank { "tx_gp_sub_${token.takeLast(12)}" }
                val planId = attempt?.planId.orEmpty().ifBlank { productId }
                val planName = attempt?.planName.orEmpty().ifBlank { "SKRIPZO Pro" }
                val amountInr = attempt?.amountInr ?: 0

                val verifyResult = verifyPlaySubscription(
                    purchaseToken = token,
                    productId = productId,
                    planId = planId,
                    txId = txId,
                    amountInr = amountInr
                )
                if (verifyResult.isSuccess) {
                    if (!purchase.isAcknowledged) {
                        acknowledgeSubSafely(context, token)
                    }
                    val data = verifyResult.getOrDefault(emptyMap())
                    val verifiedPlanName = (data["planName"] as? String)?.takeIf { it.isNotBlank() } ?: planName
                    val isTrialActive = data["isTrialActive"] == true
                    _events.emit(
                        BillingEvent.Success(
                            type = BillingTransaction.TYPE_SUBSCRIPTION,
                            planId = planId,
                            isAutoPay = isAutoPay,
                            message = if (isTrialActive) {
                                "$verifiedPlanName Trial active! AutoPay enabled."
                            } else {
                                "$verifiedPlanName AutoPay activated via Google Play!"
                            }
                        )
                    )
                } else {
                    val errMsg = verifyResult.exceptionOrNull()?.localizedMessage
                        ?: "Subscription purchase received — retrying server verification shortly."
                    _events.emit(
                        BillingEvent.Pending(
                            type = BillingTransaction.TYPE_SUBSCRIPTION,
                            message = errMsg
                        )
                    )
                }
            }
            else -> {
                if (attempt != null) {
                    markTransactionFailed(context, uid, attempt.txId, "Purchase state unspecified")
                }
                _events.emit(
                    BillingEvent.Failure(
                        type = BillingTransaction.TYPE_SUBSCRIPTION,
                        cancelled = false,
                        message = "Payment could not be verified."
                    )
                )
            }
        }
    }

    private suspend fun acknowledgeSubSafely(context: Context, purchaseToken: String): Boolean {
        return runCatching {
            val params = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchaseToken)
                .build()
            val result = ensureBillingClient(context).acknowledgePurchase(params)
            result.responseCode == BillingClient.BillingResponseCode.OK
        }.getOrDefault(false)
    }

    /**
     * Zero-Loss Auto-Recovery & AutoPay Renewal Sync via Cloud Functions.
     * Runs automatically on app launch/resume AND manually via "Restore / Sync Purchases".
     */
    suspend fun syncAndRecoverPurchases(
        context: Context,
        uid: String,
        profile: UserProfile?,
        availablePlans: List<SubscriptionPlanConfig>
    ): BillingSyncSummary = withContext(Dispatchers.IO) {
        if (uid.isBlank() || !isFirebaseInitialized(context)) {
            return@withContext BillingSyncSummary(message = "Sign in to sync purchases.")
        }
        val connected = ensureConnected(context)
        if (!connected) {
            return@withContext BillingSyncSummary(message = "Google Play unavailable right now. Try again shortly.")
        }
        val client = ensureBillingClient(context)
        var recoveredSubs = 0

        val subsResult = runCatching {
            client.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build()
            )
        }.getOrNull()
        val activePlaySubs = subsResult?.purchasesList.orEmpty()
            .filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }

        for (purchase in activePlaySubs) {
            val token = purchase.purchaseToken
            val alreadyProcessed = isPurchaseTokenAlreadyProcessed(context, uid, token)
            if (!purchase.isAcknowledged || !alreadyProcessed) {
                val matchedPlan = availablePlans.firstOrNull { p ->
                    p.googlePlayProductId.isNotBlank() && purchase.products.contains(p.googlePlayProductId)
                }
                val verifyRes = verifyPlaySubscription(
                    purchaseToken = token,
                    productId = purchase.products.firstOrNull().orEmpty(),
                    planId = matchedPlan?.id ?: purchase.products.firstOrNull().orEmpty(),
                    txId = "tx_rec_${token.takeLast(12)}",
                    amountInr = matchedPlan?.effectiveRecurringPriceInr ?: 0
                )
                if (verifyRes.isSuccess) {
                    if (!purchase.isAcknowledged) acknowledgeSubSafely(context, token)
                    recoveredSubs++
                }
            }
        }

        val summaryMsg = if (recoveredSubs > 0) {
            "Synced! Recovered $recoveredSubs subscription(s)."
        } else {
            "All purchases are up to date."
        }
        BillingSyncSummary(
            recoveredSubscriptions = recoveredSubs,
            expiredOrFailedRenewals = 0,
            message = summaryMsg
        )
    }

    fun openPlaySubscriptionManagement(context: Context, productId: String) {
        val pkg = context.packageName
        val uri = if (productId.isNotBlank()) {
            Uri.parse("https://play.google.com/store/account/subscriptions?sku=${Uri.encode(productId)}&package=${Uri.encode(pkg)}")
        } else {
            Uri.parse("https://play.google.com/store/account/subscriptions?package=${Uri.encode(pkg)}")
        }
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }
}
