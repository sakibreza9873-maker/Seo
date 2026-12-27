package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.ChannelReviewLegalLinks
import com.example.data.model.ChannelReviewOrder
import com.example.data.model.ChannelReviewOrderLockConfig
import com.example.data.model.ChannelReviewPlan
import com.example.data.model.ChannelReviewTaxConfig
import com.example.data.model.OrderChatMessage
import com.example.data.model.OrderDailyLog
import com.example.data.model.RefundRequest
import com.example.data.model.SocialProfileLink
import com.example.data.model.VerifiedReview
import com.example.data.model.defaultChannelReviewPlans
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class ChannelReviewRepository(context: Context) {
    private val db: FirebaseFirestore = runCatching {
        FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))
    }.getOrElse {
        FirebaseFirestore.getInstance()
    }
    private val auth = Firebase.auth
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    fun observePlans(): Flow<List<ChannelReviewPlan>> =
        db.collection("channel_review_plans")
            .snapshots()
            .map { snap ->
                val list = snap.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(ChannelReviewPlan::class.java)?.let {
                            if (it.id.isBlank()) it.copy(id = doc.id) else it
                        }
                    }.getOrNull()
                }.filter { it.active }
                    .sortedBy { it.sortOrder }
                if (list.isEmpty()) defaultChannelReviewPlans() else list
            }
            .catch { err ->
                if (err is CancellationException) throw err
                emit(defaultChannelReviewPlans())
            }

    fun observeApprovedReviews(): Flow<List<VerifiedReview>> =
        db.collection("verified_reviews")
            .whereEqualTo("approved", true)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(VerifiedReview::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.let { if (it.id.isBlank()) it.copy(id = doc.id) else it }
                    }.getOrNull()
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { err ->
                if (err is CancellationException) throw err
                emit(emptyList())
            }

    fun observeTaxConfig(): Flow<ChannelReviewTaxConfig> =
        db.collection("channel_review_config")
            .document("tax_settings")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    ChannelReviewTaxConfig(
                        gstEnabled = snap.getBoolean("gstEnabled") == true,
                        gstPercent = (snap.get("gstPercent") as? Number)?.toDouble()?.coerceIn(0.0, 50.0) ?: 18.0,
                        gstOffLabel = snap.getString("gstOffLabel").orEmpty()
                            .ifBlank { "GST FREE — Special Gift From SKRIPZO!" }
                    )
                } else {
                    ChannelReviewTaxConfig()
                }
            }
            .catch { err ->
                if (err is CancellationException) throw err
                emit(ChannelReviewTaxConfig())
            }

    fun observeOrderLock(): Flow<ChannelReviewOrderLockConfig> =
        db.collection("channel_review_config")
            .document("order_lock")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    ChannelReviewOrderLockConfig(
                        acceptingOrders = snap.getBoolean("acceptingOrders") != false,
                        lockReason = snap.getString("lockReason").orEmpty()
                            .ifBlank { "Orders are temporarily paused while we finish existing reviews." },
                        expectedReopenAt = snap.getString("expectedReopenAt").orEmpty()
                    )
                } else {
                    ChannelReviewOrderLockConfig()
                }
            }
            .catch { err ->
                if (err is CancellationException) throw err
                emit(ChannelReviewOrderLockConfig())
            }

    fun observeMyOrders(uid: String): Flow<List<ChannelReviewOrder>> =
        db.collection("channel_review_orders")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(ChannelReviewOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.let { if (it.id.isBlank()) it.copy(id = doc.id) else it }
                    }.getOrNull()
                }.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { err ->
                if (err is CancellationException) throw err
                emit(emptyList())
            }

    fun observeOrderMessages(orderDocId: String): Flow<List<OrderChatMessage>> =
        db.collection("channel_review_orders")
            .document(orderDocId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(OrderChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.let { if (it.id.isBlank()) it.copy(id = doc.id) else it }
                    }.getOrNull()
                }
            }
            .catch { err ->
                if (err is CancellationException) throw err
                emit(emptyList())
            }

    fun observeLegalLinks(): Flow<ChannelReviewLegalLinks> =
        db.collection("channel_review_config")
            .document("legal_links")
            .snapshots()
            .map { snap ->
                if (snap.exists()) {
                    ChannelReviewLegalLinks(
                        termsUrl = snap.getString("termsUrl").orEmpty().trim(),
                        reviewPolicyUrl = snap.getString("reviewPolicyUrl").orEmpty().trim(),
                        disclaimerUrl = snap.getString("disclaimerUrl").orEmpty().trim(),
                        refundPolicyUrl = snap.getString("refundPolicyUrl").orEmpty().trim()
                    )
                } else {
                    ChannelReviewLegalLinks()
                }
            }
            .catch { err ->
                if (err is CancellationException) throw err
                emit(ChannelReviewLegalLinks())
            }

    fun observeOrderDailyLogs(orderDocId: String): Flow<List<OrderDailyLog>> =
        db.collection("channel_review_orders")
            .document(orderDocId)
            .collection("daily_logs")
            .orderBy("dayNumber", Query.Direction.ASCENDING)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(OrderDailyLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.let { if (it.id.isBlank()) it.copy(id = doc.id) else it }
                    }.getOrNull()
                }
            }
            .catch { err ->
                if (err is CancellationException) throw err
                emit(emptyList())
            }

    fun observeMyRefunds(uid: String): Flow<Map<String, RefundRequest>> =
        db.collection("refund_requests")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(RefundRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                            ?.let { if (it.id.isBlank()) it.copy(id = doc.id) else it }
                    }.getOrNull()
                }.associateBy { it.orderId.ifBlank { it.id } }
            }
            .catch { err ->
                if (err is CancellationException) throw err
                emit(emptyMap())
            }

    suspend fun saveUserPhones(uid: String, primaryPhone: String, backupPhone: String): Result<Unit> {
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "primaryPhone" to primaryPhone.trim().take(24),
                    "backupPhone" to backupPhone.trim().take(24),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    /**
     * Saves an order record (`paymentVerified = false` until server HMAC verification succeeds).
     * Never self-sets `paymentVerified = true` on the client.
     */
    suspend fun submitPendingUnverifiedOrder(
        uid: String,
        userName: String,
        lockedEmail: String,
        primaryPhone: String,
        backupPhone: String,
        socialLinks: List<SocialProfileLink>,
        niche: String,
        mainGoal: String,
        plan: ChannelReviewPlan,
        basePrice: Double,
        promoCode: String = "",
        promoDiscountAmount: Double = 0.0,
        gstEnabled: Boolean,
        gstPercent: Double,
        gstAmount: Double,
        gstOffLabel: String,
        finalPayableAmount: Double,
        caseStudyAllowed: Boolean,
        razorpayPaymentId: String = "",
        razorpayOrderId: String = "",
        customOrderDocId: String = ""
    ): Result<String> {
        val orderDocId = customOrderDocId.ifBlank { "cr_${System.currentTimeMillis()}_${uid.take(6)}" }
        val path = "channel_review_orders/$orderDocId"
        return try {
            saveUserPhones(uid, primaryPhone, backupPhone)
            val payload = hashMapOf(
                "orderId" to orderDocId,
                "razorpayOrderId" to razorpayOrderId.trim(),
                "razorpayPaymentId" to razorpayPaymentId.trim(),
                "userId" to uid,
                "userName" to userName.trim().ifBlank { "Creator" }.take(80),
                "email" to lockedEmail.trim().take(120),
                "primaryPhone" to primaryPhone.trim().take(24),
                "backupPhone" to backupPhone.trim().take(24),
                "socialLinks" to socialLinks.map {
                    mapOf("platform" to it.platform, "handle" to it.handle, "url" to it.url)
                },
                "niche" to niche.trim().take(100),
                "mainGoal" to mainGoal.trim().take(1200),
                "planId" to plan.id.ifBlank { "custom" },
                "planTitle" to plan.title.trim().take(100),
                "basePrice" to basePrice,
                "promoCode" to promoCode.trim().uppercase().take(32),
                "promoDiscountAmount" to promoDiscountAmount.coerceAtLeast(0.0),
                "gstEnabled" to gstEnabled,
                "gstPercent" to gstPercent,
                "gstAmount" to gstAmount,
                "gstOffLabel" to gstOffLabel.take(140),
                "finalPayableAmount" to finalPayableAmount,
                "paymentVerified" to false,
                "paymentStatus" to if (razorpayPaymentId.isNotBlank()) "paid_verifying" else "unverified",
                "status" to "pending",
                "caseStudyAllowed" to caseStudyAllowed,
                "termsAccepted" to true,
                "adminNote" to "",
                "rejectionReason" to "",
                "meetingPlatform" to "",
                "meetingUrl" to "",
                "meetingDateTimeMillis" to 0L,
                "scheduledCallTime" to "",
                "officialCallerNumber" to "",
                "deliveryEtaText" to "48 hours",
                "deliveryTargetMillis" to (System.currentTimeMillis() + 48L * 3600L * 1000L),
                "completionMessage" to "",
                "reportUrl" to "",
                "humanSupportRequested" to false,
                "chatMode" to "ai",
                "chatUnreadForAdmin" to false,
                "chatUnreadForUser" to false,
                "lastMessagePreview" to "",
                "lastMessageSenderRole" to "",
                "hasSubmittedReview" to false,
                "notificationSeen" to false,
                "meetingLinkClicked" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("channel_review_orders").document(orderDocId).set(payload).await()
            Result.success(orderDocId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createServerChannelReviewOrder(
        backendBaseUrl: String,
        planId: String,
        primaryPhone: String,
        backupPhone: String,
        socialLinks: List<SocialProfileLink>,
        niche: String,
        mainGoal: String,
        caseStudyAllowed: Boolean,
        promoCode: String
    ): Result<JSONObject> = withContext(Dispatchers.IO) {
        runCatching {
            val idToken = auth.currentUser?.getIdToken(false)?.await()?.token.orEmpty()
            require(idToken.isNotBlank()) { "Please sign in first." }
            val url = "${backendBaseUrl.trimEnd('/')}/api/channel-review/create-order"
            val body = JSONObject().apply {
                put("planId", planId)
                put("primaryPhone", primaryPhone)
                put("backupPhone", backupPhone)
                put("niche", niche)
                put("mainGoal", mainGoal)
                put("caseStudyAllowed", caseStudyAllowed)
                put("termsAccepted", true)
                put("promoCode", promoCode)
                put("socialLinks", org.json.JSONArray().apply {
                    socialLinks.forEach { s ->
                        put(JSONObject().apply {
                            put("platform", s.platform)
                            put("handle", s.handle)
                            put("url", s.url)
                        })
                    }
                })
            }
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $idToken")
                .post(body.toString().toRequestBody(jsonMedia))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = JSONObject(raw.ifBlank { "{}" })
                if (!resp.isSuccessful || !json.optBoolean("ok", false)) {
                    throw IllegalStateException(json.optString("error").ifBlank { "Order creation failed." })
                }
                json
            }
        }
    }

    suspend fun verifyServerChannelReviewPayment(
        backendBaseUrl: String,
        orderDocId: String,
        razorpayOrderId: String,
        razorpayPaymentId: String,
        razorpaySignature: String
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        runCatching {
            val idToken = auth.currentUser?.getIdToken(false)?.await()?.token.orEmpty()
            require(idToken.isNotBlank()) { "Please sign in first." }
            val url = "${backendBaseUrl.trimEnd('/')}/api/channel-review/verify-payment"
            val body = JSONObject().apply {
                put("orderDocId", orderDocId)
                put("razorpayOrderId", razorpayOrderId)
                put("razorpayPaymentId", razorpayPaymentId)
                put("razorpaySignature", razorpaySignature)
            }
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer $idToken")
                .post(body.toString().toRequestBody(jsonMedia))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                val json = JSONObject(raw.ifBlank { "{}" })
                resp.isSuccessful && json.optBoolean("verified", false)
            }
        }
    }

    suspend fun sendOrderChatMessage(
        orderDocId: String,
        senderName: String,
        text: String,
        senderRole: String = "user",
        isEscalationNotice: Boolean = false
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val cleanText = text.trim().take(1500)
        if (cleanText.isBlank()) return Result.success(Unit)
        val msgId = "m_${System.currentTimeMillis()}_${(100..999).random()}"
        return try {
            val msgMap = hashMapOf(
                "senderRole" to senderRole,
                "senderUid" to uid,
                "senderName" to senderName.ifBlank { if (senderRole == "ai") "SKRIPZO AI" else "Creator" }.take(60),
                "text" to cleanText,
                "isEscalationNotice" to isEscalationNotice,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("channel_review_orders").document(orderDocId)
                .collection("messages").document(msgId).set(msgMap).await()

            val updates = hashMapOf<String, Any>(
                "lastMessagePreview" to cleanText.take(160),
                "lastMessageSenderRole" to senderRole,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (senderRole == "user") {
                updates["chatUnreadForAdmin"] = true
            }
            db.collection("channel_review_orders").document(orderDocId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "channel_review_orders/$orderDocId/messages/$msgId")
            Result.failure(e)
        }
    }

    suspend fun requestHumanSupport(orderDocId: String, senderName: String): Result<Unit> {
        return try {
            db.collection("channel_review_orders").document(orderDocId).update(
                mapOf(
                    "humanSupportRequested" to true,
                    "chatUnreadForAdmin" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            sendOrderChatMessage(
                orderDocId = orderDocId,
                senderName = senderName,
                text = "I'd like to connect with the SKRIPZO Support Team for this order.",
                senderRole = "user",
                isEscalationNotice = true
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchOrderSupportAiReply(
        backendBaseUrl: String,
        order: ChannelReviewOrder,
        userMessage: String
    ): String = withContext(Dispatchers.IO) {
        if (backendBaseUrl.startsWith("https://")) {
            val remoteReply = runCatching {
                val idToken = auth.currentUser?.getIdToken(false)?.await()?.token.orEmpty()
                if (idToken.isBlank()) return@runCatching ""
                val url = "${backendBaseUrl.trimEnd('/')}/api/ai/order-support-chat"
                val body = JSONObject().apply {
                    put("orderId", order.id.ifBlank { order.orderId })
                    put("message", userMessage.take(1200))
                }
                val req = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer $idToken")
                    .post(body.toString().toRequestBody(jsonMedia))
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    val json = JSONObject(resp.body?.string().orEmpty().ifBlank { "{}" })
                    if (resp.isSuccessful && json.optBoolean("ok", false)) json.optString("reply") else ""
                }
            }.getOrDefault("")
            if (remoteReply.isNotBlank()) return@withContext remoteReply
        }

        // Polite order-context-aware local AI response when backend proxy is not configured
        val statusLabel = order.status.replace("_", " ").replaceFirstChar { it.uppercase() }
        val eta = order.deliveryEtaText.ifBlank { "within 48 hours" }
        val oid = order.orderId.ifBlank { order.id }
        val lower = userMessage.lowercase()
        when {
            lower.contains("screenshot") || lower.contains("image") || lower.contains("photo") || lower.contains("proof") ->
                "To keep the app lightweight and secure, image uploads are disabled in chat. Please email your YT Studio / IG Insights screenshots to support@minesaf.in with Order ID $oid."
            lower.contains("refund") || lower.contains("money") ->
                if (order.status.equals("rejected", ignoreCase = true)) {
                    "This order is eligible for a refund. Tap \"Request Refund\" on your order card, or tap \"Connect to Support Team\" for help."
                } else {
                    "Your order ($oid) is currently \"$statusLabel\". If you need billing or cancellation help, tap \"Connect to Support Team\" and a specialist will review it."
                }
            lower.contains("call") || lower.contains("meet") || lower.contains("zoom") || lower.contains("time") ->
                if (order.scheduledCallTime.isNotBlank() || order.meetingUrl.isNotBlank()) {
                    "Your call schedule: ${order.scheduledCallTime.ifBlank { "See meeting card" }}." +
                        (if (order.officialCallerNumber.isNotBlank()) " Verified caller: ${order.officialCallerNumber}." else "") +
                        " Always check this number before picking up."
                } else {
                    "Our experts haven't locked your call slot yet (Status: $statusLabel, ETA: $eta). As soon as it's ready, the meeting link and timer will show on your order card."
                }
            lower.contains("invoice") || lower.contains("bill") || lower.contains("pdf") ->
                "You can download your PDF invoice directly from your order card using \"Download Invoice (PDF)\" once payment is verified."
            else ->
                "Hi! Your ${order.planTitle} order ($oid) is currently \"$statusLabel\" with estimated delivery $eta. Need a real person? Tap \"Connect to Support Team\" anytime."
        }
    }

    suspend fun markChatReadByUser(orderDocId: String) {
        if (auth.currentUser == null || orderDocId.isBlank()) return
        runCatching {
            db.collection("channel_review_orders").document(orderDocId).update(
                mapOf(
                    "chatUnreadForUser" to false,
                    "lastViewedByUserAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun submitVerifiedReview(
        order: ChannelReviewOrder,
        rating: Int,
        comment: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val orderDocId = order.id.ifBlank { order.orderId }
        val reviewId = "rev_$orderDocId"
        return try {
            val payload = hashMapOf(
                "orderId" to orderDocId,
                "userId" to uid,
                "userName" to order.userName.ifBlank { "Creator" }.take(60),
                "planTitle" to order.planTitle.take(80),
                "rating" to rating.coerceIn(1, 5),
                "comment" to comment.trim().take(400),
                "approved" to false,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("verified_reviews").document(reviewId).set(payload).await()
            db.collection("channel_review_orders").document(orderDocId).update(
                mapOf(
                    "hasSubmittedReview" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "verified_reviews/$reviewId")
            Result.failure(e)
        }
    }

    suspend fun markOrderSeen(orderDocId: String) {
        if (auth.currentUser == null || orderDocId.isBlank()) return
        runCatching {
            db.collection("channel_review_orders").document(orderDocId).update(
                mapOf(
                    "notificationSeen" to true,
                    "lastViewedByUserAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun markMeetingLinkClicked(orderDocId: String) {
        if (auth.currentUser == null || orderDocId.isBlank()) return
        runCatching {
            db.collection("channel_review_orders").document(orderDocId).update(
                mapOf(
                    "meetingLinkClicked" to true,
                    "lastViewedByUserAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun submitRefundRequest(
        order: ChannelReviewOrder,
        payoutMethod: String,
        upiId: String,
        bankAccountNumber: String,
        ifscCode: String,
        accountHolderName: String,
        note: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val docId = order.id.ifBlank { order.orderId }
        val path = "refund_requests/$docId"
        return try {
            val payload = hashMapOf(
                "orderId" to docId,
                "userId" to uid,
                "userEmail" to order.email,
                "primaryPhone" to order.primaryPhone,
                "paymentId" to order.razorpayPaymentId,
                "amountInr" to order.finalPayableAmount,
                "payoutMethod" to payoutMethod,
                "upiId" to upiId.trim().take(100),
                "bankAccountNumber" to bankAccountNumber.trim().take(32),
                "ifscCode" to ifscCode.trim().uppercase().take(16),
                "accountHolderName" to accountHolderName.trim().take(80),
                "note" to note.trim().take(400),
                "status" to "pending",
                "utrRefId" to "",
                "rejectionReason" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("refund_requests").document(docId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun syncUploadStreakToCloud(uid: String, streakCount: Int, lastDoneDate: String) {
        if (uid.isBlank()) return
        runCatching {
            db.collection("users").document(uid).update(
                mapOf(
                    "uploadStreakCount" to streakCount.toLong().coerceAtLeast(0L),
                    "lastUploadDoneDate" to lastDoneDate.take(16),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }
}
