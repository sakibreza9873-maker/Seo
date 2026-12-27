package com.example.data.remote

import com.example.core.DeviceUtils
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.PaymentRecord
import com.example.data.model.PendingSubscriptionReport
import com.example.data.model.QueuedPlanEntry
import com.example.data.model.ReferralConfig
import com.example.data.model.ReferralReward
import com.example.data.model.SecurityTamperAlert
import com.example.data.model.SubscriptionPlanConfig
import com.example.data.model.UserNotification
import com.example.data.model.UserProfile
import com.example.data.model.VOUCHER_BRANDS
import com.example.data.model.WalletLedgerEntry
import com.example.data.model.WithdrawalRequest
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.Locale

data class WalletChainVerificationStatus(
    val isChainIntact: Boolean = true,
    val verifiedEntryCount: Int = 0,
    val headTxHash: String = DeviceUtils.GENESIS_LEDGER_HASH,
    val headSeqNumber: Long = 0L,
    val mismatchReason: String = ""
)

/**
 * Handles v2.1.0 live commerce & community flows with server-side validation,
 * append-only SHA-256 hash-chained wallet ledger (`users/{uid}/wallet_ledger_chain`),
 * and automatic suspicious/tamper logging (`security_tamper_alerts`).
 */
class MinesafCommerceRepository(
    private val coreRepo: MinesafFirestoreRepository
) {
    private val db get() = coreRepo.db
    private val auth get() = coreRepo.auth

    // --- 0. Security Tamper Alerts & Append-Only SHA-256 Wallet Hash Chain ---
    suspend fun logSecurityTamperAlert(
        userId: String,
        userEmail: String,
        category: String,
        severity: String,
        summary: String,
        details: String = "",
        deviceId: String = ""
    ) {
        val safeUid = userId.trim().ifBlank { auth.currentUser?.uid.orEmpty() }
        if (safeUid.isBlank()) return
        runCatching {
            val alertId = DeviceUtils.sanitizeId("tamper_${safeUid.take(20)}_${System.currentTimeMillis()}")
            db.collection("security_tamper_alerts").document(alertId).set(
                mapOf(
                    "userId" to safeUid.take(128),
                    "userEmail" to userEmail.trim().ifBlank { auth.currentUser?.email.orEmpty() }.take(120),
                    "category" to category,
                    "severity" to severity,
                    "summary" to summary.trim().take(400),
                    "details" to details.trim().take(1000),
                    "deviceId" to deviceId.trim().take(128),
                    "status" to "flagged",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun verifyWalletChainIntegrity(
        userId: String,
        entries: List<WalletLedgerEntry>? = null
    ): WalletChainVerificationStatus {
        val targetUid = userId.trim()
        if (targetUid.isBlank()) return WalletChainVerificationStatus()
        return try {
            val chainEntries = entries ?: run {
                val snap = db.collection("users")
                    .document(targetUid)
                    .collection("wallet_ledger_chain")
                    .orderBy("seqNumber", Query.Direction.ASCENDING)
                    .limit(200)
                    .get()
                    .await()
                snap.toObjects(WalletLedgerEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.seqNumber }
            }
            if (chainEntries.isEmpty()) {
                return WalletChainVerificationStatus(
                    isChainIntact = true,
                    verifiedEntryCount = 0,
                    headTxHash = DeviceUtils.GENESIS_LEDGER_HASH,
                    headSeqNumber = 0L
                )
            }
            var expectedPrev = DeviceUtils.GENESIS_LEDGER_HASH
            var lastSeq = 0L
            for (entry in chainEntries.sortedBy { it.seqNumber }) {
                val expectedHash = DeviceUtils.computeWalletLedgerHash(
                    prevTxHash = entry.prevTxHash.ifBlank { expectedPrev },
                    userId = targetUid,
                    seqNumber = entry.seqNumber,
                    txType = entry.txType,
                    deltaInr = entry.deltaInr,
                    balanceAfterInr = entry.balanceAfterInr,
                    refId = entry.refId
                )
                if (entry.txHash.isNotBlank() && entry.txHash != expectedHash) {
                    return WalletChainVerificationStatus(
                        isChainIntact = false,
                        verifiedEntryCount = chainEntries.size,
                        headTxHash = entry.txHash,
                        headSeqNumber = entry.seqNumber,
                        mismatchReason = "Hash mismatch at seq #${entry.seqNumber} (${entry.txType})"
                    )
                }
                if (entry.seqNumber > 1L && lastSeq > 0L && entry.prevTxHash != expectedPrev) {
                    return WalletChainVerificationStatus(
                        isChainIntact = false,
                        verifiedEntryCount = chainEntries.size,
                        headTxHash = entry.txHash,
                        headSeqNumber = entry.seqNumber,
                        mismatchReason = "Broken prevTxHash link at seq #${entry.seqNumber}"
                    )
                }
                expectedPrev = entry.txHash.ifBlank { expectedHash }
                lastSeq = entry.seqNumber
            }
            WalletChainVerificationStatus(
                isChainIntact = true,
                verifiedEntryCount = chainEntries.size,
                headTxHash = expectedPrev,
                headSeqNumber = lastSeq
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            WalletChainVerificationStatus()
        }
    }

    suspend fun appendWalletLedgerChainEntry(
        targetUserId: String,
        txType: String,
        deltaInr: Long,
        balanceAfterInr: Long,
        refId: String,
        summary: String,
        explicitEntryId: String = ""
    ): Triple<Long, String, String> {
        val actorUid = auth.currentUser?.uid.orEmpty().ifBlank { targetUserId }
        val latestSnap = runCatching {
            db.collection("users")
                .document(targetUserId)
                .collection("wallet_ledger_chain")
                .orderBy("seqNumber", Query.Direction.DESCENDING)
                .limit(1)
                .get()
                .await()
        }.getOrNull()

        val lastDoc = latestSnap?.documents?.firstOrNull()
        val prevSeq = lastDoc?.getLong("seqNumber") ?: 0L
        val prevHash = lastDoc?.getString("txHash").orEmpty().ifBlank { DeviceUtils.GENESIS_LEDGER_HASH }
        val nextSeq = (prevSeq + 1L).coerceAtLeast(1L)
        val safeBalanceAfter = balanceAfterInr.coerceAtLeast(0L)
        val cleanRefId = refId.trim().ifBlank { "tx_$nextSeq" }.take(128)
        val txHash = DeviceUtils.computeWalletLedgerHash(
            prevTxHash = prevHash,
            userId = targetUserId,
            seqNumber = nextSeq,
            txType = txType,
            deltaInr = deltaInr,
            balanceAfterInr = safeBalanceAfter,
            refId = cleanRefId
        )
        val docId = explicitEntryId.trim().takeIf { it.isNotBlank() }?.let { DeviceUtils.sanitizeId(it) }
            ?: DeviceUtils.sanitizeId("chain_${nextSeq}_${txHash.take(16)}")

        runCatching {
            db.collection("users")
                .document(targetUserId)
                .collection("wallet_ledger_chain")
                .document(docId)
                .set(
                    mapOf(
                        "userId" to targetUserId,
                        "seqNumber" to nextSeq,
                        "txType" to txType,
                        "deltaInr" to deltaInr,
                        "balanceAfterInr" to safeBalanceAfter,
                        "refId" to cleanRefId,
                        "actorUid" to actorUid,
                        "prevTxHash" to prevHash,
                        "txHash" to txHash,
                        "summary" to summary.trim().take(240),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
        }
        return Triple(nextSeq, prevHash, txHash)
    }

    fun observeMyWalletLedgerChain(uid: String): Flow<List<WalletLedgerEntry>> = flow {
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("wallet_ledger_chain")
                .orderBy("seqNumber", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WalletLedgerEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.seqNumber }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }

    /**
     * Recomputes the user's true unlocked referral balance directly from live Firestore server documents
     * (`referral_rewards` minus non-rejected `withdrawal_requests`) so modded APKs or client-side memory edits
     * cannot inflate withdrawal balances.
     */
    suspend fun computeServerVerifiedWalletBalance(uid: String): Triple<Int, Int, Int> {
        val nowMillis = System.currentTimeMillis()
        val rewardsSnap = db.collection("referral_rewards")
            .whereEqualTo("referrerUid", uid)
            .get()
            .await()
        val rawRewards = rewardsSnap.toObjects(ReferralReward::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val seenPayKeys = mutableSetOf<String>()
        var totalUnlocked = 0
        for (r in rawRewards) {
            if (r.status == "cancelled" || r.status == "in_progress" || r.paymentId.isBlank()) continue
            val key = "${r.refereeUid}_${r.paymentId}"
            if (seenPayKeys.add(key) && r.isUnlockedNow(nowMillis)) {
                totalUnlocked += r.bonusInr.toInt().coerceAtLeast(0)
            }
        }
        val withdrawalsSnap = db.collection("withdrawal_requests")
            .whereEqualTo("userId", uid)
            .get()
            .await()
        val withdrawals = withdrawalsSnap.toObjects(WithdrawalRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val reservedOrPaid = withdrawals
            .filter { it.status == "pending" || it.status == "processing" || it.status == "successful" }
            .sumOf { it.amountInr.toInt().coerceAtLeast(0) }
        val available = (totalUnlocked - reservedOrPaid).coerceAtLeast(0)
        return Triple(totalUnlocked, reservedOrPaid, available)
    }

    // --- 1. Subscriptions, Payment Ledger & Automatic Plan Queueing ---
    suspend fun createInitiatedPaymentRecord(
        profile: UserProfile,
        subscriptionId: String,
        plan: SubscriptionPlanConfig,
        baseAmountInr: Int,
        gstAmountInr: Int,
        totalPaidInr: Int,
        mode: String,
        verificationMethod: String,
        queued: Boolean,
        initialStatus: String = "initiated",
        orderId: String = "",
        adminNote: String = "",
        promoCode: String = "",
        discountAmountInr: Int = 0,
        gstEnabled: Boolean = false,
        gstPercent: Int = 0,
        gstOffLabel: String = ""
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val docId = DeviceUtils.sanitizeId("payrec_${subscriptionId.lowercase(Locale.US)}")
        val aiCredits = plan.effectiveAiCredits.toLong().coerceAtLeast(0L)
        return try {
            db.collection("payment_records").document(docId).set(
                mapOf(
                    "subscriptionId" to subscriptionId,
                    "paymentId" to "",
                    "orderId" to orderId.trim().take(128),
                    "userId" to uid,
                    "userName" to profile.fullName.take(80),
                    "userEmail" to profile.email.take(120).ifBlank { auth.currentUser?.email.orEmpty() },
                    "userPhone" to profile.primaryPhone.take(24),
                    "planId" to plan.id,
                    "planName" to plan.name.take(80),
                    "durationDays" to plan.durationDays.toLong().coerceIn(1L, 3650L),
                    "baseAmountInr" to baseAmountInr.toLong().coerceAtLeast(0L),
                    "promoCode" to promoCode.trim().uppercase().take(32),
                    "discountAmountInr" to discountAmountInr.toLong().coerceAtLeast(0L),
                    "gstEnabled" to gstEnabled,
                    "gstPercent" to gstPercent.toLong().coerceIn(0L, 50L),
                    "gstOffLabel" to gstOffLabel.trim().take(120),
                    "gstAmountInr" to gstAmountInr.toLong().coerceAtLeast(0L),
                    "amountInr" to totalPaidInr.toLong().coerceAtLeast(1L),
                    "creditsGranted" to plan.dailyCredits.toLong().coerceIn(3L, 500L),
                    "aiCreditsGranted" to aiCredits,
                    "mode" to (if (mode.equals("live", true)) "live" else "test"),
                    "status" to initialStatus,
                    "queued" to queued,
                    "signature" to "",
                    "verificationMethod" to verificationMethod,
                    "adminNote" to adminNote.trim().take(400),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "payment_records/$docId")
            Result.failure(e)
        }
    }

    suspend fun finalizePaymentRecordSuccess(
        paymentRecordDocId: String,
        paymentId: String,
        orderId: String,
        signature: String,
        queued: Boolean,
        verificationMethod: String,
        adminNote: String = "",
        fallbackProfile: UserProfile? = null,
        fallbackPlan: SubscriptionPlanConfig? = null,
        fallbackSubscriptionId: String = "",
        fallbackBaseAmountInr: Int = 0,
        fallbackGstAmountInr: Int = 0,
        fallbackTotalInr: Int = 0,
        fallbackMode: String = "test",
        promoCode: String = "",
        discountAmountInr: Int = 0,
        gstEnabled: Boolean = false,
        gstPercent: Int = 0,
        gstOffLabel: String = ""
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        val cleanDocId = paymentRecordDocId.trim()
        val aiCredits = fallbackPlan?.effectiveAiCredits?.toLong()?.coerceAtLeast(0L) ?: 0L
        return try {
            if (cleanDocId.isNotBlank()) {
                db.collection("payment_records").document(cleanDocId).update(
                    mapOf(
                        "paymentId" to paymentId.trim().take(128),
                        "orderId" to orderId.trim().take(128),
                        "signature" to signature.trim().take(200),
                        "status" to "successful",
                        "queued" to queued,
                        "verificationMethod" to verificationMethod,
                        "adminNote" to adminNote.trim().take(400),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else if (uid != null && fallbackSubscriptionId.isNotBlank() && fallbackPlan != null) {
                val newDocId = DeviceUtils.sanitizeId("payrec_${fallbackSubscriptionId.lowercase(Locale.US)}")
                db.collection("payment_records").document(newDocId).set(
                    mapOf(
                        "subscriptionId" to fallbackSubscriptionId,
                        "paymentId" to paymentId.trim().take(128),
                        "orderId" to orderId.trim().take(128),
                        "userId" to uid,
                        "userName" to (fallbackProfile?.fullName.orEmpty().ifBlank { "Creator" }.take(80)),
                        "userEmail" to (fallbackProfile?.email.orEmpty().ifBlank { auth.currentUser?.email.orEmpty() }.take(120)),
                        "userPhone" to (fallbackProfile?.primaryPhone.orEmpty().take(24)),
                        "planId" to fallbackPlan.id,
                        "planName" to fallbackPlan.name.take(80),
                        "durationDays" to fallbackPlan.durationDays.toLong().coerceIn(1L, 3650L),
                        "baseAmountInr" to fallbackBaseAmountInr.toLong().coerceAtLeast(0L),
                        "promoCode" to promoCode.trim().uppercase().take(32),
                        "discountAmountInr" to discountAmountInr.toLong().coerceAtLeast(0L),
                        "gstEnabled" to gstEnabled,
                        "gstPercent" to gstPercent.toLong().coerceIn(0L, 50L),
                        "gstOffLabel" to gstOffLabel.trim().take(120),
                        "gstAmountInr" to fallbackGstAmountInr.toLong().coerceAtLeast(0L),
                        "amountInr" to fallbackTotalInr.toLong().coerceAtLeast(1L),
                        "creditsGranted" to fallbackPlan.dailyCredits.toLong().coerceIn(3L, 500L),
                        "aiCreditsGranted" to aiCredits,
                        "mode" to (if (fallbackMode.equals("live", true)) "live" else "test"),
                        "status" to "successful",
                        "queued" to queued,
                        "signature" to signature.trim().take(200),
                        "verificationMethod" to verificationMethod,
                        "adminNote" to adminNote.trim().take(400),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            // Mirror verified subscription invoice into subscription_orders/{orderId}
            if (uid != null && fallbackSubscriptionId.isNotBlank()) {
                val subOrderId = DeviceUtils.sanitizeId(fallbackSubscriptionId.lowercase(Locale.US))
                runCatching {
                    db.collection("subscription_orders").document(subOrderId).set(
                        mapOf(
                            "orderId" to fallbackSubscriptionId,
                            "userId" to uid,
                            "userName" to (fallbackProfile?.fullName.orEmpty().ifBlank { "Creator" }.take(80)),
                            "userEmail" to (fallbackProfile?.email.orEmpty().ifBlank { auth.currentUser?.email.orEmpty() }.take(120)),
                            "userPhone" to (fallbackProfile?.primaryPhone.orEmpty().take(24)),
                            "planId" to (fallbackPlan?.id.orEmpty()),
                            "planName" to (fallbackPlan?.name.orEmpty().take(80)),
                            "durationDays" to (fallbackPlan?.durationDays?.toLong() ?: 30L),
                            "aiCreditsGranted" to aiCredits,
                            "basePrice" to fallbackBaseAmountInr.toDouble().coerceAtLeast(0.0),
                            "promoCode" to promoCode.trim().uppercase().take(32),
                            "discountAmount" to discountAmountInr.toDouble().coerceAtLeast(0.0),
                            "gstEnabled" to gstEnabled,
                            "gstPercent" to gstPercent.toDouble().coerceAtLeast(0.0),
                            "gstAmount" to fallbackGstAmountInr.toDouble().coerceAtLeast(0.0),
                            "finalPayableAmount" to fallbackTotalInr.toDouble().coerceAtLeast(1.0),
                            "razorpayOrderId" to orderId.trim().take(128),
                            "razorpayPaymentId" to paymentId.trim().take(128),
                            "paymentVerified" to true,
                            "verificationMethod" to verificationMethod,
                            "queued" to queued,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markPaymentRecordFailed(
        paymentRecordDocId: String,
        reason: String,
        verificationMethod: String = "razorpay_sdk"
    ): Result<Unit> {
        val cleanDocId = paymentRecordDocId.trim()
        if (cleanDocId.isBlank()) return Result.success(Unit)
        return try {
            db.collection("payment_records").document(cleanDocId).update(
                mapOf(
                    "status" to "failed",
                    "verificationMethod" to verificationMethod,
                    "adminNote" to reason.trim().take(400),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeMyPaymentRecords(uid: String): Flow<List<PaymentRecord>> = flow {
        emitAll(
            db.collection("payment_records")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }

    suspend fun activateOrQueueSubscriptionPlan(
        profile: UserProfile,
        plan: SubscriptionPlanConfig,
        paymentId: String,
        subscriptionId: String,
        totalPaidInr: Int,
        referralConfig: ReferralConfig,
        paymentRecordDocId: String = "",
        baseAmountInr: Int = 0
    ): Result<Pair<UserProfile, Boolean>> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val cleanPayId = paymentId.trim()
        if (!Regex("^pay_[A-Za-z0-9_-]{6,}$").matches(cleanPayId)) {
            logSecurityTamperAlert(
                userId = uid,
                userEmail = profile.email,
                category = "unverified_subscription_attempt",
                severity = "critical",
                summary = "Rejected invalid Razorpay paymentId '$cleanPayId' during subscription activation",
                details = "Plan: ${plan.id}, Amount: ₹$totalPaidInr, SubId: $subscriptionId",
                deviceId = profile.activeDeviceId
            )
            return Result.failure(IllegalArgumentException("Invalid Razorpay payment reference."))
        }
        val cleanSubId = subscriptionId.trim().ifBlank { DeviceUtils.generateSubscriptionId() }
        val resolvedPayRecDocId = paymentRecordDocId.trim().ifBlank {
            DeviceUtils.sanitizeId("payrec_${cleanSubId.lowercase(Locale.US)}")
        }

        val path = "users/$uid"
        return try {
            // 1. Fetch latest server profile for the paying user (uid) to prevent stale state or replay
            val latestUserSnap = runCatching { db.collection("users").document(uid).get().await() }.getOrNull()
            val serverProfile = runCatching {
                latestUserSnap?.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.getOrNull() ?: profile

            val serverLastPaymentId = latestUserSnap?.getString("lastPaymentId").orEmpty()
            if (serverLastPaymentId.isNotBlank() && serverLastPaymentId == cleanPayId) {
                // Idempotent success if this exact payment was already applied on the user document
                val wasAlreadyQueued = serverProfile.queuedPlans.any { it.paymentId == cleanPayId }
                return Result.success(serverProfile to wasAlreadyQueued)
            }

            // 2. Cross-verify against payment_records on server if present
            val payRecSnap = runCatching { db.collection("payment_records").document(resolvedPayRecDocId).get().await() }.getOrNull()
            val verifiedPaidAmountInr = if (payRecSnap != null && payRecSnap.exists()) {
                val recOwner = payRecSnap.getString("userId").orEmpty()
                if (recOwner.isNotBlank() && recOwner != uid) {
                    logSecurityTamperAlert(
                        userId = uid,
                        userEmail = serverProfile.email,
                        category = "unverified_subscription_attempt",
                        severity = "critical",
                        summary = "Cross-account payment_record mismatch on $resolvedPayRecDocId",
                        details = "Record userId=$recOwner, caller=$uid",
                        deviceId = serverProfile.activeDeviceId
                    )
                    return Result.failure(IllegalStateException("Payment record ownership mismatch."))
                }
                (payRecSnap.getLong("amountInr")?.toInt() ?: totalPaidInr).coerceAtLeast(1)
            } else {
                totalPaidInr.coerceAtLeast(1)
            }

            val nowMillis = System.currentTimeMillis()
            val todayKey = DeviceUtils.formatDateKey(Date(nowMillis))
            val currentlyActivePaid = serverProfile.hasActivePaidPlan(nowMillis)
            val existingQueue = serverProfile.queuedPlans

            // 3. Enforce strict maximum of 2 plans per account: at most 1 Active plan and 1 Backup plan
            if (currentlyActivePaid && existingQueue.size >= UserProfile.MAX_BACKUP_PLANS) {
                return Result.failure(
                    IllegalStateException(UserProfile.MAX_PLANS_LIMIT_MESSAGE)
                )
            }

            val planQuota = plan.dailyCredits.toLong().coerceIn(3L, 2000L)
            val grantedAiCredits = plan.effectiveAiCredits.toLong().coerceAtLeast(planQuota)
            val serverPrevAiCredits = (latestUserSnap?.getLong("aiCreditsRemaining") ?: serverProfile.aiCreditsRemaining).coerceAtLeast(0L)
            val newAiCredits = serverPrevAiCredits + grantedAiCredits
            val serverPrevPaid = (latestUserSnap?.getLong("totalPaidInr") ?: serverProfile.totalPaidInr).coerceAtLeast(0L)
            val serverPrevCount = (latestUserSnap?.getLong("successfulPaymentsCount") ?: serverProfile.successfulPaymentsCount).coerceAtLeast(0L)
            val newTotalPaid = serverPrevPaid + verifiedPaidAmountInr.toLong().coerceAtLeast(1L)
            val newSuccessCount = serverPrevCount + 1L

            // Strictly pre-GST base amount for referral commission calculation
            val verifiedBaseAmountInr = if (payRecSnap != null && payRecSnap.exists()) {
                (payRecSnap.getLong("baseAmountInr")?.toInt() ?: 0).takeIf { it > 0 }
                    ?: if (baseAmountInr > 0) baseAmountInr else plan.priceInr
            } else {
                if (baseAmountInr > 0) baseAmountInr else plan.priceInr
            }.coerceAtLeast(1)

            val updatedProfile: UserProfile
            val wasQueued: Boolean

            // 4. Activate or queue as Backup plan strictly on the paying user's document (users/$uid)
            if (currentlyActivePaid) {
                val newEntry = QueuedPlanEntry(
                    planId = plan.id,
                    planName = plan.name,
                    durationDays = plan.durationDays.toLong(),
                    dailyCredits = planQuota,
                    paymentId = cleanPayId,
                    subscriptionId = cleanSubId,
                    amountInr = verifiedPaidAmountInr.toLong(),
                    queuedAtMillis = nowMillis
                )
                val updatedQueue = listOf(newEntry)
                val safeActiveQuota = serverProfile.dailyPlanQuota.coerceIn(3L, 2000L)
                val safeFreeCredits = serverProfile.dailyFreeCredits.coerceIn(0L, 2000L)
                db.collection("users").document(uid).update(
                    mapOf(
                        "planId" to serverProfile.planId,
                        "planName" to serverProfile.planName,
                        "dailyPlanQuota" to safeActiveQuota,
                        "dailyFreeCredits" to safeFreeCredits,
                        "aiCreditsRemaining" to newAiCredits,
                        "isSubscribed" to true,
                        "subscriptionStatus" to "active",
                        "planExpiresAt" to serverProfile.planExpiresAt,
                        "subscriptionExpiresAt" to serverProfile.planExpiresAt,
                        "queuedPlans" to updatedQueue.map { it.toFirestoreMap() },
                        "lastPaymentId" to cleanPayId,
                        "totalPaidInr" to newTotalPaid,
                        "successfulPaymentsCount" to newSuccessCount,
                        "lastResetDate" to serverProfile.lastResetDate.ifBlank { todayKey },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                runCatching {
                    coreRepo.logCreditTransaction(
                        uid = uid,
                        type = "plan_queued",
                        delta = 0L,
                        title = "Backup Plan Queued: ${plan.name} • $cleanSubId (+$grantedAiCredits AI credits)",
                        modelUsed = plan.name,
                        amountInr = verifiedPaidAmountInr.toLong(),
                        paymentId = cleanPayId
                    )
                }
                updatedProfile = serverProfile.copy(
                    queuedPlans = updatedQueue,
                    aiCreditsRemaining = newAiCredits,
                    isSubscribed = true,
                    subscriptionStatus = "active",
                    lastPaymentId = cleanPayId,
                    totalPaidInr = newTotalPaid,
                    successfulPaymentsCount = newSuccessCount
                )
                wasQueued = true
            } else {
                val expiresAt = Timestamp(Date(nowMillis + plan.durationDays.toLong() * 86_400_000L))
                db.collection("users").document(uid).update(
                    mapOf(
                        "planId" to plan.id,
                        "planName" to plan.name,
                        "dailyPlanQuota" to planQuota,
                        "dailyFreeCredits" to planQuota,
                        "aiCreditsRemaining" to newAiCredits,
                        "isSubscribed" to true,
                        "subscriptionStatus" to "active",
                        "planExpiresAt" to expiresAt,
                        "subscriptionExpiresAt" to expiresAt,
                        "queuedPlans" to existingQueue.take(UserProfile.MAX_BACKUP_PLANS).map { it.toFirestoreMap() },
                        "lastPaymentId" to cleanPayId,
                        "activeSubscriptionId" to cleanSubId,
                        "totalPaidInr" to newTotalPaid,
                        "successfulPaymentsCount" to newSuccessCount,
                        "lastResetDate" to todayKey,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                runCatching {
                    coreRepo.logCreditTransaction(
                        uid = uid,
                        type = "plan_upgrade",
                        delta = 0L,
                        title = "Activated ${plan.name} • $cleanSubId (+$grantedAiCredits AI credits • ${DeviceUtils.formatInr(verifiedPaidAmountInr)})",
                        modelUsed = plan.name,
                        amountInr = verifiedPaidAmountInr.toLong(),
                        paymentId = cleanPayId
                    )
                }
                updatedProfile = serverProfile.copy(
                    planId = plan.id,
                    planName = plan.name,
                    dailyPlanQuota = planQuota,
                    dailyFreeCredits = planQuota,
                    aiCreditsRemaining = newAiCredits,
                    isSubscribed = true,
                    subscriptionStatus = "active",
                    planExpiresAt = expiresAt,
                    subscriptionExpiresAt = expiresAt,
                    lastResetDate = todayKey,
                    lastPaymentId = cleanPayId,
                    activeSubscriptionId = cleanSubId,
                    totalPaidInr = newTotalPaid,
                    successfulPaymentsCount = newSuccessCount
                )
                wasQueued = false
            }

            // 5. Append immutable hash-chained subscription record to subscriber's ledger (non-blocking)
            runCatching {
                appendWalletLedgerChainEntry(
                    targetUserId = uid,
                    txType = "subscription_activate",
                    deltaInr = verifiedPaidAmountInr.toLong(),
                    balanceAfterInr = newTotalPaid,
                    refId = cleanPayId,
                    summary = "${if (wasQueued) "Queued Backup Plan" else "Activated"} ${plan.name} ($cleanSubId • ₹$verifiedPaidAmountInr)"
                )
            }

            // 6. Safely credit recurring referral commission strictly on Base Plan Price (excluding GST)
            runCatching {
                creditReferralCommissionSafely(
                    payingUserUid = uid,
                    payingUserProfile = updatedProfile,
                    latestUserSnap = latestUserSnap,
                    plan = plan,
                    cleanPayId = cleanPayId,
                    baseAmountExclGstInr = verifiedBaseAmountInr,
                    referralConfig = referralConfig,
                    nowMillis = nowMillis
                )
            }

            Result.success(updatedProfile to wasQueued)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Credits ONLY the referral commission reward to the referrer's (`serverReferredByUid`) referral wallet.
     * Strictly isolated: NEVER updates `users/{serverReferredByUid}` (never activates, grants, or extends a subscription plan
     * on the referrer's account) and never throws exceptions that could disrupt the paying user's subscription status.
     */
    private suspend fun creditReferralCommissionSafely(
        payingUserUid: String,
        payingUserProfile: UserProfile,
        latestUserSnap: DocumentSnapshot?,
        plan: SubscriptionPlanConfig,
        cleanPayId: String,
        baseAmountExclGstInr: Int,
        referralConfig: ReferralConfig,
        nowMillis: Long
    ) {
        val serverReferredByUid = latestUserSnap?.getString("referredByUid").orEmpty()
            .ifBlank { payingUserProfile.referredByUid }
            .trim()
        val serverReferredByCode = DeviceUtils.normalizeReferralCode(
            latestUserSnap?.getString("referredByCode").orEmpty().ifBlank { payingUserProfile.referredByCode }
        )
        val serverReferredByName = latestUserSnap?.getString("referredByName").orEmpty()
            .ifBlank { payingUserProfile.referredByName }
            .trim()

        // Guard: Never credit if referrals are disabled, no referrer exists, or self-referral
        if (!referralConfig.globalEnabled ||
            serverReferredByUid.isBlank() ||
            serverReferredByUid == payingUserUid ||
            !DeviceUtils.isValidReferralCodeFormat(serverReferredByCode)
        ) {
            return
        }

        // STRICTLY calculate referral commission on Base Plan Price ONLY (never including GST)
        val paidBase = (if (baseAmountExclGstInr > 0) baseAmountExclGstInr else plan.priceInr).coerceIn(1, 100000)
        val commPercent = referralConfig.effectiveCommissionPercent.coerceIn(1, 90)
        val commissionExact = kotlin.math.round((paidBase * commPercent.toDouble())).div(100.0).coerceAtLeast(0.01)
        val bonusInr = ((paidBase * commPercent + 50) / 100).coerceIn(1, 50000)
        val safePayKey = DeviceUtils.sanitizeId(cleanPayId)
        val rewardDocId = DeviceUtils.sanitizeId("ref_${payingUserUid}_$safePayKey")

        val chainMeta = runCatching {
            appendWalletLedgerChainEntry(
                targetUserId = serverReferredByUid,
                txType = "commission_credit",
                deltaInr = bonusInr.toLong(),
                balanceAfterInr = bonusInr.toLong(),
                refId = rewardDocId,
                summary = "+₹$bonusInr ($commPercent% of ₹$paidBase base excl. GST) from ${payingUserProfile.fullName.take(36)} (${plan.name.take(32)})",
                explicitEntryId = rewardDocId
            )
        }.getOrDefault(Triple(1L, DeviceUtils.GENESIS_LEDGER_HASH, ""))

        val rewardPayload = mutableMapOf<String, Any>(
            "referrerUid" to serverReferredByUid,
            "referrerCode" to serverReferredByCode,
            "referrerName" to serverReferredByName.ifBlank { "Creator" }.take(80),
            "refereeUid" to payingUserUid,
            "refereeName" to payingUserProfile.fullName.take(80),
            "planId" to plan.id,
            "planName" to plan.name.take(80),
            "paymentId" to cleanPayId,
            "bonusInr" to bonusInr.toLong(),
            "paidAmountInr" to paidBase.toLong(),
            "commissionBaseAmount" to paidBase.toLong(),
            "commissionPercent" to commPercent,
            "commissionCredited" to commissionExact,
            "seqNumber" to chainMeta.first,
            "prevTxHash" to chainMeta.second,
            "txHash" to chainMeta.third,
            "status" to "unlocked",
            "unlocksAtMillis" to nowMillis,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        runCatching {
            db.collection("referral_rewards").document(rewardDocId).set(rewardPayload).await()
        }

        runCatching {
            val referrerLogPayload = mapOf(
                "userId" to serverReferredByUid,
                "type" to "referral_reward",
                "delta" to 0L,
                "title" to "Referral Commission (+₹$bonusInr • $commPercent% of ₹$paidBase base excl. GST) — ${payingUserProfile.fullName.take(36)}",
                "modelUsed" to "Code: $serverReferredByCode",
                "amountInr" to bonusInr.toLong(),
                "paymentId" to cleanPayId.take(100),
                "expiresAtMillis" to (nowMillis + 30L * 24L * 60L * 60L * 1000L),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("users")
                .document(serverReferredByUid)
                .collection("credit_logs")
                .document(rewardDocId)
                .set(referrerLogPayload)
                .await()
        }
    }

    // --- 2. Pending / Failed Subscription Reports ---
    suspend fun submitPendingSubscriptionReport(
        profile: UserProfile,
        plan: SubscriptionPlanConfig,
        amountPaidInr: Int,
        paymentReference: String,
        whatsappNumber: String,
        issueNote: String,
        subscriptionId: String = "",
        paymentStatus: String = "pending"
    ): Result<PendingSubscriptionReport> {
        val uid = auth.currentUser?.uid
            ?: profile.userId.takeIf { it.isNotBlank() }
            ?: return Result.failure(IllegalStateException("Please sign in to submit a subscription report."))

        val whatsappError = com.example.data.model.validateReportWhatsappNumber(whatsappNumber)
        if (whatsappError != null) {
            return Result.failure(IllegalArgumentException(whatsappError))
        }

        val cleanWhatsapp = com.example.data.model.normalizeReportWhatsappNumber(whatsappNumber).take(24)
        val cleanPaymentStatus = if (paymentStatus.trim().equals("failed", ignoreCase = true)) "failed" else "pending"
        val cleanSub = subscriptionId.trim().take(60)
        val cleanRef = paymentReference.trim().take(120).ifBlank {
            cleanSub.ifBlank { "Not provided" }
        }
        val statusLabel = if (cleanPaymentStatus == "failed") "Failed" else "Pending"
        val cleanNote = issueNote.trim().take(800).ifBlank {
            "$statusLabel subscription payment reported by user (WhatsApp: $cleanWhatsapp)."
        }

        val safeEmail = profile.email.trim()
            .ifBlank { auth.currentUser?.email.orEmpty().trim() }
            .ifBlank { "${uid.take(8)}@minesaf.in" }
            .take(120)
        val safeName = profile.fullName.trim()
            .ifBlank { auth.currentUser?.displayName.orEmpty().trim() }
            .ifBlank { safeEmail.substringBefore('@').ifBlank { "Creator" } }
            .take(80)
        val safePlanId = plan.id.trim()
            .takeIf { it.isNotBlank() && it != "free" }
            ?: "plan_1m"
        val safePlanName = plan.name.trim()
            .ifBlank { "Subscription Plan" }
            .take(80)
        val safeAmount = amountPaidInr.coerceIn(1, 100000).toLong()

        val path = "pending_subscription_reports"
        return try {
            val docRef = db.collection("pending_subscription_reports").document()
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "userEmail" to safeEmail,
                "userName" to safeName,
                "whatsappNumber" to cleanWhatsapp,
                "paymentStatus" to cleanPaymentStatus,
                "planId" to safePlanId,
                "planName" to safePlanName,
                "amountPaidInr" to safeAmount,
                "paymentReference" to cleanRef,
                "issueNote" to cleanNote,
                "status" to "pending",
                "adminNote" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanSub.isNotBlank()) {
                payload["subscriptionId"] = cleanSub
            }
            docRef.set(payload).await()
            val nowTs = Timestamp.now()
            Result.success(
                PendingSubscriptionReport(
                    id = docRef.id,
                    userId = uid,
                    userEmail = safeEmail,
                    userName = safeName,
                    whatsappNumber = cleanWhatsapp,
                    paymentStatus = cleanPaymentStatus,
                    subscriptionId = cleanSub,
                    planId = safePlanId,
                    planName = safePlanName,
                    amountPaidInr = safeAmount,
                    paymentReference = cleanRef,
                    issueNote = cleanNote,
                    status = "pending",
                    adminNote = "",
                    createdAt = nowTs,
                    updatedAt = nowTs
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeMyPendingReports(uid: String): Flow<List<PendingSubscriptionReport>> = flow {
        emitAll(
            db.collection("pending_subscription_reports")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PendingSubscriptionReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }

    // --- 3. Manual Referral Code Entry & Live Referral Rewards ---
    suspend fun claimReferralCodeManually(profile: UserProfile, rawCode: String): Result<UserProfile> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        if (profile.referredByCode.isNotBlank()) {
            val lockedOwner = profile.referredByName.ifBlank { "Creator" }
            logSecurityTamperAlert(
                userId = uid,
                userEmail = profile.email,
                category = "multi_code_lock_attempt",
                severity = "warning",
                summary = "Attempted to apply second referral code '$rawCode' while '${profile.referredByCode}' is already locked",
                details = "Locked Referrer: $lockedOwner (${profile.referredByUid})",
                deviceId = profile.activeDeviceId
            )
            return Result.failure(
                IllegalStateException(
                    "You have already used $lockedOwner's referral code (${profile.referredByCode}). Only one referral code is allowed per account."
                )
            )
        }
        val code = DeviceUtils.normalizeReferralCode(rawCode)
        if (!DeviceUtils.isValidReferralCodeFormat(code)) {
            return Result.failure(IllegalArgumentException("Enter a valid referral code (e.g., fsqnov1234 or msr9826)."))
        }
        if (code.equals(profile.referralCode, ignoreCase = true)) {
            logSecurityTamperAlert(
                userId = uid,
                userEmail = profile.email,
                category = "self_referral_attempt",
                severity = "high",
                summary = "Blocked self-referral attempt with own code '$code'",
                details = "User UID: $uid, Email: ${profile.email}",
                deviceId = profile.activeDeviceId
            )
            return Result.failure(IllegalArgumentException("Self-referral blocked: You cannot apply your own referral code."))
        }
        return try {
            // Double-check live Firestore user document to enforce permanent single-code lock & 7-day creation window
            val latestSelfSnap = runCatching { db.collection("users").document(uid).get().await() }.getOrNull()
            val serverCreatedAtMillis = latestSelfSnap?.getTimestamp("createdAt")?.toDate()?.time
                ?: profile.createdAt?.toDate()?.time
                ?: 0L
            val sevenDaysMs = 7L * 24L * 60L * 60L * 1000L
            if (serverCreatedAtMillis > 0L && (System.currentTimeMillis() - serverCreatedAtMillis) > sevenDaysMs) {
                return Result.failure(IllegalStateException("Referral code entry is no longer available."))
            }
            val existingCodeOnServer = latestSelfSnap?.getString("referredByCode").orEmpty()
            val ownCodeOnServer = latestSelfSnap?.getString("referralCode").orEmpty()
            if (code.equals(ownCodeOnServer, ignoreCase = true)) {
                logSecurityTamperAlert(
                    userId = uid,
                    userEmail = profile.email,
                    category = "self_referral_attempt",
                    severity = "high",
                    summary = "Blocked server-verified self-referral attempt with own code '$code'",
                    details = "User UID: $uid",
                    deviceId = profile.activeDeviceId
                )
                return Result.failure(IllegalArgumentException("Self-referral blocked: You cannot apply your own referral code."))
            }
            if (existingCodeOnServer.isNotBlank()) {
                val existingNameOnServer = latestSelfSnap?.getString("referredByName").orEmpty().ifBlank { "Creator" }
                logSecurityTamperAlert(
                    userId = uid,
                    userEmail = profile.email,
                    category = "multi_code_lock_attempt",
                    severity = "high",
                    summary = "Blocked client-side bypass attempt to overwrite locked referral code '$existingCodeOnServer' with '$code'",
                    details = "Existing referrer: $existingNameOnServer",
                    deviceId = profile.activeDeviceId
                )
                return Result.failure(
                    IllegalStateException(
                        "You have already used $existingNameOnServer's referral code ($existingCodeOnServer). Only one referral code is allowed per account."
                    )
                )
            }

            val doc = db.collection("referral_codes").document(code).get().await()
            if (!doc.exists()) {
                return Result.failure(IllegalArgumentException("Referral code '$code' does not exist."))
            }
            val ownerUid = doc.getString("ownerUid").orEmpty()
            val ownerName = doc.getString("ownerDisplayName").orEmpty().ifBlank { "Creator" }
            if (ownerUid.isBlank() || ownerUid == uid) {
                logSecurityTamperAlert(
                    userId = uid,
                    userEmail = profile.email,
                    category = "self_referral_attempt",
                    severity = "high",
                    summary = "Blocked self-referral attempt where code '$code' resolves to caller UID ($uid)",
                    details = "Code: $code",
                    deviceId = profile.activeDeviceId
                )
                return Result.failure(IllegalArgumentException("Self-referral blocked: You cannot apply your own referral code."))
            }

            // Block reverse / mutual usage: if ownerUid has already used uid's referral code, reject
            val reversePairSnap = runCatching {
                db.collection("referral_rewards").document("ref_${ownerUid}_by_$uid").get().await()
            }.getOrNull()
            val legacyReverseSnap = runCatching {
                db.collection("referral_rewards").document("ref_$ownerUid").get().await()
            }.getOrNull()
            val reverseQuerySnap = runCatching {
                db.collection("referral_rewards")
                    .whereEqualTo("referrerUid", uid)
                    .whereEqualTo("refereeUid", ownerUid)
                    .limit(1)
                    .get()
                    .await()
            }.getOrNull()
            val ownerUserSnap = runCatching { db.collection("users").document(ownerUid).get().await() }.getOrNull()
            val ownerReferredByUid = ownerUserSnap?.getString("referredByUid").orEmpty()
            val ownerActiveDeviceId = ownerUserSnap?.getString("activeDeviceId").orEmpty()

            // Device-level self-referral check: block if both accounts are bound to the exact same physical device
            if (ownerActiveDeviceId.isNotBlank() &&
                profile.activeDeviceId.isNotBlank() &&
                ownerActiveDeviceId == profile.activeDeviceId
            ) {
                logSecurityTamperAlert(
                    userId = uid,
                    userEmail = profile.email,
                    category = "self_referral_attempt",
                    severity = "critical",
                    summary = "Blocked same-device self-referral attempt between $uid and $ownerUid",
                    details = "Shared Device ID: ${profile.activeDeviceId}, Code: $code",
                    deviceId = profile.activeDeviceId
                )
                return Result.failure(
                    IllegalArgumentException("Self-referral blocked: Cannot apply a referral code from the same device.")
                )
            }

            val isReverseReferral = ownerReferredByUid == uid ||
                reversePairSnap?.exists() == true ||
                (legacyReverseSnap?.exists() == true && legacyReverseSnap.getString("referrerUid") == uid) ||
                (reverseQuerySnap != null && !reverseQuerySnap.isEmpty)

            if (isReverseReferral) {
                logSecurityTamperAlert(
                    userId = uid,
                    userEmail = profile.email,
                    category = "reverse_referral_attempt",
                    severity = "high",
                    summary = "Blocked reverse referral attempt: $uid tried to use $ownerName's code ($code)",
                    details = "Referrer $ownerUid was already referred by $uid",
                    deviceId = profile.activeDeviceId
                )
                return Result.failure(
                    IllegalArgumentException(
                        "Reverse referral is not allowed: $ownerName is already referred by your code, so you cannot use their referral code."
                    )
                )
            }

            val referralConfigSnap = runCatching { db.collection("app_config").document("referral").get().await() }.getOrNull()
            val pMap = referralConfigSnap?.get("payload") as? Map<*, *>
            val commPercent = ((pMap?.get("commissionPercent") as? Number)?.toInt() ?: 10).coerceIn(1, 90)
            val rewardInr = ((pMap?.get("firstSubRewardInr") as? Number)?.toInt() ?: 30).coerceIn(1, 500)

            db.collection("users").document(uid).update(
                mapOf(
                    "referredByCode" to code,
                    "referredByUid" to ownerUid,
                    "referredByName" to ownerName.take(80),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val linkDocId = "ref_${uid}_by_$ownerUid"
            val chainMeta = runCatching {
                appendWalletLedgerChainEntry(
                    targetUserId = ownerUid,
                    txType = "referral_link",
                    deltaInr = 0L,
                    balanceAfterInr = 0L,
                    refId = linkDocId,
                    summary = "${profile.fullName.take(36)} linked referral code $code (In Progress)",
                    explicitEntryId = linkDocId
                )
            }.getOrDefault(Triple(1L, DeviceUtils.GENESIS_LEDGER_HASH, ""))

            val inProgressPayload = mapOf(
                "referrerUid" to ownerUid,
                "referrerCode" to code,
                "referrerName" to ownerName.take(80),
                "refereeUid" to uid,
                "refereeName" to profile.fullName.take(80),
                "planId" to "",
                "planName" to "Referral Linked • In Progress",
                "paymentId" to "",
                "bonusInr" to rewardInr.toLong(),
                "paidAmountInr" to 0L,
                "commissionPercent" to commPercent,
                "seqNumber" to chainMeta.first,
                "prevTxHash" to chainMeta.second,
                "txHash" to chainMeta.third,
                "status" to "in_progress",
                "unlocksAtMillis" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            runCatching {
                db.collection("referral_rewards").document(linkDocId)
                    .set(inProgressPayload).await()
            }
            runCatching {
                db.collection("referral_rewards").document("ref_$uid")
                    .set(inProgressPayload).await()
            }

            Result.success(
                profile.copy(
                    referredByCode = code,
                    referredByUid = ownerUid,
                    referredByName = ownerName
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val msg = e.localizedMessage.orEmpty()
            if (msg.contains("PERMISSION_DENIED", ignoreCase = true)) {
                logSecurityTamperAlert(
                    userId = uid,
                    userEmail = profile.email,
                    category = "reverse_referral_attempt",
                    severity = "high",
                    summary = "Firestore security rules rejected referral claim '$code' for user $uid",
                    details = msg.take(300),
                    deviceId = profile.activeDeviceId
                )
                return Result.failure(
                    IllegalArgumentException(
                        "Unable to apply this referral code. Either a referral code is already locked on your account or reverse/self referral is blocked."
                    )
                )
            }
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    fun observeMyReferralRewards(uid: String): Flow<List<ReferralReward>> = flow {
        emitAll(
            db.collection("referral_rewards")
                .whereEqualTo("referrerUid", uid)
                .snapshots()
                .map { snap ->
                    val raw = snap.toObjects(ReferralReward::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    // Deduplicate any dual in_progress link records for the same referee, while keeping every distinct subscription purchase reward
                    val deduplicated = mutableListOf<ReferralReward>()
                    val seenInProgressReferees = mutableSetOf<String>()
                    val seenPaymentKeys = mutableSetOf<String>()
                    val sorted = raw.sortedByDescending { (it.updatedAt ?: it.createdAt)?.toDate()?.time ?: it.unlocksAtMillis }
                    val refereesWithPurchases = sorted
                        .filter { it.status != "in_progress" && it.paymentId.isNotBlank() }
                        .map { it.refereeUid }
                        .toSet()

                    for (item in sorted) {
                        // Server-side sanity check: ignore any self-referral or malformed reward
                        if (item.referrerUid.isNotBlank() && item.referrerUid == item.refereeUid) continue
                        if (item.status == "in_progress" || item.paymentId.isBlank()) {
                            // If this referee hasn't made a purchase yet, show 1 In Progress card for them
                            if (item.refereeUid !in refereesWithPurchases && seenInProgressReferees.add(item.refereeUid)) {
                                deduplicated.add(item)
                            }
                        } else {
                            val payKey = "${item.refereeUid}_${item.paymentId}"
                            if (seenPaymentKeys.add(payKey)) {
                                deduplicated.add(item)
                            }
                        }
                    }
                    deduplicated
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }

    // --- 4. Withdrawals (Gift Card Vouchers ₹51+ & UPI/Bank ₹100–₹50,000) ---
    suspend fun submitWithdrawalRequest(
        profile: UserProfile,
        type: String, // "voucher", "upi", "bank"
        amountInr: Int,
        availableUnlockedInr: Int,
        referralConfig: ReferralConfig,
        voucherBrand: String = "",
        upiId: String = "",
        bankAccountNumber: String = "",
        ifscCode: String = "",
        accountHolderName: String = ""
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        if (!referralConfig.globalEnabled || profile.referralBlocked) {
            return Result.failure(IllegalStateException("Referral withdrawals are currently disabled for this account."))
        }
        if (!referralConfig.isWithdrawalOpenToday()) {
            return Result.failure(
                IllegalStateException(
                    "Withdrawals are locked from the ${referralConfig.lockedWindowBeforeStartLabel()}. You can submit withdrawals during the monthly window: ${referralConfig.withdrawalWindowLabel()}."
                )
            )
        }
        if (amountInr > availableUnlockedInr) {
            return Result.failure(IllegalArgumentException("Insufficient unlocked referral balance (₹$availableUnlockedInr available)."))
        }

        val cleanBrand = voucherBrand.trim()
        val cleanUpi = upiId.trim()
        val cleanAccount = bankAccountNumber.trim()
        val cleanIfsc = ifscCode.trim().uppercase(Locale.US)
        val cleanHolder = accountHolderName.trim().take(80)
        val minVoucher = referralConfig.minVoucherInr.coerceAtLeast(51)
        val minBankUpi = referralConfig.minBankUpiInr.coerceAtLeast(100)

        when (type) {
            "voucher" -> {
                if (amountInr < minVoucher) {
                    return Result.failure(IllegalArgumentException("Gift Card Vouchers require a minimum of ₹$minVoucher."))
                }
                if (cleanBrand !in VOUCHER_BRANDS) {
                    return Result.failure(IllegalArgumentException("Select a valid voucher brand: Flipkart, Amazon, Zomato, Swiggy, or PhonePe."))
                }
            }
            "upi" -> {
                if (amountInr < minBankUpi || amountInr > referralConfig.maxBankUpiInr) {
                    return Result.failure(IllegalArgumentException("UPI transfers must be between ₹$minBankUpi and ₹${referralConfig.maxBankUpiInr}."))
                }
                if (!DeviceUtils.isValidUpiId(cleanUpi)) {
                    return Result.failure(IllegalArgumentException("Enter a valid UPI ID (e.g., name@okaxis or mobile@ybl)."))
                }
            }
            "bank" -> {
                if (amountInr < minBankUpi || amountInr > referralConfig.maxBankUpiInr) {
                    return Result.failure(IllegalArgumentException("Bank transfers must be between ₹$minBankUpi and ₹${referralConfig.maxBankUpiInr}."))
                }
                if (cleanHolder.length < 2) {
                    return Result.failure(IllegalArgumentException("Enter the bank account holder's full name."))
                }
                if (!DeviceUtils.isValidBankAccount(cleanAccount)) {
                    return Result.failure(IllegalArgumentException("Enter a valid numeric bank account number (6–32 digits)."))
                }
                if (!DeviceUtils.isValidIfsc(cleanIfsc)) {
                    return Result.failure(IllegalArgumentException("Enter a valid 11-character IFSC code (e.g., SBIN0001234)."))
                }
            }
            else -> return Result.failure(IllegalArgumentException("Unsupported withdrawal type."))
        }

        val path = "withdrawal_requests"
        return try {
            // 1. Verify append-only wallet hash chain integrity before allowing any payout request
            val chainStatus = verifyWalletChainIntegrity(uid)
            if (!chainStatus.isChainIntact) {
                logSecurityTamperAlert(
                    userId = uid,
                    userEmail = profile.email,
                    category = "wallet_chain_mismatch",
                    severity = "critical",
                    summary = "Blocked withdrawal of ₹$amountInr due to broken wallet hash chain: ${chainStatus.mismatchReason}",
                    details = "HeadSeq=${chainStatus.headSeqNumber}, HeadHash=${chainStatus.headTxHash}",
                    deviceId = profile.activeDeviceId
                )
                return Result.failure(
                    IllegalStateException("Security verification failed: Wallet ledger hash chain mismatch detected. This attempt has been logged for Admin review.")
                )
            }

            // 2. Recompute true unlocked balance & reserved withdrawals directly from live Firestore server documents
            val (serverUnlockedInr, serverReservedInr, serverAvailableInr) = computeServerVerifiedWalletBalance(uid)
            if (amountInr > serverAvailableInr || serverUnlockedInr < amountInr) {
                logSecurityTamperAlert(
                    userId = uid,
                    userEmail = profile.email,
                    category = "withdrawal_balance_tamper",
                    severity = "critical",
                    summary = "Blocked tampered withdrawal request of ₹$amountInr (Server verified available: ₹$serverAvailableInr, Client claimed: ₹$availableUnlockedInr)",
                    details = "ServerUnlocked=₹$serverUnlockedInr, ServerReserved=₹$serverReservedInr, Type=$type",
                    deviceId = profile.activeDeviceId
                )
                return Result.failure(
                    IllegalArgumentException(
                        "Server verification rejected this withdrawal: Verified available balance is ₹$serverAvailableInr (requested ₹$amountInr)."
                    )
                )
            }

            val reqDocRef = db.collection("withdrawal_requests").document()
            val balanceAfter = (serverAvailableInr - amountInr).coerceAtLeast(0).toLong()
            val chainMeta = appendWalletLedgerChainEntry(
                targetUserId = uid,
                txType = "withdrawal_request",
                deltaInr = -amountInr.toLong(),
                balanceAfterInr = balanceAfter,
                refId = reqDocRef.id,
                summary = "Withdrawal request -₹$amountInr (${type.uppercase(Locale.US)}) • Balance after: ₹$balanceAfter",
                explicitEntryId = "wd_${reqDocRef.id}"
            )

            reqDocRef.set(
                mapOf(
                    "userId" to uid,
                    "userEmail" to profile.email.take(120),
                    "userName" to profile.fullName.take(80),
                    "referralCode" to profile.referralCode.take(20),
                    "type" to type,
                    "amountInr" to amountInr.toLong(),
                    "voucherBrand" to if (type == "voucher") cleanBrand else "",
                    "upiId" to if (type == "upi") cleanUpi else "",
                    "bankAccountNumber" to if (type == "bank") cleanAccount else "",
                    "ifscCode" to if (type == "bank") cleanIfsc else "",
                    "accountHolderName" to if (type == "bank") cleanHolder else "",
                    "seqNumber" to chainMeta.first,
                    "prevTxHash" to chainMeta.second,
                    "txHash" to chainMeta.third,
                    "verifiedUnlockedInr" to serverUnlockedInr.toLong(),
                    "verifiedReservedInr" to serverReservedInr.toLong(),
                    "status" to "pending",
                    "voucherCode" to "",
                    "utrNumber" to "",
                    "adminNote" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeMyWithdrawalRequests(uid: String): Flow<List<WithdrawalRequest>> = flow {
        emitAll(
            db.collection("withdrawal_requests")
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WithdrawalRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    if (error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }

    // --- 5. Live Targeted + Broadcast Notifications ---
    fun observeNotifications(uid: String): Flow<List<UserNotification>> {
        val personalFlow = db.collection("users").document(uid).collection("notifications")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(40)
            .snapshots()
            .map { snap ->
                snap.toObjects(UserNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .map { it.copy(isBroadcast = false) }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(emptyList())
            }

        val broadcastFlow = db.collection("broadcast_notifications")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(20)
            .snapshots()
            .map { snap ->
                snap.toObjects(UserNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .map { it.copy(isBroadcast = true) }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(emptyList())
            }

        return combine(personalFlow, broadcastFlow) { personal, broadcasts ->
            (personal + broadcasts).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
    }

    suspend fun markNotificationRead(uid: String, notifId: String): Result<Unit> {
        return try {
            db.collection("users").document(uid).collection("notifications").document(notifId)
                .update("read", true)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
