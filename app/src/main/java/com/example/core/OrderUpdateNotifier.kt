package com.example.core

import android.content.Context
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

/**
 * Watches the signed-in creator's `channel_review_orders` in real time and pops up
 * IMPORTANCE_HIGH heads-up notifications when Admin:
 * - updates order status (e.g., contacting_soon, in_review, completed, rejected)
 * - joins the support chat (`chatMode` -> "human")
 * - replies with a support message (`lastMessageSenderRole` == "admin")
 * Works 100% on the free Firebase Spark plan without requiring Cloud Functions!
 */
object OrderUpdateNotifier {
    private data class OrderSnapshotState(
        val status: String,
        val chatMode: String,
        val lastMessagePreview: String,
        val lastSenderRole: String
    )

    private var registration: ListenerRegistration? = null
    private var attachedUid: String? = null
    private var initialized = false
    private val lastStates = mutableMapOf<String, OrderSnapshotState>()

    fun attach(context: Context, uid: String) {
        if (uid.isBlank()) return
        if (attachedUid == uid && registration != null) return
        detach()
        attachedUid = uid
        initialized = false
        lastStates.clear()
        val appContext = context.applicationContext
        OrderNotificationHelper.ensureChannel(appContext)

        val db = runCatching {
            FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
        }.getOrElse {
            FirebaseFirestore.getInstance()
        }

        registration = db.collection("channel_review_orders")
            .whereEqualTo("userId", uid)
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                val firstLoad = !initialized
                for (doc in snap.documents) {
                    val oid = doc.getString("orderId").orEmpty().ifBlank { doc.id }
                    val planTitle = doc.getString("planTitle").orEmpty().ifBlank { "Channel Review" }
                    val status = doc.getString("status").orEmpty().ifBlank { "pending" }
                    val chatMode = doc.getString("chatMode").orEmpty().ifBlank { "ai" }
                    val lastPreview = doc.getString("lastMessagePreview").orEmpty()
                    val lastSender = doc.getString("lastMessageSenderRole").orEmpty()

                    val prev = lastStates[doc.id]
                    val current = OrderSnapshotState(status, chatMode, lastPreview, lastSender)
                    lastStates[doc.id] = current

                    if (!firstLoad && prev != null) {
                        when {
                            lastSender == "admin" && lastPreview.isNotBlank() && lastPreview != prev.lastMessagePreview -> {
                                OrderNotificationHelper.showHeadsUpOrderNotification(
                                    context = appContext,
                                    orderId = doc.id,
                                    title = "SKRIPZO Support Reply",
                                    body = lastPreview.take(140),
                                    openChat = true
                                )
                            }
                            chatMode == "human" && prev.chatMode != "human" -> {
                                OrderNotificationHelper.showHeadsUpOrderNotification(
                                    context = appContext,
                                    orderId = doc.id,
                                    title = "Support Team Connected",
                                    body = "A SKRIPZO specialist joined your chat for $planTitle ($oid).",
                                    openChat = true
                                )
                            }
                            status != prev.status -> {
                                val nice = status.replace("_", " ").replaceFirstChar { it.uppercase() }
                                OrderNotificationHelper.showHeadsUpOrderNotification(
                                    context = appContext,
                                    orderId = doc.id,
                                    title = "Order Update: $nice",
                                    body = "Your $planTitle order ($oid) is now $nice.",
                                    openChat = false
                                )
                            }
                        }
                    }
                }
                initialized = true
            }
    }

    fun detach() {
        registration?.remove()
        registration = null
        attachedUid = null
        initialized = false
        lastStates.clear()
    }
}
