package com.example.data.remote

import com.example.core.DeviceUtils
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.PaymentRecord
import com.example.data.model.PendingSubscriptionReport
import com.example.data.model.QueuedPlanEntry
import com.example.data.model.ReferralConfig
import com.example.data.model.ReferralReward
import com.example.data.model.SubscriptionPlanConfig
import com.example.data.model.UserNotification
import com.example.data.model.UserProfile
import com.example.data.model.VOUCHER_BRANDS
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

/**
 * Handles v2.1.0 live commerce & community flows:
 * - Subscription plan activation & automatic plan queueing after Razorpay payment
 * - Pending subscription issue reporting to Admin
 * - Manual referral code claim & 30-day held referral rewards
 * - Gift Card Voucher (₹200+) & UPI/Bank Transfer (₹1,000–₹50,000) withdrawal requests
 * - Real-time targeted + broadcast Admin notifications
 */
class MinesafCommerceRepository(
    private val coreRepo: MinesafFirestoreRepository
) {
    private val db get() = coreRepo.db
    private val auth get() = coreRepo.auth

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
        adminNote: String = ""
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val docId = DeviceUtils.sanitizeId("payrec_${subscriptionId.lowercase(Locale.US)}")
        return try {
            db.collection("payment_records").document(docId).set(
                mapOf(
                    "subscriptionId" to subscriptionId,
                    "paymentId" to "",
                    "orderId" to orderId.trim().take(128),
                    "userId" to uid,
                    "userName" to profile.fullName.take(80),
                    "userEmail" to profile.email.take(120).ifBlank { auth.currentUser?.email.orEmpty() },
                    "planId" to plan.id,
                    "planName" to plan.name.take(80),
                    "durationDays" to plan.durationDays.toLong().coerceIn(1L, 3650L),
                    "baseAmountInr" to baseAmountInr.toLong().coerceAtLeast(0L),
                    "gstAmountInr" to gstAmountInr.toLong().coerceAtLeast(0L),
                    "amountInr" to totalPaidInr.toLong().coerceAtLeast(1L),
                    "creditsGranted" to plan.dailyCredits.toLong().coerceIn(3L, 500L),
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
        fallbackMode: String = "test"
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        val cleanDocId = paymentRecordDocId.trim()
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
                        "planId" to fallbackPlan.id,
                        "planName" to fallbackPlan.name.take(80),
                        "durationDays" to fallbackPlan.durationDays.toLong().coerceIn(1L, 3650L),
                        "baseAmountInr" to fallbackBaseAmountInr.toLong().coerceAtLeast(0L),
                        "gstAmountInr" to fallbackGstAmountInr.toLong().coerceAtLeast(0L),
                        "amountInr" to fallbackTotalInr.toLong().coerceAtLeast(1L),
                        "creditsGranted" to fallbackPlan.dailyCredits.toLong().coerceIn(3L, 500L),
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
        referralConfig: ReferralConfig
    ): Result<Pair<UserProfile, Boolean>> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val cleanPayId = paymentId.trim()
        if (!Regex("^pay_[A-Za-z0-9]{10,}$").matches(cleanPayId)) {
            return Result.failure(IllegalArgumentException("Invalid Razorpay payment reference."))
        }
        val cleanSubId = subscriptionId.trim().ifBlank { DeviceUtils.generateSubscriptionId() }

        val path = "users/$uid"
        return try {
            val nowMillis = System.currentTimeMillis()
            val todayKey = DeviceUtils.formatDateKey(Date(nowMillis))
            val currentlyActivePaid = profile.hasActivePaidPlan(nowMillis)
            val planQuota = plan.dailyCredits.toLong().coerceIn(3L, 500L)
            val newTotalPaid = profile.totalPaidInr + totalPaidInr.toLong().coerceAtLeast(0L)
            val newSuccessCount = profile.successfulPaymentsCount + 1L

            val updatedProfile: UserProfile
            val wasQueued: Boolean

            if (currentlyActivePaid) {
                if (profile.queuedPlans.size >= 10) {
                    return Result.failure(IllegalStateException("Maximum of 10 queued plans reached."))
                }
                val newEntry = QueuedPlanEntry(
                    planId = plan.id,
                    planName = plan.name,
                    durationDays = plan.durationDays.toLong(),
                    dailyCredits = planQuota,
                    paymentId = cleanPayId,
                    subscriptionId = cleanSubId,
                    amountInr = totalPaidInr.toLong(),
                    queuedAtMillis = nowMillis
                )
                val updatedQueue = profile.queuedPlans + newEntry
                db.collection("users").document(uid).update(
                    mapOf(
                        "planId" to profile.planId,
                        "planName" to profile.planName,
                        "dailyPlanQuota" to profile.dailyPlanQuota,
                        "dailyFreeCredits" to profile.dailyFreeCredits,
                        "planExpiresAt" to profile.planExpiresAt,
                        "queuedPlans" to updatedQueue.map { it.toFirestoreMap() },
                        "lastPaymentId" to cleanPayId,
                        "totalPaidInr" to newTotalPaid,
                        "successfulPaymentsCount" to newSuccessCount,
                        "lastResetDate" to profile.lastResetDate.ifBlank { todayKey },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                coreRepo.logCreditTransaction(
                    uid = uid,
                    type = "plan_queued",
                    delta = 0L,
                    title = "Queued Next Plan: ${plan.name} • $cleanSubId (starts after ${profile.planName})",
                    modelUsed = plan.name,
                    amountInr = totalPaidInr.toLong(),
                    paymentId = cleanPayId
                )
                updatedProfile = profile.copy(
                    queuedPlans = updatedQueue,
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
                        "planExpiresAt" to expiresAt,
                        "queuedPlans" to profile.queuedPlans.map { it.toFirestoreMap() },
                        "lastPaymentId" to cleanPayId,
                        "activeSubscriptionId" to cleanSubId,
                        "totalPaidInr" to newTotalPaid,
                        "successfulPaymentsCount" to newSuccessCount,
                        "lastResetDate" to todayKey,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                coreRepo.logCreditTransaction(
                    uid = uid,
                    type = "plan_upgrade",
                    delta = 0L,
                    title = "Activated ${plan.name} • $cleanSubId (${plan.durationLabel} • ${DeviceUtils.formatInr(totalPaidInr)})",
                    modelUsed = plan.name,
                    amountInr = totalPaidInr.toLong(),
                    paymentId = cleanPayId
                )
                updatedProfile = profile.copy(
                    planId = plan.id,
                    planName = plan.name,
                    dailyPlanQuota = planQuota,
                    dailyFreeCredits = planQuota,
                    planExpiresAt = expiresAt,
                    lastResetDate = todayKey,
                    lastPaymentId = cleanPayId,
                    activeSubscriptionId = cleanSubId,
                    totalPaidInr = newTotalPaid,
                    successfulPaymentsCount = newSuccessCount
                )
                wasQueued = false
            }

            // Record instant Referral Reward for User A when referee buys first subscription
            if (referralConfig.globalEnabled &&
                profile.referredByUid.isNotBlank() &&
                profile.referredByUid != uid &&
                DeviceUtils.isValidReferralCodeFormat(profile.referredByCode)
            ) {
                val bonusInr = referralConfig.effectiveFirstSubRewardInr
                val rewardDocId = "ref_$uid"
                runCatching {
                    db.collection("referral_rewards").document(rewardDocId).set(
                        mapOf(
                            "referrerUid" to profile.referredByUid,
                            "referrerCode" to profile.referredByCode,
                            "referrerName" to profile.referredByName,
                            "refereeUid" to uid,
                            "refereeName" to profile.fullName.take(80),
                            "planId" to plan.id,
                            "planName" to plan.name.take(80),
                            "paymentId" to cleanPayId,
                            "bonusInr" to bonusInr.toLong(),
                            "status" to "unlocked",
                            "unlocksAtMillis" to nowMillis,
                            "updatedAt" to FieldValue.serverTimestamp()
                        ),
                        com.google.firebase.firestore.SetOptions.merge()
                    ).await()
                }
            }

            Result.success(updatedProfile to wasQueued)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- 2. Pending Subscription Reports ---
    suspend fun submitPendingSubscriptionReport(
        profile: UserProfile,
        plan: SubscriptionPlanConfig,
        amountPaidInr: Int,
        paymentReference: String,
        issueNote: String,
        subscriptionId: String = ""
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val cleanRef = paymentReference.trim().take(120)
        val cleanNote = issueNote.trim().take(800)
        if (cleanRef.length < 3) {
            return Result.failure(IllegalArgumentException("Enter your Razorpay Payment ID, Order ID, or UPI reference."))
        }
        if (cleanNote.length < 3) {
            return Result.failure(IllegalArgumentException("Briefly describe your pending subscription issue."))
        }
        val path = "pending_subscription_reports"
        return try {
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "userEmail" to profile.email.take(120).ifBlank { auth.currentUser?.email.orEmpty() },
                "userName" to profile.fullName.take(80),
                "planId" to plan.id,
                "planName" to plan.name.take(80),
                "amountPaidInr" to amountPaidInr.coerceIn(1, 100000).toLong(),
                "paymentReference" to cleanRef,
                "issueNote" to cleanNote,
                "status" to "pending",
                "adminNote" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val cleanSub = subscriptionId.trim()
            if (cleanSub.isNotBlank()) {
                payload["subscriptionId"] = cleanSub
            }
            db.collection("pending_subscription_reports").document().set(payload).await()
            Result.success(Unit)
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
    suspend fun claimReferralCodeManually(profile: UserProfile, rawCode: String): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        if (profile.referredByCode.isNotBlank()) {
            return Result.failure(IllegalStateException("You have already linked referral code '${profile.referredByCode}' (permanent lock)."))
        }
        val code = DeviceUtils.normalizeReferralCode(rawCode)
        if (!DeviceUtils.isValidReferralCodeFormat(code)) {
            return Result.failure(IllegalArgumentException("Enter a valid referral code (e.g., msr9826)."))
        }
        return try {
            val doc = db.collection("referral_codes").document(code).get().await()
            if (!doc.exists()) {
                return Result.failure(IllegalArgumentException("Referral code '$code' does not exist."))
            }
            val ownerUid = doc.getString("ownerUid").orEmpty()
            val ownerName = doc.getString("ownerDisplayName").orEmpty().ifBlank { "Creator" }
            if (ownerUid.isBlank() || ownerUid == uid) {
                return Result.failure(IllegalArgumentException("You cannot apply your own referral code."))
            }
            val ownerUserSnap = runCatching { db.collection("users").document(ownerUid).get().await() }.getOrNull()
            val ownerReferredByUid = ownerUserSnap?.getString("referredByUid").orEmpty()
            if (ownerReferredByUid == uid) {
                return Result.failure(IllegalArgumentException("Mutual or reverse referral is not allowed between these accounts."))
            }

            val referralConfigSnap = runCatching { db.collection("app_config").document("referral").get().await() }.getOrNull()
            val pMap = referralConfigSnap?.get("payload") as? Map<*, *>
            val rewardInr = ((pMap?.get("firstSubRewardInr") as? Number)?.toInt() ?: 30).coerceIn(1, 5000)

            db.collection("users").document(uid).update(
                mapOf(
                    "referredByCode" to code,
                    "referredByUid" to ownerUid,
                    "referredByName" to ownerName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            runCatching {
                db.collection("referral_rewards").document("ref_$uid").set(
                    mapOf(
                        "referrerUid" to ownerUid,
                        "referrerCode" to code,
                        "referrerName" to ownerName,
                        "refereeUid" to uid,
                        "refereeName" to profile.fullName.take(80),
                        "planId" to "",
                        "planName" to "Awaiting first subscription",
                        "paymentId" to "",
                        "bonusInr" to rewardInr.toLong(),
                        "status" to "in_progress",
                        "unlocksAtMillis" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(code)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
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
                    snap.toObjects(ReferralReward::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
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
        if (amountInr > availableUnlockedInr) {
            return Result.failure(IllegalArgumentException("Insufficient unlocked referral balance (₹$availableUnlockedInr available)."))
        }

        val cleanBrand = voucherBrand.trim()
        val cleanUpi = upiId.trim()
        val cleanAccount = bankAccountNumber.trim()
        val cleanIfsc = ifscCode.trim().uppercase(Locale.US)
        val cleanHolder = accountHolderName.trim().take(80)

        when (type) {
            "voucher" -> {
                if (amountInr < 51) {
                    return Result.failure(IllegalArgumentException("Gift Card Vouchers require a minimum of ₹51."))
                }
                if (cleanBrand !in VOUCHER_BRANDS) {
                    return Result.failure(IllegalArgumentException("Select a valid voucher brand: Flipkart, Amazon, Zomato, Swiggy, or PhonePe."))
                }
            }
            "upi" -> {
                if (amountInr < 100 || amountInr > referralConfig.maxBankUpiInr) {
                    return Result.failure(IllegalArgumentException("UPI transfers must be between ₹100 and ₹${referralConfig.maxBankUpiInr}."))
                }
                if (!DeviceUtils.isValidUpiId(cleanUpi)) {
                    return Result.failure(IllegalArgumentException("Enter a valid UPI ID (e.g., name@okaxis or mobile@ybl)."))
                }
            }
            "bank" -> {
                if (amountInr < 100 || amountInr > referralConfig.maxBankUpiInr) {
                    return Result.failure(IllegalArgumentException("Bank transfers must be between ₹100 and ₹${referralConfig.maxBankUpiInr}."))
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
            db.collection("withdrawal_requests").document().set(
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
