package com.example.core

import android.content.Context
import com.example.R
import com.example.data.model.PromoCode
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.math.roundToInt

sealed class PromoValidationResult {
    data class Valid(
        val promo: PromoCode,
        val discountAmountInr: Int,
        val finalBaseInr: Int
    ) : PromoValidationResult()

    data class Invalid(val reason: String) : PromoValidationResult()
}

/**
 * Pure, unit-testable evaluator shared across Channel Review Checkout, Plans Subscription Checkout,
 * and unit tests.
 */
object PromoCodeEvaluator {
    const val SCOPE_CHANNEL_REVIEWS = "channel_reviews"
    const val SCOPE_APP_SUBSCRIPTIONS = "app_subscriptions"
    const val SCOPE_BOTH = "both"

    fun normalize(raw: String): String =
        raw.trim().uppercase().replace(Regex("[^A-Z0-9_-]"), "").take(32)

    fun evaluate(
        promo: PromoCode?,
        scope: String,
        orderBaseAmountInr: Int,
        userUsedCount: Int = 0,
        nowMillis: Long = System.currentTimeMillis()
    ): PromoValidationResult {
        if (promo == null) {
            return PromoValidationResult.Invalid("Invalid promo code.")
        }
        if (!promo.active) {
            return PromoValidationResult.Invalid("This promo code is currently paused.")
        }
        val pScope = promo.scope.lowercase().trim()
        if (pScope != SCOPE_BOTH && pScope != scope.lowercase().trim()) {
            val msg = if (pScope == SCOPE_CHANNEL_REVIEWS) {
                "This code works only for Pro Channel Reviews."
            } else {
                "This code works only for App Subscriptions."
            }
            return PromoValidationResult.Invalid(msg)
        }
        if (promo.expiresAtMillis > 0L && nowMillis > promo.expiresAtMillis) {
            return PromoValidationResult.Invalid("This promo code has expired.")
        }
        val minOrder = promo.minOrderValue.roundToInt().coerceAtLeast(0)
        if (orderBaseAmountInr < minOrder) {
            return PromoValidationResult.Invalid("Minimum order ₹$minOrder required for ${promo.code}.")
        }
        if (promo.maxTotalUses > 0 && promo.usedCount >= promo.maxTotalUses) {
            return PromoValidationResult.Invalid("This promo code has reached its total usage limit.")
        }
        if (promo.maxUsesPerUser > 0 && userUsedCount >= promo.maxUsesPerUser) {
            return PromoValidationResult.Invalid("You have already used ${promo.code} the maximum times.")
        }

        val safeBase = orderBaseAmountInr.coerceAtLeast(0)
        val rawDiscount = if (promo.discountType.equals("flat", ignoreCase = true)) {
            promo.discountValue
        } else {
            (safeBase * promo.discountValue.coerceIn(0.0, 95.0)) / 100.0
        }
        val discountInr = rawDiscount.roundToInt().coerceIn(0, safeBase)
        val finalBase = (safeBase - discountInr).coerceAtLeast(0)
        return PromoValidationResult.Valid(
            promo = promo,
            discountAmountInr = discountInr,
            finalBaseInr = finalBase
        )
    }
}

class PromoCodeManager(context: Context) {
    private val db: FirebaseFirestore = runCatching {
        FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))
    }.getOrElse {
        FirebaseFirestore.getInstance()
    }

    fun observeActivePromos(scope: String): Flow<List<PromoCode>> =
        db.collection("promo_codes")
            .snapshots()
            .map { snap ->
                val now = System.currentTimeMillis()
                snap.documents.mapNotNull { doc ->
                    runCatching {
                        doc.toObject(PromoCode::class.java)?.let {
                            val codeVal = it.code.ifBlank { doc.id }
                            it.copy(id = doc.id, code = codeVal)
                        }
                    }.getOrNull()
                }.filter { p ->
                    p.active &&
                        (p.scope == PromoCodeEvaluator.SCOPE_BOTH || p.scope == scope) &&
                        (p.expiresAtMillis <= 0L || p.expiresAtMillis > now) &&
                        (p.maxTotalUses <= 0 || p.usedCount < p.maxTotalUses)
                }.sortedBy { it.expiresAtMillis.takeIf { ms -> ms > 0L } ?: Long.MAX_VALUE }
            }
            .catch { err ->
                if (err is CancellationException) throw err
                emit(emptyList())
            }

    suspend fun validateCode(
        rawCode: String,
        uid: String,
        scope: String,
        orderBaseAmountInr: Int
    ): PromoValidationResult {
        val code = PromoCodeEvaluator.normalize(rawCode)
        if (code.length < 2) return PromoValidationResult.Invalid("Enter a valid promo code.")
        return try {
            val promoSnap = db.collection("promo_codes").document(code).get().await()
            if (!promoSnap.exists()) return PromoValidationResult.Invalid("Promo code \"$code\" not found.")
            val promo = promoSnap.toObject(PromoCode::class.java)?.copy(
                id = promoSnap.id,
                code = promoSnap.getString("code").orEmpty().ifBlank { promoSnap.id }
            )
            var userUsed = 0
            if (uid.isNotBlank() && (promo?.maxUsesPerUser ?: 0) > 0) {
                val redSnap = db.collection("promo_redemptions").document("${uid}_${code}").get().await()
                if (redSnap.exists()) {
                    userUsed = (redSnap.getLong("count") ?: 0L).toInt()
                }
            }
            PromoCodeEvaluator.evaluate(
                promo = promo,
                scope = scope,
                orderBaseAmountInr = orderBaseAmountInr,
                userUsedCount = userUsed
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            PromoValidationResult.Invalid("Unable to verify code right now. Please try again.")
        }
    }

    suspend fun recordRedemption(rawCode: String, uid: String) {
        val code = PromoCodeEvaluator.normalize(rawCode)
        if (code.isBlank() || uid.isBlank()) return
        runCatching {
            db.collection("promo_codes").document(code).update(
                mapOf(
                    "usedCount" to FieldValue.increment(1),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        runCatching {
            val redRef = db.collection("promo_redemptions").document("${uid}_${code}")
            val snap = redRef.get().await()
            if (snap.exists()) {
                redRef.update(
                    mapOf(
                        "count" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                redRef.set(
                    mapOf(
                        "userId" to uid,
                        "code" to code,
                        "count" to 1,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
        }
    }
}
