package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.core.DeviceUtils
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.AdsConfig
import com.example.data.model.AiEngineConfig
import com.example.data.model.AiProviderAdminSecrets
import com.example.data.model.ApiProvidersConfig
import com.example.data.model.CmsConfig
import com.example.data.model.CreditLog
import com.example.data.model.PlansConfig
import com.example.data.model.ProjectBackup
import com.example.data.model.PromoConfig
import com.example.data.model.QueuedPlanEntry
import com.example.data.model.ReferralConfig
import com.example.data.model.StudioControlsConfig
import com.example.data.model.SubscriptionPlanConfig
import com.example.data.model.SupportConfig
import com.example.data.model.UserProfile
import com.example.data.model.defaultAboutUs
import com.example.data.model.defaultAiEngines
import com.example.data.model.defaultContactUs
import com.example.data.model.defaultDisclaimer
import com.example.data.model.defaultFaq
import com.example.data.model.defaultPrivacy
import com.example.data.model.defaultRefundPolicy
import com.example.data.model.defaultSubscriptionPlans
import com.example.data.model.defaultTerms
import com.example.data.model.normalizeAiEngines
import com.example.data.model.normalizeSkripzoBrandText
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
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

class MinesafFirestoreRepository(
    val db: FirebaseFirestore,
    val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        runCatching {
            FirebaseFirestore.getInstance(
                context.applicationContext.getString(R.string.firestore_database_id)
            )
        }.getOrElse {
            FirebaseFirestore.getInstance()
        }
    )

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "sakibreza9873@gmail.com"
        const val SECONDARY_ADMIN_EMAIL = "meetfreeblog@gmail.com"
        const val THIRTY_DAYS_MILLIS = 30L * 24L * 60L * 60L * 1000L
        const val FREE_DAILY_QUOTA = 3L
    }

    internal fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun isBootstrappedAdminSession(): Boolean {
        val user = auth.currentUser ?: return false
        val email = user.email.orEmpty().trim()
        return email.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) ||
            email.equals(SECONDARY_ADMIN_EMAIL, ignoreCase = true)
    }

    suspend fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        if (isBootstrappedAdminSession()) {
            return true
        }
        return try {
            val doc = db.collection("admins").document(user.uid).get().await()
            doc.exists()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    // --- User Profile, Referral Code Auto-Generation & 12:00 AM Reset + Queue Auto-Advance ---
    suspend fun getUserProfileOnce(uid: String): Result<UserProfile?> {
        val path = "users/$uid"
        return try {
            requireUserId()
            val snap = db.collection("users").document(uid).get().await()
            val profile = if (snap.exists()) {
                snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
            Result.success(profile)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun reserveUniqueReferralCode(uid: String, displayName: String, prefix: String = "fsqnov"): String {
        for (attempt in 0 until 8) {
            val candidate = DeviceUtils.generateReferralCode(uid, attempt, prefix)
            val ref = db.collection("referral_codes").document(candidate)
            val existing = runCatching { ref.get().await() }.getOrNull()
            if (existing == null || !existing.exists()) {
                val created = runCatching {
                    ref.set(
                        mapOf(
                            "code" to candidate,
                            "ownerUid" to uid,
                            "ownerDisplayName" to displayName.trim().ifBlank { "Creator" }.take(80),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                if (created.isSuccess) return candidate
            } else if (existing.getString("ownerUid") == uid) {
                return candidate
            }
        }
        return DeviceUtils.generateReferralCode(uid, 99, prefix)
    }

    suspend fun ensureReferralCodeAssigned(profile: UserProfile, prefix: String = "fsqnov"): UserProfile {
        val uid = auth.currentUser?.uid ?: return profile
        if (DeviceUtils.isValidReferralCodeFormat(profile.referralCode)) {
            val cleanCode = DeviceUtils.normalizeReferralCode(profile.referralCode)
            runCatching {
                val ref = db.collection("referral_codes").document(cleanCode)
                val snap = ref.get().await()
                if (!snap.exists()) {
                    ref.set(
                        mapOf(
                            "code" to cleanCode,
                            "ownerUid" to uid,
                            "ownerDisplayName" to profile.fullName.trim().ifBlank { "Creator" }.take(80),
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            return profile
        }
        return try {
            val code = reserveUniqueReferralCode(uid, profile.fullName, prefix)
            db.collection("users").document(uid).update(
                mapOf(
                    "referralCode" to code,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            profile.copy(referralCode = code)
        } catch (_: Exception) {
            profile
        }
    }

    suspend fun createUserProfile(
        firstName: String,
        lastName: String,
        age: Int,
        uniqueUserId: String,
        youtubeHandle: String,
        email: String,
        deviceId: String,
        deviceName: String,
        optionalReferralCode: String = ""
    ): Result<UserProfile> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "users/$uid"
        return try {
            if (age < 16) {
                return Result.failure(IllegalArgumentException("You must be at least 16 years old to create an account."))
            }
            val todayKey = DeviceUtils.formatDateKey()
            val safeFirst = firstName.trim().ifBlank { "Creator" }.take(60)
            val safeLast = lastName.trim().take(60)
            val safeAge = age.coerceIn(16, 120).toLong()
            val safeUniqueId = uniqueUserId.trim().ifBlank {
                email.substringBefore("@").take(24).ifBlank { "creator_${uid.take(6)}" }
            }.take(50)
            val safeYt = youtubeHandle.trim().take(60)
            val safeDeviceId = DeviceUtils.sanitizeId(deviceId)
            val safeDeviceName = deviceName.take(120).ifBlank { "Android Device" }
            val fullName = listOf(safeFirst, safeLast).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "Creator" }

            val referralConfigSnapshot = runCatching {
                db.collection("app_config").document("referral").get().await()
            }.getOrNull()
            val pMap = referralConfigSnapshot?.get("payload") as? Map<*, *>
            val configuredPrefix = (pMap?.get("codePrefix") as? String)?.trim()?.lowercase().orEmpty().ifBlank { "fsqnov" }
            val configuredCommissionPercent = ((pMap?.get("commissionPercent") as? Number)?.toInt() ?: 10).coerceIn(1, 90)
            val configuredRewardInr = ((pMap?.get("firstSubRewardInr") as? Number)?.toInt() ?: 30).coerceIn(1, 5000)

            val ownReferralCode = reserveUniqueReferralCode(uid, fullName, configuredPrefix)

            var claimedCode = ""
            var claimedReferrerUid = ""
            var claimedReferrerName = ""
            val normalizedInputRef = DeviceUtils.normalizeReferralCode(optionalReferralCode)
            if (normalizedInputRef.isNotBlank()) {
                if (!DeviceUtils.isValidReferralCodeFormat(normalizedInputRef)) {
                    return Result.failure(IllegalArgumentException("Referral code must look like fsqnov1234 or msr1234 (or leave it blank)."))
                }
                val lookup = db.collection("referral_codes").document(normalizedInputRef).get().await()
                if (!lookup.exists()) {
                    return Result.failure(IllegalArgumentException("Referral code '$normalizedInputRef' was not found. Check the code or leave it blank."))
                }
                val ownerUid = lookup.getString("ownerUid").orEmpty()
                val ownerName = lookup.getString("ownerDisplayName").orEmpty().ifBlank { "Creator" }
                if (ownerUid.isBlank() || ownerUid == uid) {
                    return Result.failure(IllegalArgumentException("You cannot use your own referral code."))
                }
                // Check reverse / mutual referral: ownerUid cannot have used uid's referral code
                val reverseRewardSnap = runCatching {
                    db.collection("referral_rewards").document("ref_${ownerUid}_by_$uid").get().await()
                }.getOrNull()
                val legacyReverseSnap = runCatching {
                    db.collection("referral_rewards").document("ref_$ownerUid").get().await()
                }.getOrNull()
                val ownerUserSnap = runCatching { db.collection("users").document(ownerUid).get().await() }.getOrNull()
                val ownerReferredByUid = ownerUserSnap?.getString("referredByUid").orEmpty()
                val isReverseReferral = ownerReferredByUid == uid ||
                    reverseRewardSnap?.exists() == true ||
                    (legacyReverseSnap?.exists() == true && legacyReverseSnap.getString("referrerUid") == uid)
                if (isReverseReferral) {
                    return Result.failure(
                        IllegalArgumentException(
                            "Reverse referral is blocked: $ownerName has already used your referral code, so you cannot use theirs."
                        )
                    )
                }
                claimedCode = normalizedInputRef
                claimedReferrerUid = ownerUid
                claimedReferrerName = ownerName
            }

            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "firstName" to safeFirst,
                "lastName" to safeLast,
                "age" to safeAge,
                "uniqueUserId" to safeUniqueId,
                "email" to email.take(120),
                "planId" to "free",
                "planName" to "Free Plan",
                "dailyPlanQuota" to FREE_DAILY_QUOTA,
                "dailyFreeCredits" to FREE_DAILY_QUOTA,
                "paidCredits" to 0L,
                "lastResetDate" to todayKey,
                "queuedPlans" to emptyList<Map<String, Any>>(),
                "lastPaymentId" to "",
                "activeSubscriptionId" to "",
                "totalPaidInr" to 0L,
                "successfulPaymentsCount" to 0L,
                "referralCode" to ownReferralCode,
                "referredByCode" to claimedCode,
                "referredByUid" to claimedReferrerUid,
                "referredByName" to claimedReferrerName,
                "referralBlocked" to false,
                "teamAccessActive" to false,
                "activeDeviceId" to safeDeviceId,
                "boundDeviceName" to safeDeviceName,
                "blocked" to false,
                "syncEnabled" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (safeYt.isNotBlank()) {
                payload["youtubeHandle"] = safeYt
            }

            db.collection("users").document(uid).set(payload).await()

            if (claimedReferrerUid.isNotBlank()) {
                val linkRewardPayload = mapOf(
                    "referrerUid" to claimedReferrerUid,
                    "referrerCode" to claimedCode,
                    "referrerName" to claimedReferrerName,
                    "refereeUid" to uid,
                    "refereeName" to fullName,
                    "planId" to "",
                    "planName" to "Referral Linked • In Progress",
                    "paymentId" to "",
                    "bonusInr" to configuredRewardInr.toLong(),
                    "paidAmountInr" to 0L,
                    "commissionPercent" to configuredCommissionPercent,
                    "status" to "in_progress",
                    "unlocksAtMillis" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                runCatching {
                    db.collection("referral_rewards").document("ref_${uid}_by_$claimedReferrerUid")
                        .set(linkRewardPayload).await()
                }
                runCatching {
                    db.collection("referral_rewards").document("ref_$uid")
                        .set(linkRewardPayload).await()
                }
            }

            logCreditTransaction(
                uid = uid,
                type = "reset",
                delta = 0L,
                title = "Welcome to SKRIPZO Studio",
                modelUsed = "Free Plan"
            )

            val created = getUserProfileOnce(uid).getOrNull()
                ?: UserProfile(
                    id = uid,
                    userId = uid,
                    firstName = safeFirst,
                    lastName = safeLast,
                    age = safeAge,
                    uniqueUserId = safeUniqueId,
                    youtubeHandle = safeYt,
                    email = email,
                    planId = "free",
                    planName = "Free Plan",
                    dailyPlanQuota = FREE_DAILY_QUOTA,
                    dailyFreeCredits = FREE_DAILY_QUOTA,
                    paidCredits = 0L,
                    lastResetDate = todayKey,
                    referralCode = ownReferralCode,
                    referredByCode = claimedCode,
                    referredByUid = claimedReferrerUid,
                    referredByName = claimedReferrerName,
                    activeDeviceId = safeDeviceId,
                    boundDeviceName = safeDeviceName
                )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileDetails(
        firstName: String,
        lastName: String,
        age: Int,
        uniqueUserId: String,
        youtubeHandle: String,
        syncEnabled: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "firstName" to firstName.trim().ifBlank { "Creator" }.take(60),
                    "lastName" to lastName.trim().take(60),
                    "age" to age.coerceIn(13, 120).toLong(),
                    "uniqueUserId" to uniqueUserId.trim().take(50).ifBlank { "creator_${uid.take(6)}" },
                    "youtubeHandle" to youtubeHandle.trim().take(60),
                    "syncEnabled" to syncEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Strict 12:00 AM Midnight Reset + Automatic Queued Plan Activation:
     * - If an active paid plan has expired and `queuedPlans` is non-empty, pops the next queued plan
     *   and activates it automatically for its full duration.
     * - If an active paid plan has expired and no queued plans remain, downgrades cleanly to Free (3/day).
     * - If the calendar day changed, resets `dailyFreeCredits` to the active plan's daily quota (no carryover).
     */
    suspend fun ensureMidnightCreditReset(profile: UserProfile): Result<UserProfile> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "users/$uid"
        return try {
            val nowMillis = System.currentTimeMillis()
            val todayKey = DeviceUtils.formatDateKey(Date(nowMillis))
            val planExpMillis = profile.planExpiresAt?.toDate()?.time
            val isPaidPlan = profile.planId != "free" && profile.planId.isNotBlank()
            val planExpired = isPaidPlan && (planExpMillis == null || planExpMillis <= nowMillis)

            if (planExpired) {
                val nextQueued = profile.queuedPlans.firstOrNull()
                if (nextQueued != null) {
                    val remainingQueue = profile.queuedPlans.drop(1)
                    val newExpiresAt = Timestamp(Date(nowMillis + nextQueued.durationDays.coerceAtLeast(1L) * 86_400_000L))
                    val newQuota = nextQueued.dailyCredits.coerceIn(3L, 500L)
                    val nextSubId = nextQueued.subscriptionId.ifBlank {
                        DeviceUtils.generateSubscriptionId(nowMillis)
                    }
                    db.collection("users").document(uid).update(
                        mapOf(
                            "planId" to nextQueued.planId,
                            "planName" to nextQueued.planName,
                            "dailyPlanQuota" to newQuota,
                            "dailyFreeCredits" to newQuota,
                            "paidCredits" to profile.paidCredits,
                            "lastResetDate" to todayKey,
                            "planExpiresAt" to newExpiresAt,
                            "queuedPlans" to remainingQueue.map { it.toFirestoreMap() },
                            "activeSubscriptionId" to nextSubId,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    logCreditTransaction(
                        uid = uid,
                        type = "plan_upgrade",
                        delta = 0L,
                        title = "Queued Plan Auto-Activated: ${nextQueued.planName} ($nextSubId)",
                        modelUsed = nextQueued.planName,
                        paymentId = nextQueued.paymentId
                    )
                    return Result.success(
                        profile.copy(
                            planId = nextQueued.planId,
                            planName = nextQueued.planName,
                            dailyPlanQuota = newQuota,
                            dailyFreeCredits = newQuota,
                            lastResetDate = todayKey,
                            planExpiresAt = newExpiresAt,
                            queuedPlans = remainingQueue,
                            activeSubscriptionId = nextSubId
                        )
                    )
                } else {
                    db.collection("users").document(uid).update(
                        mapOf(
                            "planId" to "free",
                            "planName" to "Free Plan",
                            "dailyPlanQuota" to FREE_DAILY_QUOTA,
                            "dailyFreeCredits" to FREE_DAILY_QUOTA,
                            "paidCredits" to profile.paidCredits,
                            "lastResetDate" to todayKey,
                            "planExpiresAt" to null,
                            "queuedPlans" to emptyList<Map<String, Any>>(),
                            "activeSubscriptionId" to "",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    logCreditTransaction(
                        uid = uid,
                        type = "reset",
                        delta = 0L,
                        title = "Plan Ended — Switched to Free Plan",
                        modelUsed = "Free Plan"
                    )
                    return Result.success(
                        profile.copy(
                            planId = "free",
                            planName = "Free Plan",
                            dailyPlanQuota = FREE_DAILY_QUOTA,
                            dailyFreeCredits = FREE_DAILY_QUOTA,
                            lastResetDate = todayKey,
                            planExpiresAt = null,
                            queuedPlans = emptyList(),
                            activeSubscriptionId = ""
                        )
                    )
                }
            }

            if (profile.lastResetDate != todayKey) {
                val activeQuota = when (profile.planId) {
                    "free", "" -> FREE_DAILY_QUOTA
                    "plan_15d" -> profile.dailyPlanQuota.coerceIn(3L, 60L)
                    "plan_1m" -> profile.dailyPlanQuota.coerceIn(3L, 100L)
                    "plan_3m" -> profile.dailyPlanQuota.coerceIn(3L, 200L)
                    "plan_1y" -> profile.dailyPlanQuota.coerceIn(3L, 500L)
                    else -> profile.dailyPlanQuota.coerceIn(3L, 500L)
                }
                db.collection("users").document(uid).update(
                    mapOf(
                        "dailyFreeCredits" to activeQuota,
                        "paidCredits" to profile.paidCredits,
                        "lastResetDate" to todayKey,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                logCreditTransaction(
                    uid = uid,
                    type = "reset",
                    delta = 0L,
                    title = "Daily 12:00 AM Sync • ${profile.planName}",
                    modelUsed = "Midnight Scheduler"
                )
                Result.success(profile.copy(dailyFreeCredits = activeQuota, lastResetDate = todayKey))
            } else {
                Result.success(profile)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deductCredits(
        profile: UserProfile,
        cost: Int,
        actionTitle: String,
        engineName: String
    ): Result<UserProfile> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "users/$uid"
        return try {
            val synced = ensureMidnightCreditReset(profile).getOrElse { profile }
            if (synced.blocked) {
                return Result.failure(IllegalStateException("Your account is currently suspended. Contact SKRIPZO Customer Care (support@minesaf.in)."))
            }
            if (synced.totalCredits < cost) {
                return Result.failure(
                    IllegalStateException("Not enough credits ($cost required, ${synced.totalCredits} available). Upgrade your plan or wait for the 12:00 AM reset.")
                )
            }

            var remainingCost = cost.toLong()
            val freeUsed = minOf(synced.dailyFreeCredits, remainingCost)
            remainingCost -= freeUsed
            val paidUsed = minOf(synced.paidCredits, remainingCost)

            val newFree = (synced.dailyFreeCredits - freeUsed).coerceAtLeast(0L)
            val newPaid = (synced.paidCredits - paidUsed).coerceAtLeast(0L)

            db.collection("users").document(uid).update(
                mapOf(
                    "dailyFreeCredits" to newFree,
                    "paidCredits" to newPaid,
                    "lastResetDate" to synced.lastResetDate.ifBlank { DeviceUtils.formatDateKey() },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            logCreditTransaction(
                uid = uid,
                type = "usage",
                delta = -cost.toLong(),
                title = actionTitle.take(150),
                modelUsed = engineName.take(60)
            )
            Result.success(synced.copy(dailyFreeCredits = newFree, paidCredits = newPaid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Records a Studio SEO generation in 30-day Activity History without deducting credits.
     * Also keeps the 12:00 AM midnight schedule & automatic queued plan transition synchronized.
     */
    suspend fun logGenerationActivity(
        profile: UserProfile,
        actionTitle: String,
        engineName: String
    ): Result<UserProfile> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "users/$uid/credit_logs"
        return try {
            val synced = ensureMidnightCreditReset(profile).getOrElse { profile }
            if (synced.blocked) {
                return Result.failure(IllegalStateException("Your account is currently suspended. Contact SKRIPZO Customer Care (support@minesaf.in)."))
            }
            val modeTag = if (synced.hasActivePaidPlan()) "Ad-Free Pro" else "Ad-Supported"
            logCreditTransaction(
                uid = uid,
                type = "usage",
                delta = 0L,
                title = "$actionTitle • $modeTag".take(150),
                modelUsed = engineName.take(60)
            )
            Result.success(synced)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteUserAccount(uid: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            requireUserId()
            db.collection("users").document(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 30-Day Credit Logs ---
    suspend fun logCreditTransaction(
        uid: String,
        type: String,
        delta: Long,
        title: String,
        modelUsed: String = "",
        amountInr: Long = 0L,
        paymentId: String = ""
    ): Result<Unit> {
        val path = "users/$uid/credit_logs"
        return try {
            requireUserId()
            val now = System.currentTimeMillis()
            db.collection("users").document(uid).collection("credit_logs").document().set(
                mapOf(
                    "userId" to uid,
                    "type" to type,
                    "delta" to delta,
                    "title" to title.take(160),
                    "modelUsed" to modelUsed.take(60),
                    "amountInr" to amountInr,
                    "paymentId" to paymentId.take(100),
                    "expiresAtMillis" to (now + THIRTY_DAYS_MILLIS),
                    "createdAt" to FieldValue.serverTimestamp()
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

    fun observeCreditLogs30Days(uid: String): Flow<List<CreditLog>> = flow {
        val path = "users/$uid/credit_logs"
        emitAll(
            db.collection("users").document(uid).collection("credit_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snapshot ->
                    val now = System.currentTimeMillis()
                    snapshot.toObjects(CreditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.expiresAtMillis == 0L || it.expiresAtMillis > now }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun pruneExpiredCreditLogs(uid: String) {
        try {
            requireUserId()
            val now = System.currentTimeMillis()
            val snap = db.collection("users").document(uid).collection("credit_logs").get().await()
            for (doc in snap.documents) {
                val exp = doc.getLong("expiresAtMillis") ?: Long.MAX_VALUE
                if (exp < now) {
                    doc.reference.delete().await()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/credit_logs")
        }
    }

    suspend fun deleteCreditLog(uid: String, logId: String): Result<Unit> {
        val safeId = DeviceUtils.sanitizeId(logId)
        if (safeId.isBlank()) return Result.failure(IllegalArgumentException("Invalid activity log ID"))
        val path = "users/$uid/credit_logs/$safeId"
        return try {
            requireUserId()
            db.collection("users").document(uid).collection("credit_logs").document(safeId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun clearAllCreditLogs(uid: String): Result<Unit> {
        val path = "users/$uid/credit_logs"
        return try {
            requireUserId()
            val snap = db.collection("users").document(uid).collection("credit_logs").get().await()
            snap.documents.chunked(450).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { doc -> batch.delete(doc.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Cloud Project Backups (SEO Metadata Only) ---
    suspend fun uploadProjectBackup(uid: String, backup: ProjectBackup, projectId: String): Result<Unit> {
        val safeId = DeviceUtils.sanitizeId(projectId)
        val path = "users/$uid/project_backups/$safeId"
        return try {
            requireUserId()
            val ref = db.collection("users").document(uid).collection("project_backups").document(safeId)
            val existing = ref.get().await()
            val baseMap = mapOf(
                "userId" to uid,
                "title" to backup.title.take(200),
                "platform" to backup.platform.take(40),
                "inputLanguage" to backup.inputLanguage.take(40),
                "outputLanguage" to backup.outputLanguage.take(40),
                "aiEngine" to backup.aiEngine.take(50),
                "scriptText" to backup.scriptText.take(25000),
                "titles" to backup.titles.take(10),
                "description" to backup.description.take(10000),
                "hashtags" to backup.hashtags.take(40),
                "keywords" to backup.keywords.take(60),
                "qualityNote" to backup.qualityNote.take(1200),
                "aspectRatio" to "SEO",
                "favorite" to backup.favorite,
                "versionNumber" to backup.versionNumber.coerceIn(1L, 1000L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existing.exists()) {
                ref.update(baseMap.filterKeys { it != "userId" }).await()
            } else {
                ref.set(baseMap + ("createdAt" to FieldValue.serverTimestamp())).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun fetchCloudProjectBackups(uid: String): Result<List<ProjectBackup>> {
        val path = "users/$uid/project_backups"
        return try {
            requireUserId()
            val snap = db.collection("users").document(uid).collection("project_backups").get().await()
            val list = snap.toObjects(ProjectBackup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    // --- Real-Time App Config Listeners (Live Sync with Admin Panel) ---
    private fun parseAiEnginesPayload(payload: Map<*, *>?): List<AiEngineConfig> {
        val items = payload?.get("engines") as? List<*> ?: return defaultAiEngines()
        val parsed = items.mapNotNull { entry ->
            val map = entry as? Map<*, *> ?: return@mapNotNull null
            val id = map["id"] as? String ?: return@mapNotNull null
            val defaultRequiresSub = id.equals("msr_seo", ignoreCase = true) ||
                id.equals("msr_verify", ignoreCase = true) ||
                id.equals("msr_flash", ignoreCase = true) ||
                id.equals("msr_vip", ignoreCase = true)
            val requiresSub = (map["requiresSubscription"] as? Boolean)
                ?: (map["isPaid"] as? Boolean)
                ?: defaultRequiresSub
            AiEngineConfig(
                id = id,
                displayName = map["displayName"] as? String ?: "HookIQ",
                badge = map["badge"] as? String ?: "SEO",
                description = map["description"] as? String ?: "",
                textModelId = map["textModelId"] as? String ?: "local-msr-seo",
                creditCost = (map["creditCost"] as? Number)?.toInt() ?: 1,
                enabled = map["enabled"] as? Boolean ?: true,
                requiresSubscription = requiresSub,
                disabledReason = (map["disabledReason"] as? String).orEmpty()
            )
        }
        return normalizeAiEngines(parsed)
    }

    fun observeAiEngines(): Flow<List<AiEngineConfig>> = flow {
        emitAll(
            db.collection("app_config").document("models")
                .snapshots()
                .map { snapshot -> parseAiEnginesPayload(snapshot.get("payload") as? Map<*, *>) }
                .catch { emit(defaultAiEngines()) }
        )
    }

    private fun parseSinglePlanMap(
        id: String,
        m: Map<*, *>,
        defaultsById: Map<String, SubscriptionPlanConfig>,
        effectiveGst: Int
    ): SubscriptionPlanConfig {
        val def = defaultsById[id]
        val parsedName = (m["name"] as? String)?.trim().orEmpty().ifBlank { def?.name ?: id }
        val rawDays = (m["durationDays"] as? Number)?.toInt()
            ?: (m["durationDays"] as? String)?.trim()?.toIntOrNull()
            ?: (m["days"] as? Number)?.toInt()
        val resolvedDays = when {
            rawDays != null && rawDays > 0 -> when {
                (id == "plan_15d" || parsedName.contains("15", ignoreCase = true)) && rawDays == 30 -> 15
                (id == "plan_3m" || parsedName.contains("3-Month", ignoreCase = true) || parsedName.contains("3 Month", ignoreCase = true)) && rawDays == 30 -> 90
                (id == "plan_1y" || parsedName.contains("1-Year", ignoreCase = true) || parsedName.contains("Year", ignoreCase = true) || parsedName.contains("Annual", ignoreCase = true)) && rawDays == 30 -> 365
                else -> rawDays
            }
            else -> def?.durationDays ?: when {
                id.contains("15") || parsedName.contains("15") -> 15
                id.contains("3m") || parsedName.contains("3") -> 90
                id.contains("1y") || parsedName.contains("Year", ignoreCase = true) -> 365
                else -> 30
            }
        }.coerceIn(1, 730)
        val rawPrice = (m["priceInr"] as? Number)?.toInt()
            ?: (m["basePrice"] as? Number)?.toInt()
            ?: (m["priceInr"] as? String)?.trim()?.toIntOrNull()
        val sanitizedPrice = when {
            (id == "plan_1m" || parsedName.contains("1-Month", ignoreCase = true) || parsedName.contains("1 Month", ignoreCase = true)) && (rawPrice == null || rawPrice >= 10000) -> 149
            (id == "plan_15d" || parsedName.contains("15-Day", ignoreCase = true) || parsedName.contains("15 Day", ignoreCase = true)) && (rawPrice == null || rawPrice >= 10000) -> 49
            (id == "plan_3m" || parsedName.contains("3-Month", ignoreCase = true) || parsedName.contains("3 Month", ignoreCase = true)) && (rawPrice == null || rawPrice >= 20000) -> 299
            (id == "plan_1y" || parsedName.contains("1-Year", ignoreCase = true) || parsedName.contains("Year", ignoreCase = true)) && (rawPrice == null || rawPrice >= 50000) -> 899
            else -> rawPrice ?: def?.priceInr ?: 149
        }.coerceIn(1, 50000)
        val rawDailyCredits = ((m["dailyCredits"] as? Number)?.toInt() ?: def?.dailyCredits ?: 40).coerceIn(3, 500)
        val rawAiCredits = ((m["aiCredits"] as? Number)?.toInt()
            ?: (m["aiCredits"] as? String)?.trim()?.toIntOrNull()
            ?: def?.aiCredits
            ?: (rawDailyCredits * resolvedDays)).coerceIn(0, 500000)
        val rawDailyToolLimit = ((m["dailyToolLimit"] as? Number)?.toInt()
            ?: (m["dailyToolLimit"] as? String)?.trim()?.toIntOrNull()
            ?: def?.dailyToolLimit
            ?: 0).coerceIn(0, 10000)
        val rawTier = (m["processingTier"] as? String)?.trim().orEmpty()
            .ifBlank { def?.processingTier ?: "Standard" }
        val rawFeatures = (m["features"] as? List<*>)
            ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotBlank() } }
            ?.takeIf { it.isNotEmpty() }
            ?: def?.features.orEmpty()
        return SubscriptionPlanConfig(
            id = id,
            name = parsedName,
            durationDays = resolvedDays,
            priceInr = sanitizedPrice,
            gstPercent = effectiveGst,
            dailyCredits = rawDailyCredits,
            aiCredits = rawAiCredits,
            dailyToolLimit = rawDailyToolLimit,
            processingTier = rawTier,
            features = rawFeatures,
            tagline = normalizeSkripzoBrandText((m["tagline"] as? String)?.trim().orEmpty()).ifBlank { def?.tagline.orEmpty() },
            badge = (m["badge"] as? String)?.trim().orEmpty().ifBlank { def?.badge.orEmpty() },
            enabled = m["enabled"] as? Boolean ?: (m["active"] as? Boolean ?: true)
        )
    }

    private fun parsePlansPayload(payload: Map<*, *>?): PlansConfig {
        if (payload == null) return PlansConfig()
        val razorpayEnabled = payload["razorpayEnabled"] as? Boolean ?: true
        val gstEnabled = payload["gstEnabled"] as? Boolean ?: false
        val gst = ((payload["gstPercent"] as? Number)?.toInt() ?: if (gstEnabled) 18 else 0).coerceIn(0, 30)
        val gstOffLabel = (payload["gstOffLabel"] as? String)?.trim().orEmpty()
            .ifBlank { "GST FREE — Special Gift From SKRIPZO!" }
        val keyId = (payload["razorpayKeyId"] as? String).orEmpty()
            .replace(Regex("\\s+"), "")
            .trim()
            .let { if (it == "rzp_test_MinesafAI123456") "" else it }
        val mode = when {
            keyId.startsWith("rzp_live_") -> "live"
            keyId.startsWith("rzp_test_") -> "test"
            else -> (payload["razorpayMode"] as? String).orEmpty().trim().lowercase()
                .takeIf { it == "live" || it == "test" } ?: "test"
        }
        val effectiveGst = if (gstEnabled) gst else 0
        val rawPlans = payload["plans"] as? List<*>
        val defaultsById = defaultSubscriptionPlans(effectiveGst).associateBy { it.id }
        val parsedPlans = rawPlans?.mapNotNull { entry ->
            val m = entry as? Map<*, *> ?: return@mapNotNull null
            val id = (m["id"] as? String)?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            parseSinglePlanMap(id, m, defaultsById, effectiveGst)
        }?.takeIf { it.isNotEmpty() } ?: defaultSubscriptionPlans(effectiveGst)
        return PlansConfig(
            razorpayEnabled = razorpayEnabled,
            razorpayKeyId = keyId,
            razorpayMode = mode,
            razorpayCheckoutMode = "sdk",
            razorpayCheckoutUrl = "",
            gstEnabled = gstEnabled,
            gstPercent = gst,
            gstOffLabel = gstOffLabel,
            plans = parsedPlans
        )
    }

    fun observePlansConfig(): Flow<PlansConfig> = flow {
        val basePlansFlow = db.collection("app_config").document("plans")
            .snapshots()
            .map { snap -> parsePlansPayload(snap.get("payload") as? Map<*, *>) }
            .catch { emit(PlansConfig()) }

        val taxSettingsFlow = db.collection("subscription_config").document("tax_settings")
            .snapshots()
            .map { snap -> if (snap.exists()) snap.data else null }
            .catch { emit(null) }

        val dedicatedPlansFlow = db.collection("subscription_plans")
            .snapshots()
            .map { snap ->
                if (snap.isEmpty) emptyList()
                else snap.documents.mapNotNull { doc ->
                    val data = doc.data ?: return@mapNotNull null
                    val sortOrder = (data["sortOrder"] as? Number)?.toInt() ?: 99
                    sortOrder to (doc.id to data)
                }.sortedBy { it.first }.map { it.second }
            }
            .catch { emit(emptyList()) }

        emitAll(
            combine(basePlansFlow, taxSettingsFlow, dedicatedPlansFlow) { base, taxOverride, subPlans ->
                val gstEnabled = (taxOverride?.get("gstEnabled") as? Boolean) ?: base.gstEnabled
                val gstPercent = ((taxOverride?.get("gstPercent") as? Number)?.toInt() ?: base.gstPercent).coerceIn(0, 30)
                val gstOffLabel = (taxOverride?.get("gstOffLabel") as? String)?.trim().orEmpty()
                    .ifBlank { base.effectiveGstOffLabel }
                val effectiveGst = if (gstEnabled) gstPercent else 0
                val defaultsById = defaultSubscriptionPlans(effectiveGst).associateBy { it.id }
                val mergedPlans = if (subPlans.isNotEmpty()) {
                    subPlans.map { (id, data) -> parseSinglePlanMap(id, data, defaultsById, effectiveGst) }
                } else {
                    base.plans.map { it.copy(gstPercent = effectiveGst) }
                }
                base.copy(
                    gstEnabled = gstEnabled,
                    gstPercent = gstPercent,
                    gstOffLabel = gstOffLabel,
                    plans = mergedPlans
                )
            }
        )
    }

    private fun parseAdsPayload(payload: Map<*, *>?): AdsConfig {
        if (payload == null) return AdsConfig()
        return AdsConfig(
            adsEnabled = payload["adsEnabled"] as? Boolean ?: true,
            appOpenEnabled = payload["appOpenEnabled"] as? Boolean ?: true,
            rewardedEnabled = payload["rewardedEnabled"] as? Boolean ?: true,
            bannerEnabled = payload["bannerEnabled"] as? Boolean ?: true,
            nativeEnabled = payload["nativeEnabled"] as? Boolean ?: true,
            interstitialEnabled = payload["interstitialEnabled"] as? Boolean ?: true,
            appOpenAdUnitId = (payload["appOpenAdUnitId"] as? String).orEmpty().trim()
                .ifBlank { AdsConfig.TEST_APP_OPEN_AD_UNIT_ID },
            rewardedAdUnitId = (payload["rewardedAdUnitId"] as? String).orEmpty().trim()
                .ifBlank { AdsConfig.TEST_REWARDED_AD_UNIT_ID },
            bannerAdUnitId = (payload["bannerAdUnitId"] as? String).orEmpty().trim()
                .ifBlank { AdsConfig.TEST_BANNER_AD_UNIT_ID },
            nativeAdUnitId = (payload["nativeAdUnitId"] as? String).orEmpty().trim()
                .ifBlank { AdsConfig.TEST_NATIVE_AD_UNIT_ID },
            interstitialAdUnitId = (payload["interstitialAdUnitId"] as? String).orEmpty().trim()
                .ifBlank { AdsConfig.TEST_INTERSTITIAL_AD_UNIT_ID },
            nativeInterval = ((payload["nativeInterval"] as? Number)?.toInt() ?: 4).coerceIn(2, 20),
            interstitialCooldownSec = ((payload["interstitialCooldownSec"] as? Number)?.toInt() ?: 90).coerceIn(15, 1800),
            appOpenCooldownSec = ((payload["appOpenCooldownSec"] as? Number)?.toInt() ?: 120).coerceIn(15, 3600)
        )
    }

    fun observeAdsConfig(): Flow<AdsConfig> = flow {
        emitAll(
            db.collection("app_config").document("ads")
                .snapshots()
                .map { snap -> parseAdsPayload(snap.get("payload") as? Map<*, *>) }
                .catch { emit(AdsConfig()) }
        )
    }

    private fun parseReferralPayload(payload: Map<*, *>?): ReferralConfig {
        if (payload == null) return ReferralConfig()
        val prefix = (payload["codePrefix"] as? String).orEmpty().trim().lowercase()
            .takeIf { it == "msr" || it == "fsqnov" } ?: "fsqnov"
        return ReferralConfig(
            globalEnabled = payload["globalEnabled"] as? Boolean ?: true,
            codePrefix = prefix,
            downloadPageUrl = (payload["downloadPageUrl"] as? String).orEmpty().trim().ifBlank { "https://minesaf.in/download" },
            commissionPercent = ((payload["commissionPercent"] as? Number)?.toInt() ?: 10).coerceIn(1, 90),
            firstSubRewardInr = ((payload["firstSubRewardInr"] as? Number)?.toInt() ?: 30).coerceIn(1, 5000),
            bonus15DayInr = ((payload["bonus15DayInr"] as? Number)?.toInt() ?: 0).coerceIn(0, 5000),
            bonus1MonthInr = ((payload["bonus1MonthInr"] as? Number)?.toInt() ?: 29).coerceIn(0, 5000),
            bonus3MonthInr = ((payload["bonus3MonthInr"] as? Number)?.toInt() ?: 99).coerceIn(0, 5000),
            bonus1YearInr = ((payload["bonus1YearInr"] as? Number)?.toInt() ?: 189).coerceIn(0, 5000),
            holdDays = ((payload["holdDays"] as? Number)?.toInt() ?: 0).coerceIn(0, 90),
            minVoucherInr = ((payload["minVoucherInr"] as? Number)?.toInt() ?: 51).coerceIn(1, 5000),
            minBankUpiInr = ((payload["minBankUpiInr"] as? Number)?.toInt() ?: 100).coerceIn(1, 10000),
            maxBankUpiInr = ((payload["maxBankUpiInr"] as? Number)?.toInt() ?: 50000).coerceIn(1000, 100000),
            withdrawWindowEnabled = payload["withdrawWindowEnabled"] as? Boolean ?: true,
            withdrawStartDay = ((payload["withdrawStartDay"] as? Number)?.toInt() ?: 25).coerceIn(1, 31),
            withdrawEndDay = ((payload["withdrawEndDay"] as? Number)?.toInt() ?: 29).coerceIn(1, 31),
            withdrawAllowedDaysCsv = (payload["withdrawAllowedDaysCsv"] as? String).orEmpty().trim()
        )
    }

    fun observeReferralConfig(): Flow<ReferralConfig> = flow {
        emitAll(
            db.collection("app_config").document("referral")
                .snapshots()
                .map { snap -> parseReferralPayload(snap.get("payload") as? Map<*, *>) }
                .catch { emit(ReferralConfig()) }
        )
    }

    private fun parseSupportPayload(payload: Map<*, *>?): SupportConfig {
        if (payload == null) return SupportConfig()
        val supportUrl = (payload["supportUrl"] as? String).orEmpty().trim().ifBlank { "https://minesaf.in/support" }
        val helpUrl = (payload["helpUrl"] as? String).orEmpty().trim().ifBlank { supportUrl }
        return SupportConfig(
            helpUrl = helpUrl,
            helpLabel = (payload["helpLabel"] as? String).orEmpty().trim().ifBlank { "Open Help Center" },
            supportUrl = supportUrl,
            supportEmail = (payload["supportEmail"] as? String).orEmpty().trim().ifBlank { "support@minesaf.in" },
            supportLabel = (payload["supportLabel"] as? String).orEmpty().trim().ifBlank { "Visit Support Center" }
        )
    }

    fun observeSupportConfig(): Flow<SupportConfig> = flow {
        emitAll(
            db.collection("app_config").document("support")
                .snapshots()
                .map { snap -> parseSupportPayload(snap.get("payload") as? Map<*, *>) }
                .catch { emit(SupportConfig()) }
        )
    }

    fun observePromoConfig(): Flow<PromoConfig> = flow {
        emitAll(
            db.collection("app_config").document("promo")
                .snapshots()
                .map { snap ->
                    val payload = snap.get("payload") as? Map<*, *> ?: return@map PromoConfig()
                    PromoConfig(
                        enabled = payload["enabled"] as? Boolean ?: false,
                        title = normalizeSkripzoBrandText(payload["title"] as? String ?: "SKRIPZO Studio"),
                        subtitle = normalizeSkripzoBrandText(payload["subtitle"] as? String ?: ""),
                        imageUrl = payload["imageUrl"] as? String ?: "",
                        actionLabel = payload["actionLabel"] as? String ?: "Explore Now",
                        redirectUrl = payload["redirectUrl"] as? String ?: "https://minesaf.in",
                        audience = payload["audience"] as? String ?: "all"
                    )
                }
                .catch { emit(PromoConfig()) }
        )
    }

    fun observeCmsConfig(): Flow<CmsConfig> = flow {
        emitAll(
            db.collection("app_config").document("cms")
                .snapshots()
                .map { snap ->
                    val payload = snap.get("payload") as? Map<*, *> ?: return@map CmsConfig()
                    CmsConfig(
                        aboutUs = normalizeSkripzoBrandText(payload["aboutUs"] as? String ?: defaultAboutUs()),
                        terms = normalizeSkripzoBrandText(payload["terms"] as? String ?: defaultTerms()),
                        privacy = normalizeSkripzoBrandText(payload["privacy"] as? String ?: defaultPrivacy()),
                        refundPolicy = normalizeSkripzoBrandText(payload["refundPolicy"] as? String ?: defaultRefundPolicy()),
                        disclaimer = normalizeSkripzoBrandText(payload["disclaimer"] as? String ?: defaultDisclaimer()),
                        contactUs = normalizeSkripzoBrandText(payload["contactUs"] as? String ?: defaultContactUs()),
                        faq = normalizeSkripzoBrandText(payload["faq"] as? String ?: defaultFaq())
                    )
                }
                .catch { emit(CmsConfig()) }
        )
    }

    private fun parseStudioControlsPayload(payload: Map<*, *>?): StudioControlsConfig {
        if (payload == null) return StudioControlsConfig()
        val minTag = ((payload["minHashtags"] as? Number)?.toInt() ?: 1).coerceIn(1, 50)
        val maxTag = ((payload["maxHashtags"] as? Number)?.toInt() ?: 50).coerceIn(minTag, 50)
        val defTag = ((payload["defaultHashtags"] as? Number)?.toInt() ?: 15).coerceIn(minTag, maxTag)
        return StudioControlsConfig(
            dailyLimitEnabled = payload["dailyLimitEnabled"] as? Boolean ?: false,
            dailyFreeLimit = ((payload["dailyFreeLimit"] as? Number)?.toInt() ?: 10).coerceIn(1, 500),
            dailyPaidLimit = ((payload["dailyPaidLimit"] as? Number)?.toInt() ?: 100).coerceIn(1, 2000),
            aiRequestsPerMinute = ((payload["aiRequestsPerMinute"] as? Number)?.toInt() ?: 5).coerceIn(1, 60),
            midnightResetEnabled = payload["midnightResetEnabled"] as? Boolean ?: true,
            minHashtags = minTag,
            maxHashtags = maxTag,
            defaultHashtags = defTag,
            allowTitleOutput = payload["allowTitleOutput"] as? Boolean ?: true,
            allowDescriptionOutput = payload["allowDescriptionOutput"] as? Boolean ?: true,
            allowKeywordsOutput = payload["allowKeywordsOutput"] as? Boolean ?: true,
            allowHashtagsOutput = payload["allowHashtagsOutput"] as? Boolean ?: true,
            allowPollOutput = payload["allowPollOutput"] as? Boolean ?: true,
            pasteLinkEnabled = payload["pasteLinkEnabled"] as? Boolean ?: true,
            uploadVideoEnabled = payload["uploadVideoEnabled"] as? Boolean ?: true,
            plansSectionEnabled = payload["plansSectionEnabled"] as? Boolean ?: true,
            referralSectionEnabled = payload["referralSectionEnabled"] as? Boolean ?: true,
            toolsSectionEnabled = payload["toolsSectionEnabled"] as? Boolean ?: true,
            maintenanceMode = (payload["maintenanceMode"] as? Boolean == true) &&
                (payload["maintenanceConfirmedLive"] as? Boolean == true),
            maintenanceMessage = normalizeSkripzoBrandText((payload["maintenanceMessage"] as? String).orEmpty().trim())
                .ifBlank { "SKRIPZO Studio is undergoing quick maintenance. We will be right back shortly." },
            announcementBanner = normalizeSkripzoBrandText((payload["announcementBanner"] as? String).orEmpty().trim()).take(240),
            announcementUrl = (payload["announcementUrl"] as? String).orEmpty().trim().take(300)
        )
    }

    fun observeStudioControlsConfig(): Flow<StudioControlsConfig> = flow {
        emitAll(
            db.collection("app_config").document("studio_controls")
                .snapshots()
                .map { snap -> parseStudioControlsPayload(snap.get("payload") as? Map<*, *>) }
                .catch { emit(StudioControlsConfig()) }
        )
    }

    private fun parseApiProvidersPayload(payload: Map<*, *>?): ApiProvidersConfig {
        if (payload == null) return ApiProvidersConfig()
        return ApiProvidersConfig(
            backendBaseUrl = (payload["backendBaseUrl"] as? String).orEmpty().trim().trimEnd('/'),
            useServerTextApi = payload["useServerTextApi"] as? Boolean ?: false,
            textProvider = (payload["textProvider"] as? String).orEmpty().ifBlank { "gemini" },
            textModel = (payload["textModel"] as? String).orEmpty().ifBlank { "gemini-2.5-flash" },
            useServerExtractionApi = payload["useServerExtractionApi"] as? Boolean ?: false,
            extractionProvider = (payload["extractionProvider"] as? String).orEmpty().ifBlank { "gemini" },
            extractionEndpoint = (payload["extractionEndpoint"] as? String).orEmpty().trim(),
            pasteLinkEnabled = payload["pasteLinkEnabled"] as? Boolean ?: true,
            pasteLinkLockMessage = (payload["pasteLinkLockMessage"] as? String).orEmpty().trim().take(240)
        )
    }

    fun observeApiProvidersConfig(): Flow<ApiProvidersConfig> = flow {
        emitAll(
            db.collection("app_config").document("api_providers")
                .snapshots()
                .map { snap -> parseApiProvidersPayload(snap.get("payload") as? Map<*, *>) }
                .catch { emit(ApiProvidersConfig()) }
        )
    }

    // --- Admin Panel Operations ---
    suspend fun adminLoadAiProviderSecrets(): Result<AiProviderAdminSecrets> {
        val path = "admin_secrets/ai_providers"
        return try {
            requireUserId()
            val snap = db.collection("admin_secrets").document("ai_providers").get().await()
            val secrets = if (snap.exists()) {
                snap.toObject(AiProviderAdminSecrets::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: AiProviderAdminSecrets()
            } else {
                AiProviderAdminSecrets()
            }
            Result.success(secrets)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun adminSaveApiProvidersAndAudit(
        publicConfig: ApiProvidersConfig,
        textApiKey: String,
        extractionApiKey: String
    ): Result<Unit> {
        val path = "admin_secrets/ai_providers"
        return try {
            val uid = requireUserId()
            val adminEmail = auth.currentUser?.email.orEmpty().ifBlank { "admin@minesaf.in" }.take(120)
            val cleanBackend = publicConfig.backendBaseUrl.trim().trimEnd('/').take(240)
            val cleanExtractEndpoint = publicConfig.extractionEndpoint.trim().take(240)
            val cleanLockMsg = publicConfig.pasteLinkLockMessage.trim().take(240)
            val cleanTextKey = textApiKey.trim().take(240)
            val cleanExtractKey = extractionApiKey.trim().take(240)

            adminSaveAppConfig(
                "api_providers",
                mapOf(
                    "backendBaseUrl" to cleanBackend,
                    "useServerTextApi" to publicConfig.useServerTextApi,
                    "textProvider" to publicConfig.textProvider.trim().ifBlank { "gemini" }.take(40),
                    "textModel" to publicConfig.textModel.trim().ifBlank { "gemini-2.5-flash" }.take(80),
                    "useServerExtractionApi" to publicConfig.useServerExtractionApi,
                    "extractionProvider" to publicConfig.extractionProvider.trim().ifBlank { "gemini" }.take(40),
                    "extractionEndpoint" to cleanExtractEndpoint,
                    "pasteLinkEnabled" to publicConfig.pasteLinkEnabled,
                    "pasteLinkLockMessage" to cleanLockMsg
                )
            ).getOrThrow()

            val secretRef = db.collection("admin_secrets").document("ai_providers")
            val existingSecret = secretRef.get().await()
            val secretData = mapOf(
                "textApiKey" to cleanTextKey,
                "textProvider" to publicConfig.textProvider.trim().ifBlank { "gemini" }.take(40),
                "thumbnailApiKey" to "",
                "thumbnailProvider" to "",
                "extractionApiKey" to cleanExtractKey,
                "extractionProvider" to publicConfig.extractionProvider.trim().ifBlank { "gemini" }.take(40),
                "extractionEndpoint" to cleanExtractEndpoint,
                "updatedBy" to adminEmail,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingSecret.exists()) {
                secretRef.update(secretData).await()
            } else {
                secretRef.set(secretData + ("secretType" to "ai_providers")).await()
            }

            db.collection("admin_audit_logs").document().set(
                mapOf(
                    "action" to "UPDATE_API_PROVIDERS",
                    "adminUid" to uid,
                    "adminEmail" to adminEmail,
                    "mode" to "n/a",
                    "keyIdMasked" to "api_providers",
                    "hasKeySecret" to cleanTextKey.isNotBlank(),
                    "hasWebhookSecret" to cleanExtractKey.isNotBlank(),
                    "summary" to "Updated server API & link-extraction routing (PasteLink=${if (publicConfig.pasteLinkEnabled) "on" else "locked"})",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminFetchAllUsers(): Result<List<UserProfile>> {
        return try {
            requireUserId()
            val snap = db.collection("users").get().await()
            val list = snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users")
            Result.failure(e)
        }
    }

    suspend fun adminFetchUserCreditLogs(targetUid: String): Result<List<CreditLog>> {
        val path = "users/$targetUid/credit_logs"
        return try {
            requireUserId()
            val now = System.currentTimeMillis()
            val snap = db.collection("users").document(targetUid).collection("credit_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .get()
                .await()
            val list = snap.toObjects(CreditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { it.expiresAtMillis == 0L || it.expiresAtMillis > now }
            Result.success(list)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            Result.failure(e)
        }
    }

    suspend fun adminSetUserBlocked(targetUid: String, blocked: Boolean): Result<Unit> {
        val path = "users/$targetUid"
        return try {
            requireUserId()
            db.collection("users").document(targetUid).update(
                mapOf("blocked" to blocked, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSetUserReferralBlocked(targetUid: String, blocked: Boolean): Result<Unit> {
        val path = "users/$targetUid"
        return try {
            requireUserId()
            db.collection("users").document(targetUid).update(
                mapOf("referralBlocked" to blocked, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteUser(user: UserProfile): Result<Unit> {
        val path = "users/${user.userId}"
        return try {
            requireUserId()
            db.collection("users").document(user.userId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSaveAppConfig(configId: String, payload: Map<String, Any>): Result<Unit> {
        val path = "app_config/$configId"
        return try {
            requireUserId()
            val ref = db.collection("app_config").document(configId)
            val existing = ref.get().await()
            if (existing.exists()) {
                ref.update(
                    mapOf(
                        "payload" to payload,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "configType" to configId,
                        "payload" to payload,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    data class DailyUsageTrendPoint(
        val dateKey: String,
        val shortLabel: String,
        val creditsConsumed: Long,
        val creditsGranted: Long,
        val usageEvents: Int
    )

    data class AdminDatabaseSnapshotResult(
        val totalUsers: Int,
        val activeUsers: Int,
        val blockedUsers: Int,
        val totalUsageEvents: Int,
        val totalCreditsConsumed: Long,
        val totalCreditsGranted: Long,
        val totalCloudProjectBackups: Int,
        val dailyTrend30d: List<DailyUsageTrendPoint>,
        val usageByModel: Map<String, Int>,
        val snapshotJson: String
    )

    suspend fun adminBuildDatabaseSnapshot(databaseId: String): Result<AdminDatabaseSnapshotResult> {
        return try {
            requireUserId()
            val now = System.currentTimeMillis()
            val usersSnap = db.collection("users").get().await()
            val users = usersSnap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val configsSnap = db.collection("app_config").get().await()

            var totalUsageEvents = 0
            var totalCreditsConsumed = 0L
            var totalCreditsGranted = 0L
            var totalCloudBackups = 0
            val usageByModel = mutableMapOf<String, Int>()

            val dateKeyFmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            val shortLabelFmt = java.text.SimpleDateFormat("MMM d", java.util.Locale.US)
            val cal = java.util.Calendar.getInstance().apply {
                timeInMillis = now
                set(java.util.Calendar.HOUR_OF_DAY, 0)
                set(java.util.Calendar.MINUTE, 0)
                set(java.util.Calendar.SECOND, 0)
                set(java.util.Calendar.MILLISECOND, 0)
            }
            data class MutableDailyBucket(
                val dateKey: String,
                val shortLabel: String,
                var creditsConsumed: Long = 0L,
                var creditsGranted: Long = 0L,
                var usageEvents: Int = 0
            )
            val orderedBuckets = ArrayList<MutableDailyBucket>(30)
            val bucketMap = LinkedHashMap<String, MutableDailyBucket>(30)
            for (daysAgo in 29 downTo 0) {
                val dayCal = (cal.clone() as java.util.Calendar).apply { add(java.util.Calendar.DAY_OF_YEAR, -daysAgo) }
                val dt = dayCal.time
                val key = dateKeyFmt.format(dt)
                val bucket = MutableDailyBucket(key, shortLabelFmt.format(dt))
                orderedBuckets.add(bucket)
                bucketMap[key] = bucket
            }

            val usersJsonArray = org.json.JSONArray()
            for (user in users) {
                val uid = user.userId.ifBlank { user.id }
                val userLogs = runCatching {
                    db.collection("users").document(uid).collection("credit_logs")
                        .orderBy("createdAt", Query.Direction.DESCENDING)
                        .limit(200)
                        .get()
                        .await()
                        .toObjects(CreditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.expiresAtMillis == 0L || it.expiresAtMillis > now }
                }.getOrDefault(emptyList())

                val backupsCount = runCatching {
                    db.collection("users").document(uid).collection("project_backups").get().await().size()
                }.getOrDefault(0)
                totalCloudBackups += backupsCount

                for (log in userLogs) {
                    totalUsageEvents++
                    if (log.modelUsed.isNotBlank()) {
                        usageByModel[log.modelUsed] = (usageByModel[log.modelUsed] ?: 0) + 1
                    }
                    if (log.delta < 0L) totalCreditsConsumed += -log.delta else totalCreditsGranted += log.delta
                    val logMillis = log.createdAt?.toDate()?.time ?: now
                    bucketMap[dateKeyFmt.format(Date(logMillis))]?.let { b ->
                        b.usageEvents += 1
                        if (log.delta < 0L) b.creditsConsumed += -log.delta else b.creditsGranted += log.delta
                    }
                }

                usersJsonArray.put(org.json.JSONObject().apply {
                    put("userId", uid)
                    put("fullName", user.fullName)
                    put("email", user.email)
                    put("planId", user.planId)
                    put("planName", user.planName)
                    put("referralCode", user.referralCode)
                    put("queuedPlansCount", user.queuedPlans.size)
                    put("blocked", user.blocked)
                    put("referralBlocked", user.referralBlocked)
                })
            }

            val configsObj = org.json.JSONObject()
            for (doc in configsSnap.documents) {
                (doc.get("payload") as? Map<*, *>)?.let { configsObj.put(doc.id, org.json.JSONObject(it)) }
            }

            val dailyTrendPoints = orderedBuckets.map {
                DailyUsageTrendPoint(it.dateKey, it.shortLabel, it.creditsConsumed, it.creditsGranted, it.usageEvents)
            }
            val root = org.json.JSONObject().apply {
                put("snapshotVersion", "2.1")
                put("appName", "SKRIPZO")
                put("packageName", "com.minesaf.in")
                put("databaseId", databaseId)
                put("users", usersJsonArray)
                put("appConfig", configsObj)
            }

            val blockedUsers = users.count { it.blocked }
            Result.success(
                AdminDatabaseSnapshotResult(
                    totalUsers = users.size,
                    activeUsers = users.size - blockedUsers,
                    blockedUsers = blockedUsers,
                    totalUsageEvents = totalUsageEvents,
                    totalCreditsConsumed = totalCreditsConsumed,
                    totalCreditsGranted = totalCreditsGranted,
                    totalCloudProjectBackups = totalCloudBackups,
                    dailyTrend30d = dailyTrendPoints,
                    usageByModel = usageByModel.toMap(),
                    snapshotJson = root.toString(2)
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "database_snapshot")
            Result.failure(e)
        }
    }

    suspend fun adminSendBroadcast(
        title: String,
        message: String,
        targetPlan: String = "all",
        category: String = "general",
        actionUrl: String = ""
    ): Result<Unit> {
        return try {
            val user = auth.currentUser
            val payload = mapOf(
                "title" to title.trim(),
                "message" to message.trim(),
                "targetPlan" to targetPlan.trim().lowercase(),
                "category" to category.trim(),
                "actionUrl" to actionUrl.trim(),
                "sentBy" to (user?.email ?: "admin"),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("broadcast_notifications").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun submitHelpSupportTicket(
        email: String,
        mobileNumber: String,
        problem: String,
        deviceId: String,
        deviceName: String
    ): Result<String> {
        val path = "help_support_tickets"
        return try {
            val cleanEmail = email.trim().lowercase().take(120)
            val cleanMobile = mobileNumber.filter { it.isDigit() }.take(10)
            val cleanProblem = problem.trim().take(1000)
            if (cleanEmail.length < 5 || !cleanEmail.contains("@")) {
                return Result.failure(IllegalArgumentException("Please enter a valid email address."))
            }
            if (cleanMobile.length != 10) {
                return Result.failure(IllegalArgumentException("Please enter a valid 10-digit mobile number."))
            }
            if (cleanProblem.length < 5) {
                return Result.failure(IllegalArgumentException("Please describe your problem (at least 5 characters)."))
            }
            val safeDeviceId = DeviceUtils.sanitizeId(deviceId).take(128).ifBlank { "unknown_device" }
            val safeDeviceName = deviceName.trim().take(120).ifBlank { "Android Device" }
            val docRef = db.collection(path).document()
            val payload = mapOf(
                "email" to cleanEmail,
                "mobileNumber" to cleanMobile,
                "problem" to cleanProblem,
                "status" to "Open",
                "userId" to auth.currentUser?.uid.orEmpty().take(128),
                "deviceId" to safeDeviceId,
                "deviceName" to safeDeviceName,
                "source" to "login_screen",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}

fun QueuedPlanEntry.toFirestoreMap(): Map<String, Any> = mapOf(
    "planId" to planId,
    "planName" to planName,
    "durationDays" to durationDays,
    "dailyCredits" to dailyCredits,
    "paymentId" to paymentId,
    "subscriptionId" to subscriptionId,
    "amountInr" to amountInr,
    "queuedAtMillis" to queuedAtMillis
)
