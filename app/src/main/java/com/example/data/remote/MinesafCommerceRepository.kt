package com.example.data.remote

import com.example.core.DeviceUtils
import com.example.core.OperationType
import com.example.core.handleFirestoreError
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

    // --- 1. Subscriptions & Automatic Plan Queueing ---
    suspend fun activateOrQueueSubscriptionPlan(
        profile: UserProfile,
        plan: SubscriptionPlanConfig,
        paymentId: String,
        totalPaidInr: Int,
        referralConfig: ReferralConfig
    ): Result<Pair<UserProfile, Boolean>> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val cleanPayId = paymentId.trim()
        if (!Regex("^pay_[a-zA-Z0-9]+$").matches(cleanPayId)) {
            return Result.failure(IllegalArgumentException("Invalid Razorpay payment reference."))
        }

        val path = "users/$uid"
        return try {
            val nowMillis = System.currentTimeMillis()
            val todayKey = DeviceUtils.formatDateKey(Date(nowMillis))
            val currentlyActivePaid = profile.hasActivePaidPlan(nowMillis)
            val planQuota = plan.dailyCredits.toLong().coerceIn(3L, 500L)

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
                        "lastResetDate" to profile.lastResetDate.ifBlank { todayKey },
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                coreRepo.logCreditTransaction(
                    uid = uid,
                    type = "plan_queued",
                    delta = 0L,
                    title = "Queued Next Plan: ${plan.name} (starts automatically after ${profile.planName})",
                    modelUsed = plan.name,
                    amountInr = totalPaidInr.toLong(),
                    paymentId = cleanPayId
                )
                updatedProfile = profile.copy(queuedPlans = updatedQueue, lastPaymentId = cleanPayId)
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
                        "lastResetDate" to todayKey,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                coreRepo.logCreditTransaction(
                    uid = uid,
                    type = "plan_upgrade",
                    delta = 0L,
                    title = "Activated ${plan.name} (${plan.durationLabel} • ${DeviceUtils.formatInr(totalPaidInr)} incl. GST)",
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
                    lastPaymentId = cleanPayId
                )
                wasQueued = false
            }

            // Record 30-day held Referral Reward for User A if this user was referred & plan qualifies
            if (referralConfig.globalEnabled &&
                profile.referredByUid.isNotBlank() &&
                profile.referredByUid != uid &&
                DeviceUtils.isValidReferralCodeFormat(profile.referredByCode)
            ) {
                val bonusInr = referralConfig.bonusForPlan(plan.id)
                if (bonusInr > 0) {
                    val holdMillis = referralConfig.holdDays.coerceIn(1, 90).toLong() * 86_400_000L
                    val rewardDocId = DeviceUtils.sanitizeId("rew_${cleanPayId}_${uid.take(8)}")
                    runCatching {
                        db.collection("referral_rewards").document(rewardDocId).set(
                            mapOf(
                                "referrerUid" to profile.referredByUid,
                                "referrerCode" to profile.referredByCode,
                                "refereeUid" to uid,
                                "refereeName" to profile.fullName.take(80),
                                "planId" to plan.id,
                                "planName" to plan.name.take(80),
                                "paymentId" to cleanPayId,
                                "bonusInr" to bonusInr.toLong(),
                                "status" to "pending_hold",
                                "unlocksAtMillis" to (nowMillis + holdMillis),
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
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
        issueNote: String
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
            db.collection("pending_subscription_reports").document().set(
                mapOf(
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
            ).await()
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
            return Result.failure(IllegalStateException("You have already linked referral code '${profile.referredByCode}'."))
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
            if (ownerUid.isBlank() || ownerUid == uid) {
                return Result.failure(IllegalArgumentException("You cannot apply your own referral code."))
            }
            db.collection("users").document(uid).update(
                mapOf(
                    "referredByCode" to code,
                    "referredByUid" to ownerUid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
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

    // --- 4. Withdrawals (Gift Card Vouchers ₹200+ & UPI/Bank ₹1,000–₹50,000) ---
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
            return Result.failure(IllegalArgumentException("Insufficient unlocked balance (₹$availableUnlockedInr available after 30-day hold)."))
        }

        val cleanBrand = voucherBrand.trim()
        val cleanUpi = upiId.trim()
        val cleanAccount = bankAccountNumber.trim()
        val cleanIfsc = ifscCode.trim().uppercase(Locale.US)
        val cleanHolder = accountHolderName.trim().take(80)

        when (type) {
            "voucher" -> {
                if (amountInr < referralConfig.minVoucherInr) {
                    return Result.failure(IllegalArgumentException("Gift Card Vouchers require a minimum of ₹${referralConfig.minVoucherInr}."))
                }
                if (cleanBrand !in VOUCHER_BRANDS) {
                    return Result.failure(IllegalArgumentException("Select a valid voucher brand: Flipkart, Amazon, Zomato, Swiggy, or PhonePe."))
                }
            }
            "upi" -> {
                if (availableUnlockedInr < referralConfig.minBankUpiInr) {
                    return Result.failure(IllegalArgumentException("UPI transfers unlock once your unlocked referral wallet reaches ₹${referralConfig.minBankUpiInr}."))
                }
                if (amountInr < referralConfig.minBankUpiInr || amountInr > referralConfig.maxBankUpiInr) {
                    return Result.failure(IllegalArgumentException("UPI transfers must be between ₹${referralConfig.minBankUpiInr} and ₹${referralConfig.maxBankUpiInr}."))
                }
                if (!DeviceUtils.isValidUpiId(cleanUpi)) {
                    return Result.failure(IllegalArgumentException("Enter a valid UPI ID (e.g., name@okaxis or mobile@ybl)."))
                }
            }
            "bank" -> {
                if (availableUnlockedInr < referralConfig.minBankUpiInr) {
                    return Result.failure(IllegalArgumentException("Bank transfers unlock once your unlocked referral wallet reaches ₹${referralConfig.minBankUpiInr}."))
                }
                if (amountInr < referralConfig.minBankUpiInr || amountInr > referralConfig.maxBankUpiInr) {
                    return Result.failure(IllegalArgumentException("Bank transfers must be between ₹${referralConfig.minBankUpiInr} and ₹${referralConfig.maxBankUpiInr}."))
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
