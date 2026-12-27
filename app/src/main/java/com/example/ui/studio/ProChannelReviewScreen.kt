package com.example.ui.studio

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.OrderInvoicePdfGenerator
import com.example.core.PromoCodeEvaluator
import com.example.core.PromoCodeManager
import com.example.core.PromoValidationResult
import com.example.core.RazorpayCheckoutBridge
import com.example.core.RazorpayCheckoutEvent
import com.example.data.model.ChannelReviewGstCalculator
import com.example.data.model.ChannelReviewLegalLinks
import com.example.data.model.ChannelReviewOrder
import com.example.data.model.ChannelReviewOrderLockConfig
import com.example.data.model.ChannelReviewPlan
import com.example.data.model.ChannelReviewTaxConfig
import com.example.data.model.OrderDailyLog
import com.example.data.model.PromoCode
import com.example.data.model.RefundRequest
import com.example.data.model.SocialProfileLink
import com.example.data.model.UserProfile
import com.example.data.model.VerifiedReview
import com.example.data.model.defaultChannelReviewPlans
import com.example.data.remote.ChannelReviewRepository
import com.example.ui.components.SkripzoLightSystemBarsEffect
import com.example.ui.components.SkripzoNeuButton
import com.example.ui.components.SkripzoNeuCanvasBackground
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.skripzoNeuShadow
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class PendingChannelReviewAttempt(
    val orderDocId: String,
    val razorpayOrderId: String,
    val plan: ChannelReviewPlan,
    val primaryPhone: String,
    val backupPhone: String,
    val socials: List<SocialProfileLink>,
    val niche: String,
    val goal: String,
    val caseStudyAllowed: Boolean,
    val basePrice: Double,
    val promoCode: String,
    val promoDiscount: Double,
    val gstEnabled: Boolean,
    val gstPercent: Double,
    val gstAmount: Double,
    val gstOffLabel: String,
    val totalPayable: Double,
    val serverCreated: Boolean
)

@Composable
fun ProChannelReviewScreen(
    userProfile: UserProfile?,
    razorpayKeyId: String = "",
    backendBaseUrl: String = "",
    initialOrderIdToOpen: String? = null,
    initialOpenChat: Boolean = false,
    onConsumeInitialOrderTarget: () -> Unit = {},
    onClose: () -> Unit,
    onToast: (String) -> Unit
) {
    SkripzoLightSystemBarsEffect()
    BackHandler(onBack = onClose)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val repo = remember(context) { ChannelReviewRepository(context) }
    val promoManager = remember(context) { PromoCodeManager(context) }

    val uid = userProfile?.userId.orEmpty().ifBlank { userProfile?.id.orEmpty() }
    val plans by repo.observePlans().collectAsStateWithLifecycle(initialValue = defaultChannelReviewPlans())
    val taxConfig by repo.observeTaxConfig().collectAsStateWithLifecycle(initialValue = ChannelReviewTaxConfig())
    val orderLock by repo.observeOrderLock().collectAsStateWithLifecycle(initialValue = ChannelReviewOrderLockConfig())
    val legalLinks by repo.observeLegalLinks().collectAsStateWithLifecycle(initialValue = ChannelReviewLegalLinks())
    val approvedReviews by repo.observeApprovedReviews().collectAsStateWithLifecycle(initialValue = emptyList())
    val activePromos by remember(promoManager) {
        promoManager.observeActivePromos(PromoCodeEvaluator.SCOPE_CHANNEL_REVIEWS)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val myOrders by remember(uid) { repo.observeMyOrders(uid) }.collectAsStateWithLifecycle(initialValue = emptyList())
    val myRefunds by remember(uid) { repo.observeMyRefunds(uid) }.collectAsStateWithLifecycle(initialValue = emptyMap())

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Plans & Book, 1 = My Orders
    var focusedPlanId by remember { mutableStateOf("") }
    var ordersFilter by remember { mutableStateOf("all") } // all | active | completed | refunded_rejected
    var selectedPlan by remember { mutableStateOf<ChannelReviewPlan?>(null) }
    var refundTargetOrder by remember { mutableStateOf<ChannelReviewOrder?>(null) }
    var chatTargetOrderId by remember { mutableStateOf<String?>(null) }
    var reviewTargetOrder by remember { mutableStateOf<ChannelReviewOrder?>(null) }
    var activePolicySheet by remember { mutableStateOf<Pair<String, String>?>(null) }
    var pendingAttempt by remember { mutableStateOf<PendingChannelReviewAttempt?>(null) }
    var guideExpanded by remember { mutableStateOf(false) }

    val focusedPlan = remember(plans, focusedPlanId) {
        plans.firstOrNull { it.id == focusedPlanId } ?: plans.firstOrNull()
    }

    // Notification deep-link into exact Order Tracker / Support Chat
    LaunchedEffect(initialOrderIdToOpen, initialOpenChat, myOrders) {
        val targetId = initialOrderIdToOpen?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        activeTab = 1
        if (initialOpenChat) {
            chatTargetOrderId = targetId
        }
        onConsumeInitialOrderTarget()
    }

    // Listen ONLY to channel_review Razorpay callbacks
    LaunchedEffect(Unit) {
        RazorpayCheckoutBridge.events.collect { event ->
            val kind = when (event) {
                is RazorpayCheckoutEvent.Success -> event.checkoutKind
                is RazorpayCheckoutEvent.Failure -> event.checkoutKind
            }
            if (kind != "channel_review") return@collect

            val attempt = pendingAttempt
            pendingAttempt = null
            when (event) {
                is RazorpayCheckoutEvent.Success -> {
                    if (attempt == null) return@collect
                    if (!RazorpayCheckoutBridge.isValidPaymentId(event.paymentId)) {
                        onToast("Payment was not completed. No order was placed.")
                        return@collect
                    }
                    if (attempt.serverCreated && backendBaseUrl.startsWith("https://")) {
                        val verifyRes = repo.verifyServerChannelReviewPayment(
                            backendBaseUrl = backendBaseUrl,
                            orderDocId = attempt.orderDocId,
                            razorpayOrderId = event.orderId.ifBlank { attempt.razorpayOrderId },
                            razorpayPaymentId = event.paymentId,
                            razorpaySignature = event.signature
                        )
                        if (verifyRes.getOrDefault(false)) {
                            selectedPlan = null
                            activeTab = 1
                            onToast("Payment verified! Your Channel Review order is confirmed.")
                        } else {
                            onToast("Payment received (${event.paymentId}). Server verification pending.")
                            selectedPlan = null
                            activeTab = 1
                        }
                    } else {
                        val saveRes = repo.submitPendingUnverifiedOrder(
                            uid = uid,
                            userName = userProfile?.fullName.orEmpty(),
                            lockedEmail = userProfile?.email.orEmpty(),
                            primaryPhone = attempt.primaryPhone,
                            backupPhone = attempt.backupPhone,
                            socialLinks = attempt.socials,
                            niche = attempt.niche,
                            mainGoal = attempt.goal,
                            plan = attempt.plan,
                            basePrice = attempt.basePrice,
                            promoCode = attempt.promoCode,
                            promoDiscountAmount = attempt.promoDiscount,
                            gstEnabled = attempt.gstEnabled,
                            gstPercent = attempt.gstPercent,
                            gstAmount = attempt.gstAmount,
                            gstOffLabel = attempt.gstOffLabel,
                            finalPayableAmount = attempt.totalPayable,
                            caseStudyAllowed = attempt.caseStudyAllowed,
                            razorpayPaymentId = event.paymentId,
                            razorpayOrderId = event.orderId,
                            customOrderDocId = attempt.orderDocId
                        )
                        if (saveRes.isSuccess) {
                            if (attempt.promoCode.isNotBlank() && uid.isNotBlank()) {
                                promoManager.recordRedemption(attempt.promoCode, uid)
                            }
                            selectedPlan = null
                            activeTab = 1
                            onToast("Payment received (${event.paymentId})! Order saved for final confirmation.")
                        } else {
                            onToast("Payment received (${event.paymentId}), but saving order failed. Contact support@minesaf.in.")
                        }
                    }
                }
                is RazorpayCheckoutEvent.Failure -> {
                    onToast(event.message.ifBlank { "Payment cancelled. No order was placed." })
                }
            }
        }
    }

    // Silent Read-Receipt when viewing My Orders tab
    LaunchedEffect(activeTab, myOrders) {
        if (activeTab == 1) {
            myOrders.filter { !it.notificationSeen }.forEach { order ->
                repo.markOrderSeen(order.id.ifBlank { order.orderId })
            }
        }
    }

    val isBlocked = userProfile?.isBlockedFromOrders == true
    val canAcceptNewOrder = orderLock.acceptingOrders && !isBlocked
    val activeChatOrder = remember(chatTargetOrderId, myOrders) {
        chatTargetOrderId?.let { id -> myOrders.firstOrNull { it.id == id || it.orderId == id } }
    }

    SkripzoNeuCanvasBackground(glowCenterYFraction = 0.12f) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(44.dp)
                        .skripzoNeuShadow(cornerRadius = 22.dp, darkBlurPx = 12f, darkOffsetYPx = 4f, darkAlpha = 0.34f)
                        .clip(CircleShape)
                        .background(scheme.surface)
                        .border(1.dp, SkripzoNeuTokens.Divider, CircleShape)
                        .clickable(role = Role.Button, onClick = onClose)
                        .testTag("pro_review_back_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = scheme.onSurface, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Pro Channel Review", style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold), color = scheme.onSurface)
                    Text("1-on-1 growth audit by SKRIPZO experts", style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp), color = scheme.onSurfaceVariant)
                }
            }

            // Tab Switcher
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val unseenCount = myOrders.count { !it.notificationSeen || it.chatUnreadForUser }
                listOf(
                    0 to "Plans & Book",
                    1 to if (unseenCount > 0) "My Orders ($unseenCount new)" else "My Orders (${myOrders.size})"
                ).forEach { (idx, label) ->
                    val selected = activeTab == idx
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) scheme.primary else scheme.surface,
                        border = BorderStroke(1.dp, if (selected) scheme.primary else SkripzoNeuTokens.Divider),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clickable(role = Role.Tab) { activeTab = idx }
                            .testTag("pro_review_tab_$idx")
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp), color = if (selected) scheme.onPrimary else scheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            AnimatedContent(
                targetState = activeTab,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                label = "pro_review_tabs",
                modifier = Modifier.weight(1f)
            ) { tab ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (tab == 0) {
                        if (isBlocked) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = scheme.errorContainer,
                                border = BorderStroke(1.dp, scheme.error.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Outlined.Lock, contentDescription = null, tint = scheme.error, modifier = Modifier.size(20.dp))
                                    Text(
                                        text = userProfile?.blockReason?.ifBlank { "Your account is currently restricted from placing new Channel Review orders." }
                                            ?: "Your account is currently restricted from placing new orders.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onErrorContainer
                                    )
                                }
                            }
                        } else if (!orderLock.acceptingOrders) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = scheme.primaryContainer,
                                border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("Booking Temporarily Paused", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = scheme.primary)
                                    Text(orderLock.lockReason, style = MaterialTheme.typography.bodySmall, color = scheme.onSurface)
                                    if (orderLock.expectedReopenAt.isNotBlank()) {
                                        Text("Expected reopen: ${orderLock.expectedReopenAt}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = scheme.primary)
                                    }
                                }
                            }
                        }

                        // 3-Step How It Works Strip (clean wrapping, zero cut-off)
                        SkripzoNeuCard(cornerRadius = 20.dp) {
                            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("How It Works", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = scheme.onSurface)
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(
                                        "1. Pick Plan" to "Pay via Razorpay",
                                        "2. Live Audit" to "Call / Video",
                                        "3. Action Plan" to "PDF + Growth"
                                    ).forEach { (step, sub) ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = scheme.background,
                                            border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = step,
                                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold, lineHeight = 14.sp),
                                                    color = scheme.primary,
                                                    textAlign = TextAlign.Center,
                                                    maxLines = 2
                                                )
                                                Text(
                                                    text = sub,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, lineHeight = 13.sp),
                                                    color = scheme.onSurfaceVariant,
                                                    textAlign = TextAlign.Center,
                                                    maxLines = 2
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Verified Creator Reviews Slider (Admin-Approved Only)
                        if (approvedReviews.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Verified Creator Reviews", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = scheme.onSurface)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    items(approvedReviews, key = { it.id.ifBlank { it.orderId } }) { rev ->
                                        VerifiedReviewCard(rev)
                                    }
                                }
                            }
                        }

                        if (!taxConfig.gstEnabled) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = scheme.primaryContainer,
                                border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "🎁 ${taxConfig.gstOffLabel.ifBlank { "GST FREE — Special Gift From SKRIPZO!" }}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = scheme.primary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }

                        // Executive Horizontal Scrollable Plan Selector (Right-to-Left / Swipeable Pills)
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Choose Your Plan",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = scheme.onSurface
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth().testTag("review_plan_selector_row")
                            ) {
                                items(plans, key = { it.id }) { plan ->
                                    val isSelected = focusedPlan?.id == plan.id
                                    val b = ChannelReviewGstCalculator.calculate(plan.basePrice, taxConfig)
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (isSelected) scheme.primary else scheme.surface,
                                        border = BorderStroke(1.dp, if (isSelected) scheme.primary else SkripzoNeuTokens.Divider),
                                        shadowElevation = if (isSelected) 3.dp else 0.dp,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .clickable(role = Role.Tab) { focusedPlanId = plan.id }
                                            .testTag("review_plan_pill_${plan.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = plan.title,
                                                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                                color = if (isSelected) scheme.onPrimary else scheme.onSurface,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = "₹${b.totalPayable}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = if (isSelected) scheme.onPrimary.copy(alpha = 0.85f) else scheme.primary
                                            )
                                        }
                                    }
                                }
                            }

                            // Single Focused Animated Plan Details Card
                            focusedPlan?.let { activePlan ->
                                AnimatedContent(
                                    targetState = activePlan,
                                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(140)) },
                                    label = "focused_plan_detail"
                                ) { plan ->
                                    val breakdown = ChannelReviewGstCalculator.calculate(plan.basePrice, taxConfig)
                                    SkripzoNeuCard(cornerRadius = 24.dp) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(18.dp).animateContentSize(),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Text(plan.title, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = 20.sp), color = scheme.onSurface)
                                                    Text("${plan.durationLabel} • ${plan.deliveryType}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold), color = scheme.primary)
                                                    if (plan.bestFor.isNotBlank()) {
                                                        Surface(
                                                            shape = RoundedCornerShape(8.dp),
                                                            color = scheme.primaryContainer.copy(alpha = 0.65f)
                                                        ) {
                                                            Text(
                                                                text = "Best for: ${plan.bestFor}",
                                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                                color = scheme.onSurface,
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text("₹${breakdown.totalPayable}", style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold), color = scheme.primary)
                                                    Surface(
                                                        shape = RoundedCornerShape(999.dp),
                                                        color = if (breakdown.gstEnabled) scheme.surfaceVariant else scheme.primaryContainer
                                                    ) {
                                                        Text(
                                                            text = if (breakdown.gstEnabled) "+${breakdown.gstPercent.toInt()}% GST incl." else "GST Free",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.5.sp),
                                                            color = if (breakdown.gstEnabled) scheme.onSurfaceVariant else scheme.primary,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            HorizontalDivider(color = SkripzoNeuTokens.Divider)
                                            Text(
                                                text = "Benefits & What You Get",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                                color = scheme.onSurface
                                            )
                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                plan.features.forEach { f ->
                                                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                        Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                                                        Text(f, style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp, lineHeight = 19.sp), color = scheme.onSurface)
                                                    }
                                                }
                                            }
                                            SkripzoNeuButton(
                                                onClick = { selectedPlan = plan },
                                                enabled = canAcceptNewOrder,
                                                isAccent = true,
                                                height = 50.dp,
                                                cornerRadius = 14.dp,
                                                modifier = Modifier.testTag("select_review_plan_${plan.id}")
                                            ) {
                                                Text(
                                                    text = if (canAcceptNewOrder) "Book ${plan.title}" else "Booking Unavailable",
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 15.sp,
                                                    color = scheme.onPrimary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Screenshot Policy Note (Zero Image Uploads)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = scheme.surface,
                            border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.Email, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "Need to share YT Studio or IG Insights screenshots? Email them to support@minesaf.in with your Order ID.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant
                                )
                            }
                        }

                        // Expandable Guide
                        SkripzoNeuCard(cornerRadius = 20.dp) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { guideExpanded = !guideExpanded }
                                    .padding(16.dp)
                                    .animateContentSize(),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("What Happens After You Pay?", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = scheme.onSurface)
                                    Text(if (guideExpanded) "Hide" else "Read", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = scheme.primary)
                                }
                                AnimatedVisibility(visible = guideExpanded) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("• Your order appears inside My Orders with verified Razorpay status & PDF invoice.", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                                        Text("• Track live progress, delivery countdown, and chat with SKRIPZO AI or our Support Team.", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                                        Text("• Only answer calls from the verified caller number shown in your Anti-Spam Call Card. Never share OTPs.", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        // One Neat Legal & Policies Footer Block (opens In-App ModalBottomSheet WebView)
                        SkripzoNeuCard(cornerRadius = 20.dp) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Legal & Policies",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = scheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                                )
                                val policyItems = listOf(
                                    Triple("Terms & Conditions", legalLinks.termsUrl, Icons.Outlined.Gavel),
                                    Triple("Channel Review Policies", legalLinks.reviewPolicyUrl, Icons.Outlined.Description),
                                    Triple("Channel Review Disclaimer", legalLinks.disclaimerUrl, Icons.Outlined.PrivacyTip),
                                    Triple("Order Refund Policies", legalLinks.refundPolicyUrl, Icons.Outlined.Payments)
                                )
                                policyItems.forEachIndexed { idx, (label, url, icon) ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .clickable(role = Role.Button) { activePolicySheet = label to url }
                                            .padding(horizontal = 4.dp, vertical = 10.dp)
                                            .testTag("policy_link_$idx"),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(icon, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                                            color = scheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                                    }
                                    if (idx < policyItems.lastIndex) {
                                        HorizontalDivider(color = SkripzoNeuTokens.Divider.copy(alpha = 0.65f))
                                    }
                                }
                            }
                        }
                    } else {
                        // My Orders Tab with Sub-Filter Pills
                        val filterItems = listOf(
                            "all" to "All",
                            "active" to "Active",
                            "completed" to "Completed",
                            "refunded_rejected" to "Refunded / Rejected"
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth().testTag("my_orders_filter_row")
                        ) {
                            items(filterItems, key = { it.first }) { (key, label) ->
                                val selected = ordersFilter == key
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (selected) scheme.primary else scheme.surface,
                                    border = BorderStroke(1.dp, if (selected) scheme.primary else SkripzoNeuTokens.Divider),
                                    modifier = Modifier
                                        .heightIn(min = 40.dp)
                                        .clickable(role = Role.Tab) { ordersFilter = key }
                                        .testTag("orders_filter_$key")
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold),
                                            color = if (selected) scheme.onPrimary else scheme.onSurface,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        val filteredOrders = remember(myOrders, myRefunds, ordersFilter) {
                            myOrders.filter { order ->
                                val oid = order.id.ifBlank { order.orderId }
                                val r = myRefunds[oid]
                                val st = order.status.lowercase()
                                val isRefOrRej = st == "rejected" || r?.status == "paid" || r?.status == "pending" || r?.status == "rejected"
                                when (ordersFilter) {
                                    "active" -> st in listOf("pending", "contacting_soon", "in_review") && r?.status != "paid"
                                    "completed" -> st == "completed" && r?.status != "paid"
                                    "refunded_rejected" -> isRefOrRej
                                    else -> true
                                }
                            }
                        }

                        if (filteredOrders.isEmpty()) {
                            SkripzoNeuCard(cornerRadius = 22.dp) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (myOrders.isEmpty()) "No Review Orders Yet" else "No Orders in This Filter",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = scheme.onSurface
                                    )
                                    Text(
                                        text = if (myOrders.isEmpty()) "Pick a plan in Plans & Book to get a personalized growth audit." else "Switch filter tabs above to view other orders.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = scheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        } else {
                            filteredOrders.forEach { order ->
                                val oid = order.id.ifBlank { order.orderId }
                                val refund = myRefunds[oid]
                                ChannelReviewOrderTrackerCard(
                                    order = order,
                                    refund = refund,
                                    repo = repo,
                                    onJoinMeeting = { url ->
                                        scope.launch { repo.markMeetingLinkClicked(oid) }
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                        }.onFailure {
                                            onToast("Unable to open meeting link.")
                                        }
                                    },
                                    onDownloadInvoice = {
                                        OrderInvoicePdfGenerator.generateAndShareInvoice(context, order)
                                            .onFailure { onToast("Unable to generate PDF invoice right now.") }
                                    },
                                    onOpenSupportChat = {
                                        chatTargetOrderId = oid
                                    },
                                    onBookAgain = {
                                        val matchingPlan = plans.firstOrNull { it.id == order.planId } ?: plans.firstOrNull()
                                        if (matchingPlan != null && canAcceptNewOrder) {
                                            selectedPlan = matchingPlan
                                        } else {
                                            activeTab = 0
                                        }
                                    },
                                    onSubmitReview = { reviewTargetOrder = order },
                                    onRequestRefund = { refundTargetOrder = order }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }

    // Intake & Razorpay Checkout Dialog
    selectedPlan?.let { plan ->
        ChannelReviewIntakeDialog(
            plan = plan,
            taxConfig = taxConfig,
            userProfile = userProfile,
            uid = uid,
            activePromos = activePromos,
            promoManager = promoManager,
            onOpenTerms = { activePolicySheet = "Terms & Conditions" to legalLinks.termsUrl },
            onDismiss = { selectedPlan = null },
            onPayWithRazorpay = { primaryPhone, backupPhone, socials, niche, goal, caseStudyAllowed, promoCode, promoDiscount ->
                val hostActivity = context.findHostActivity()
                if (hostActivity == null) {
                    onToast("Unable to launch Razorpay checkout right now.")
                    return@ChannelReviewIntakeDialog
                }
                val breakdown = ChannelReviewGstCalculator.calculate(
                    basePrice = plan.basePrice,
                    taxConfig = taxConfig,
                    promoDiscountAmount = promoDiscount,
                    appliedPromoCode = promoCode
                )
                scope.launch {
                    val cleanKey = RazorpayCheckoutBridge.sanitizeKeyId(razorpayKeyId)
                    if (backendBaseUrl.startsWith("https://")) {
                        val serverOrderRes = repo.createServerChannelReviewOrder(
                            backendBaseUrl = backendBaseUrl,
                            planId = plan.id,
                            primaryPhone = primaryPhone,
                            backupPhone = backupPhone,
                            socialLinks = socials,
                            niche = niche,
                            mainGoal = goal,
                            caseStudyAllowed = caseStudyAllowed,
                            promoCode = promoCode
                        )
                        serverOrderRes.onSuccess { json ->
                            val orderDocId = json.optString("orderDocId")
                            val rzpOrderId = json.optString("razorpayOrderId")
                            val keyToUse = json.optString("keyId").ifBlank { cleanKey }
                            val payable = json.optInt("finalPayableAmount", breakdown.totalPayable).coerceAtLeast(1)
                            pendingAttempt = PendingChannelReviewAttempt(
                                orderDocId = orderDocId,
                                razorpayOrderId = rzpOrderId,
                                plan = plan,
                                primaryPhone = primaryPhone,
                                backupPhone = backupPhone,
                                socials = socials,
                                niche = niche,
                                goal = goal,
                                caseStudyAllowed = caseStudyAllowed,
                                basePrice = json.optDouble("basePrice", breakdown.basePrice.toDouble()),
                                promoCode = json.optString("promoCode", promoCode),
                                promoDiscount = json.optDouble("promoDiscountAmount", promoDiscount.toDouble()),
                                gstEnabled = json.optBoolean("gstEnabled", breakdown.gstEnabled),
                                gstPercent = json.optDouble("gstPercent", breakdown.gstPercent),
                                gstAmount = json.optDouble("gstAmount", breakdown.gstAmount.toDouble()),
                                gstOffLabel = if (breakdown.gstEnabled) "" else breakdown.gstOffLabel,
                                totalPayable = payable.toDouble(),
                                serverCreated = true
                            )
                            val launchRes = RazorpayCheckoutBridge.launchSubscriptionCheckout(
                                activity = hostActivity,
                                razorpayKeyId = keyToUse,
                                subscriptionId = orderDocId,
                                paymentRecordDocId = orderDocId,
                                planId = plan.id,
                                planName = plan.title,
                                baseAmountInr = breakdown.basePrice,
                                gstAmountInr = breakdown.gstAmount,
                                totalAmountInr = payable,
                                userEmail = userProfile?.email.orEmpty(),
                                userName = userProfile?.fullName.orEmpty(),
                                isQueuedPurchase = false,
                                razorpayOrderId = rzpOrderId,
                                checkoutKind = "channel_review"
                            )
                            launchRes.onFailure { err ->
                                pendingAttempt = null
                                onToast(err.message ?: "Razorpay checkout could not open.")
                            }
                        }.onFailure { err ->
                            onToast(err.message ?: "Could not start payment order.")
                        }
                    } else if (RazorpayCheckoutBridge.isValidKeyId(cleanKey)) {
                        val orderDocId = "cr_${System.currentTimeMillis()}_${uid.take(6)}"
                        val payable = breakdown.totalPayable.coerceAtLeast(1)
                        pendingAttempt = PendingChannelReviewAttempt(
                            orderDocId = orderDocId,
                            razorpayOrderId = "",
                            plan = plan,
                            primaryPhone = primaryPhone,
                            backupPhone = backupPhone,
                            socials = socials,
                            niche = niche,
                            goal = goal,
                            caseStudyAllowed = caseStudyAllowed,
                            basePrice = breakdown.basePrice.toDouble(),
                            promoCode = breakdown.promoCode,
                            promoDiscount = breakdown.promoDiscount.toDouble(),
                            gstEnabled = breakdown.gstEnabled,
                            gstPercent = breakdown.gstPercent,
                            gstAmount = breakdown.gstAmount.toDouble(),
                            gstOffLabel = if (breakdown.gstEnabled) "" else breakdown.gstOffLabel,
                            totalPayable = payable.toDouble(),
                            serverCreated = false
                        )
                        val launchRes = RazorpayCheckoutBridge.launchSubscriptionCheckout(
                            activity = hostActivity,
                            razorpayKeyId = cleanKey,
                            subscriptionId = orderDocId,
                            paymentRecordDocId = orderDocId,
                            planId = plan.id,
                            planName = plan.title,
                            baseAmountInr = breakdown.basePrice,
                            gstAmountInr = breakdown.gstAmount,
                            totalAmountInr = payable,
                            userEmail = userProfile?.email.orEmpty(),
                            userName = userProfile?.fullName.orEmpty(),
                            isQueuedPurchase = false,
                            razorpayOrderId = "",
                            checkoutKind = "channel_review"
                        )
                        launchRes.onFailure { err ->
                            pendingAttempt = null
                            onToast(err.message ?: "Razorpay checkout could not open.")
                        }
                    } else {
                        onToast("Razorpay Key ID is not configured in Admin Panel yet.")
                    }
                }
            }
        )
    }

    // AI + Human Order Support Chat Dialog
    activeChatOrder?.let { order ->
        OrderSupportChatDialog(
            order = order,
            repo = repo,
            backendBaseUrl = backendBaseUrl,
            userName = userProfile?.fullName.orEmpty().ifBlank { "Creator" },
            onDismiss = { chatTargetOrderId = null },
            onToast = onToast
        )
    }

    // Verified 5-Star Customer Review Dialog
    reviewTargetOrder?.let { order ->
        SubmitVerifiedReviewDialog(
            order = order,
            onDismiss = { reviewTargetOrder = null },
            onSubmit = { stars, comment ->
                scope.launch {
                    val res = repo.submitVerifiedReview(order, stars, comment)
                    res.onSuccess {
                        reviewTargetOrder = null
                        onToast("Thank you! Your review is submitted for quick approval.")
                    }.onFailure { err ->
                        onToast(err.message ?: "Could not submit review.")
                    }
                }
            }
        )
    }

    // Refund Request Dialog
    refundTargetOrder?.let { order ->
        RefundRequestDialog(
            order = order,
            onDismiss = { refundTargetOrder = null },
            onSubmit = { method, upi, acc, ifsc, holder, note ->
                scope.launch {
                    val res = repo.submitRefundRequest(order, method, upi, acc, ifsc, holder, note)
                    res.onSuccess {
                        refundTargetOrder = null
                        onToast("Refund request submitted for review.")
                    }.onFailure { err ->
                        onToast(err.message ?: "Could not submit refund request.")
                    }
                }
            }
        )
    }

    // In-App Slide-Up Policy WebView BottomSheet
    activePolicySheet?.let { (policyTitle, policyUrl) ->
        PolicyWebViewBottomSheet(
            title = policyTitle,
            url = policyUrl,
            onDismiss = { activePolicySheet = null }
        )
    }
}

@Composable
private fun VerifiedReviewCard(review: VerifiedReview) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
        modifier = Modifier.width(240.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                repeat(5) { idx ->
                    Icon(
                        imageVector = if (idx < review.rating) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
            Text(
                text = "\"${review.comment}\"",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurface,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${review.userName} • ${review.planTitle}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ChannelReviewOrderTrackerCard(
    order: ChannelReviewOrder,
    refund: RefundRequest?,
    repo: ChannelReviewRepository,
    onJoinMeeting: (String) -> Unit,
    onDownloadInvoice: () -> Unit,
    onOpenSupportChat: () -> Unit,
    onBookAgain: () -> Unit,
    onSubmitReview: () -> Unit,
    onRequestRefund: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val orderDocId = order.id.ifBlank { order.orderId }
    val dailyLogs by remember(orderDocId) { repo.observeOrderDailyLogs(orderDocId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    var dailyLogsExpanded by remember { mutableStateOf(true) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(order.meetingDateTimeMillis, order.deliveryTargetMillis) {
        if (order.meetingDateTimeMillis > 0L || order.deliveryTargetMillis > 0L) {
            while (true) {
                nowMs = System.currentTimeMillis()
                delay(1000L)
            }
        }
    }

    val isRejected = order.status.equals("rejected", ignoreCase = true)
    val isCompleted = order.status.equals("completed", ignoreCase = true)
    val isRefunded = refund?.status == "paid"
    val hideCallAndMeeting = isRejected || isRefunded
    val statusSubtitle = when {
        isRefunded -> "Refunded"
        isRejected -> "Rejected"
        isCompleted -> "Completed"
        order.paymentVerified -> "Verified"
        order.razorpayPaymentId.isNotBlank() -> "Paid (Verifying)"
        else -> "Payment Pending"
    }
    val stepIndex = when (order.status.lowercase()) {
        "contacting_soon" -> 1
        "in_review" -> 2
        "completed" -> 3
        else -> 0
    }

    val pulseAlpha by rememberInfiniteTransition(label = "live_pulse").animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "pulse_alpha"
    )

    SkripzoNeuCard(cornerRadius = 22.dp) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp).animateContentSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(order.planTitle, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = scheme.onSurface)
                    Text(
                        text = "₹${order.finalPayableAmount.toInt()} • $statusSubtitle",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isRejected) scheme.error else if (isCompleted || order.paymentVerified || isRefunded) scheme.primary else scheme.onSurfaceVariant
                    )
                    if (order.promoCode.isNotBlank()) {
                        Text(
                            text = "Promo ${order.promoCode}: -₹${order.promoDiscountAmount.toInt()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.primary
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isRejected) scheme.errorContainer else scheme.primaryContainer
                ) {
                    Text(
                        text = order.status.replace("_", " ").uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isRejected) scheme.error else scheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Estimated Delivery Countdown (Active Orders)
            if (!isCompleted && !isRejected) {
                val etaLabel = if (order.deliveryTargetMillis > nowMs) {
                    val rem = (order.deliveryTargetMillis - nowMs) / 1000L
                    val h = rem / 3600L
                    val m = (rem % 3600L) / 60L
                    "Est. delivery in ${h}h ${m}m"
                } else {
                    "Est. delivery: ${order.deliveryEtaText.ifBlank { "48 hours" }}"
                }
                Text(
                    text = "⏱ $etaLabel",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.primary
                )
            }

            if (!isRejected) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Pending", "Contacting", "In Review", "Completed").forEachIndexed { idx, label ->
                        val active = idx <= stepIndex
                        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (active) scheme.primary else SkripzoNeuTokens.Divider)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(label, style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal), color = if (active) scheme.primary else scheme.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = scheme.errorContainer,
                    border = BorderStroke(1.dp, scheme.error.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.Warning, contentDescription = null, tint = scheme.error, modifier = Modifier.size(18.dp))
                            Text("Order Rejected", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = scheme.error)
                        }
                        Text(order.rejectionReason.ifBlank { "Order rejected by team. Submit a refund request if payment was deducted." }, style = MaterialTheme.typography.bodySmall, color = scheme.onErrorContainer)
                    }
                }
                if (refund == null) {
                    SkripzoNeuButton(
                        onClick = onRequestRefund,
                        isAccent = true,
                        height = 48.dp,
                        cornerRadius = 14.dp,
                        modifier = Modifier.testTag("request_refund_btn_${order.id}")
                    ) {
                        Text("Request Refund", fontWeight = FontWeight.Bold, color = scheme.onPrimary)
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (refund.status == "paid") scheme.primaryContainer else if (refund.status == "rejected") scheme.errorContainer else scheme.background,
                        border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = when (refund.status) {
                                    "paid" -> "Refund Successful ✓"
                                    "rejected" -> "Refund Rejected"
                                    else -> "Refund Request Pending"
                                },
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (refund.status == "paid") scheme.primary else if (refund.status == "rejected") scheme.error else scheme.onSurface
                            )
                            if (refund.utrRefId.isNotBlank()) {
                                Text("UTR / Ref ID: ${refund.utrRefId}", style = MaterialTheme.typography.bodySmall, color = scheme.onSurface)
                            }
                            if (refund.rejectionReason.isNotBlank()) {
                                Text("Reason: ${refund.rejectionReason}", style = MaterialTheme.typography.bodySmall, color = scheme.onErrorContainer)
                            }
                        }
                    }
                }
            }

            if (order.adminNote.isNotBlank()) {
                Surface(shape = RoundedCornerShape(12.dp), color = scheme.background, modifier = Modifier.fillMaxWidth()) {
                    Text("Team Note: ${order.adminNote}", style = MaterialTheme.typography.bodySmall, color = scheme.onSurface, modifier = Modifier.padding(10.dp))
                }
            }

            // Automatically hide Join Meeting & Verified Call Schedule when Rejected or Refunded
            if (!hideCallAndMeeting && order.meetingUrl.isNotBlank()) {
                val diffSec = ((order.meetingDateTimeMillis - nowMs) / 1000L)
                val isLive = order.meetingDateTimeMillis > 0L && diffSec <= 0L
                val countdownText = when {
                    order.meetingDateTimeMillis <= 0L -> "Scheduled Session"
                    isLive -> "Meeting Live Now!"
                    else -> "Starts in %02dh %02dm %02ds".format(diffSec / 3600, (diffSec % 3600) / 60, diffSec % 60)
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = scheme.primaryContainer,
                    border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(modifier = Modifier.size(9.dp).alpha(if (isLive) pulseAlpha else 1f).clip(CircleShape).background(scheme.primary))
                            Text("${order.meetingPlatform.ifBlank { "Live Meeting" }} • $countdownText", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = scheme.primary)
                        }
                        SkripzoNeuButton(onClick = { onJoinMeeting(order.meetingUrl) }, isAccent = true, height = 48.dp, cornerRadius = 12.dp) {
                            Text("Join Meeting", fontWeight = FontWeight.Bold, color = scheme.onPrimary)
                        }
                    }
                }
            }

            // Day-by-Day Work Progress Timeline (Active & Completed Multi-Day Plans)
            if (!isRejected && dailyLogs.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = scheme.background,
                    border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { dailyLogsExpanded = !dailyLogsExpanded }
                            .padding(12.dp)
                            .animateContentSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Daily Work Progress (${dailyLogs.size} updates)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = scheme.primary
                            )
                            Text(
                                text = if (dailyLogsExpanded) "Hide" else "View",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = scheme.onSurfaceVariant
                            )
                        }
                        AnimatedVisibility(visible = dailyLogsExpanded) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                dailyLogs.forEachIndexed { idx, log ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Box(
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(scheme.primary),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = "✓",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                                    color = scheme.onPrimary
                                                )
                                            }
                                            if (idx < dailyLogs.lastIndex) {
                                                Box(
                                                    modifier = Modifier
                                                        .width(2.dp)
                                                        .height(22.dp)
                                                        .background(scheme.primary.copy(alpha = 0.35f))
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = log.dayTitle.ifBlank { "Day ${log.dayNumber}" },
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = scheme.onSurface
                                            )
                                            if (log.notes.isNotBlank()) {
                                                Text(
                                                    text = log.notes,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = scheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!hideCallAndMeeting && (order.officialCallerNumber.isNotBlank() || order.scheduledCallTime.isNotBlank())) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = scheme.background,
                    border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.Call, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                            Text("Verified Call Schedule", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = scheme.onSurface)
                        }
                        if (order.scheduledCallTime.isNotBlank()) Text("Time: ${order.scheduledCallTime}", style = MaterialTheme.typography.bodySmall, color = scheme.onSurface)
                        if (order.officialCallerNumber.isNotBlank()) Text("Official Caller: ${order.officialCallerNumber}", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = scheme.primary)
                        Text("Only answer calls from the verified number above. Never share OTPs or passwords.", style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
                    }
                }
            }

            if (order.completionMessage.isNotBlank() || order.reportUrl.isNotBlank()) {
                Surface(shape = RoundedCornerShape(12.dp), color = scheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (order.completionMessage.isNotBlank()) Text(order.completionMessage, style = MaterialTheme.typography.bodySmall, color = scheme.onSurface)
                        if (order.reportUrl.startsWith("https://")) {
                            SkripzoNeuButton(onClick = { onJoinMeeting(order.reportUrl) }, isAccent = true, height = 44.dp, cornerRadius = 12.dp) {
                                Text("Open Review Report", fontWeight = FontWeight.Bold, color = scheme.onPrimary)
                            }
                        }
                    }
                }
            }

            // Action Buttons: Support Chat + PDF Invoice
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SkripzoNeuButton(
                    onClick = onOpenSupportChat,
                    height = 46.dp,
                    cornerRadius = 12.dp,
                    modifier = Modifier.weight(1f).testTag("open_order_chat_${order.id}")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.SupportAgent, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (order.chatUnreadForUser) "Support Chat • New" else "Support Chat",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = scheme.primary,
                            maxLines = 1
                        )
                    }
                }
                if (order.paymentVerified) {
                    SkripzoNeuButton(
                        onClick = onDownloadInvoice,
                        height = 46.dp,
                        cornerRadius = 12.dp,
                        modifier = Modifier.weight(1f).testTag("download_invoice_${order.id}")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.CloudDownload, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                            Text("Invoice (PDF)", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = scheme.primary, maxLines = 1)
                        }
                    }
                }
            }

            // Completed Order extras: 1-tap Book Again / Upgrade + 5-star review
            if (isCompleted) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SkripzoNeuButton(
                        onClick = onBookAgain,
                        isAccent = true,
                        height = 46.dp,
                        cornerRadius = 12.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Book Again / Upgrade", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = scheme.onPrimary, maxLines = 1)
                    }
                    if (!order.hasSubmittedReview) {
                        SkripzoNeuButton(
                            onClick = onSubmitReview,
                            height = 46.dp,
                            cornerRadius = 12.dp,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Rate 5★ Review", style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = scheme.primary, maxLines = 1)
                        }
                    }
                }
            }

            Text(
                text = "For screenshots, email support@minesaf.in with ID: ${order.orderId.ifBlank { order.id }}",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ChannelReviewIntakeDialog(
    plan: ChannelReviewPlan,
    taxConfig: ChannelReviewTaxConfig,
    userProfile: UserProfile?,
    uid: String,
    activePromos: List<PromoCode>,
    promoManager: PromoCodeManager,
    onOpenTerms: () -> Unit,
    onDismiss: () -> Unit,
    onPayWithRazorpay: (
        primaryPhone: String,
        backupPhone: String,
        socialLinks: List<SocialProfileLink>,
        niche: String,
        goal: String,
        caseStudyAllowed: Boolean,
        promoCode: String,
        promoDiscount: Int
    ) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()

    var promoInput by remember { mutableStateOf("") }
    var appliedPromoCode by remember { mutableStateOf("") }
    var appliedPromoDiscount by remember { mutableIntStateOf(0) }
    var promoStatusMsg by remember { mutableStateOf("") }
    var promoIsError by remember { mutableStateOf(false) }

    val breakdown = remember(plan, taxConfig, appliedPromoDiscount, appliedPromoCode) {
        ChannelReviewGstCalculator.calculate(
            basePrice = plan.basePrice,
            taxConfig = taxConfig,
            promoDiscountAmount = appliedPromoDiscount,
            appliedPromoCode = appliedPromoCode
        )
    }

    val applyPromo: (String) -> Unit = { codeToTry ->
        scope.launch {
            val res = promoManager.validateCode(
                rawCode = codeToTry,
                uid = uid,
                scope = PromoCodeEvaluator.SCOPE_CHANNEL_REVIEWS,
                orderBaseAmountInr = plan.basePrice.toInt()
            )
            when (res) {
                is PromoValidationResult.Valid -> {
                    appliedPromoCode = res.promo.code
                    appliedPromoDiscount = res.discountAmountInr
                    promoInput = res.promo.code
                    promoIsError = false
                    promoStatusMsg = "${res.promo.code} applied! You save ₹${res.discountAmountInr}."
                }
                is PromoValidationResult.Invalid -> {
                    appliedPromoCode = ""
                    appliedPromoDiscount = 0
                    promoIsError = true
                    promoStatusMsg = res.reason
                }
            }
        }
    }

    val livePromos = remember(activePromos) { activePromos.filter { it.visibility == "show_live" } }

    var primaryPhone by remember { mutableStateOf(userProfile?.primaryPhone.orEmpty()) }
    var backupPhone by remember { mutableStateOf(userProfile?.backupPhone.orEmpty()) }
    var niche by remember { mutableStateOf("") }
    var mainGoal by remember { mutableStateOf("") }
    var ytHandle by remember { mutableStateOf(userProfile?.youtubeHandle.orEmpty()) }
    var ytUrl by remember { mutableStateOf("") }
    var igUrl by remember { mutableStateOf("") }
    var fbUrl by remember { mutableStateOf("") }
    var termsAccepted by remember { mutableStateOf(false) }
    var caseStudyAllowed by remember { mutableStateOf(false) }
    var isLaunching by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = scheme.surface,
            border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Book ${plan.title}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = scheme.onSurface)
                    IconButton(onClick = onDismiss) { Icon(Icons.Outlined.Close, contentDescription = "Close", tint = scheme.onSurfaceVariant) }
                }

                // Live Promo Code Pills (show_live)
                if (livePromos.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(livePromos, key = { it.code }) { p ->
                            val selected = appliedPromoCode == p.code
                            val label = if (p.discountType == "flat") "${p.code} • ₹${p.discountValue.toInt()} OFF" else "${p.code} • ${p.discountValue.toInt()}% OFF"
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) scheme.primary else scheme.primaryContainer,
                                border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.45f)),
                                modifier = Modifier.clickable { applyPromo(p.code) }
                            ) {
                                Text(label, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = if (selected) scheme.onPrimary else scheme.primary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }
                }

                // Manual Promo Entry
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = promoInput,
                        onValueChange = { promoInput = it.uppercase().take(32) },
                        placeholder = { Text("Promo code", fontSize = 13.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).testTag("review_promo_input")
                    )
                    SkripzoNeuButton(
                        onClick = { applyPromo(promoInput) },
                        enabled = promoInput.isNotBlank(),
                        height = 48.dp,
                        cornerRadius = 12.dp,
                        modifier = Modifier.width(82.dp).testTag("review_promo_apply_btn")
                    ) {
                        Text("Apply", fontWeight = FontWeight.Bold, color = scheme.primary)
                    }
                }
                if (promoStatusMsg.isNotBlank()) {
                    Text(promoStatusMsg, style = MaterialTheme.typography.labelSmall, color = if (promoIsError) scheme.error else scheme.primary)
                }

                // Live Checkout Price Breakdown
                Surface(shape = RoundedCornerShape(14.dp), color = scheme.primaryContainer, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Base Plan Price", style = MaterialTheme.typography.bodySmall, color = scheme.onSurface)
                            Text("₹${breakdown.basePrice}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = scheme.onSurface)
                        }
                        if (breakdown.promoDiscount > 0) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Promo Discount (${breakdown.promoCode})", style = MaterialTheme.typography.bodySmall, color = scheme.primary)
                                Text("-₹${breakdown.promoDiscount}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = scheme.primary)
                            }
                        }
                        if (breakdown.gstEnabled) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("GST (${breakdown.gstPercent.toInt()}%)", style = MaterialTheme.typography.bodySmall, color = scheme.onSurface)
                                Text("₹${breakdown.gstAmount}", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold), color = scheme.onSurface)
                            }
                        } else {
                            Text("🎁 ${breakdown.gstOffLabel}", style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = scheme.primary)
                        }
                        HorizontalDivider(color = scheme.primary.copy(alpha = 0.25f))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Final Payable Amount", style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = scheme.primary)
                            Text("₹${breakdown.totalPayable}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold), color = scheme.primary)
                        }
                    }
                }

                OutlinedTextField(value = userProfile?.email.orEmpty(), onValueChange = {}, readOnly = true, enabled = false, label = { Text("Account Email (Locked)") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().testTag("review_locked_email_field"))
                OutlinedTextField(value = primaryPhone, onValueChange = { primaryPhone = it.filter { ch -> ch.isDigit() || ch == '+' }.take(16) }, label = { Text("Primary Phone / WhatsApp *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().testTag("review_primary_phone_input"))
                OutlinedTextField(value = backupPhone, onValueChange = { backupPhone = it.filter { ch -> ch.isDigit() || ch == '+' }.take(16) }, label = { Text("Alternate / Backup Phone (Optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = ytHandle, onValueChange = { ytHandle = it.take(80) }, label = { Text("YouTube Handle / Name") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = ytUrl, onValueChange = { ytUrl = it.take(240) }, label = { Text("YouTube Channel Link") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = igUrl, onValueChange = { igUrl = it.take(240) }, label = { Text("Instagram Link (Optional)") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = fbUrl, onValueChange = { fbUrl = it.take(240) }, label = { Text("Facebook Page Link (Optional)") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = niche, onValueChange = { niche = it.take(80) }, label = { Text("Channel Niche (e.g. Tech, Gaming)") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = mainGoal, onValueChange = { mainGoal = it.take(600) }, label = { Text("Main Goal / Problem") }, minLines = 2, maxLines = 4, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = termsAccepted, onCheckedChange = { termsAccepted = it }, colors = CheckboxDefaults.colors(checkedColor = scheme.primary))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("I accept the ", style = MaterialTheme.typography.bodySmall, color = scheme.onSurface)
                        Text(
                            text = "Terms & Conditions *",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Bold,
                                textDecoration = TextDecoration.Underline
                            ),
                            color = scheme.primary,
                            modifier = Modifier
                                .clickable(role = Role.Button, onClick = onOpenTerms)
                                .testTag("checkout_terms_link")
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = caseStudyAllowed, onCheckedChange = { caseStudyAllowed = it }, colors = CheckboxDefaults.colors(checkedColor = scheme.primary))
                    Text("Allow anonymized case study feature (optional)", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }

                val canSubmit = !isLaunching && termsAccepted && primaryPhone.filter { it.isDigit() }.length >= 10
                SkripzoNeuButton(
                    onClick = {
                        isLaunching = true
                        val socials = buildList {
                            if (ytHandle.isNotBlank() || ytUrl.isNotBlank()) add(SocialProfileLink("YouTube", ytHandle, ytUrl))
                            if (igUrl.isNotBlank()) add(SocialProfileLink("Instagram", "", igUrl))
                            if (fbUrl.isNotBlank()) add(SocialProfileLink("Facebook", "", fbUrl))
                        }
                        onPayWithRazorpay(primaryPhone, backupPhone, socials, niche, mainGoal, caseStudyAllowed, appliedPromoCode, appliedPromoDiscount)
                        isLaunching = false
                    },
                    enabled = canSubmit,
                    isAccent = true,
                    height = 50.dp,
                    cornerRadius = 14.dp,
                    modifier = Modifier.testTag("submit_review_order_btn")
                ) {
                    Text("Pay ₹${breakdown.totalPayable} via Razorpay", fontWeight = FontWeight.Bold, color = scheme.onPrimary)
                }
            }
        }
    }
}

@Composable
private fun SubmitVerifiedReviewDialog(
    order: ChannelReviewOrder,
    onDismiss: () -> Unit,
    onSubmit: (stars: Int, comment: String) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    var stars by remember { mutableIntStateOf(5) }
    var comment by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = scheme.surface,
            border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Rate Your ${order.planTitle}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = scheme.onSurface)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    (1..5).forEach { n ->
                        IconButton(onClick = { stars = n }) {
                            Icon(
                                imageVector = if (n <= stars) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                contentDescription = "$n stars",
                                tint = scheme.primary,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it.take(400) },
                    label = { Text("Share your feedback (min 3 chars)") },
                    minLines = 3,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SkripzoNeuButton(onClick = onDismiss, height = 48.dp, cornerRadius = 14.dp, modifier = Modifier.weight(1f)) {
                        Text("Cancel", color = scheme.onSurface)
                    }
                    SkripzoNeuButton(
                        onClick = { onSubmit(stars, comment) },
                        enabled = comment.trim().length >= 3,
                        isAccent = true,
                        height = 48.dp,
                        cornerRadius = 14.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Submit", fontWeight = FontWeight.Bold, color = scheme.onPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun RefundRequestDialog(
    order: ChannelReviewOrder,
    onDismiss: () -> Unit,
    onSubmit: (method: String, upiId: String, accNo: String, ifsc: String, holder: String, note: String) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    var method by remember { mutableStateOf("upi") }
    var upiId by remember { mutableStateOf("") }
    var accNo by remember { mutableStateOf("") }
    var ifsc by remember { mutableStateOf("") }
    var holder by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }

    val valid = if (method == "upi") {
        upiId.contains("@") && upiId.length >= 5
    } else {
        accNo.length >= 6 && ifsc.length >= 8 && holder.length >= 2
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = scheme.surface,
            border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Request Refund (₹${order.finalPayableAmount.toInt()})", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = scheme.onSurface)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("upi" to "UPI ID", "bank" to "Bank + IFSC").forEach { (key, label) ->
                        val selected = method == key
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) scheme.primary else scheme.background,
                            border = BorderStroke(1.dp, if (selected) scheme.primary else SkripzoNeuTokens.Divider),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).clickable { method = key }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(label, style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold), color = if (selected) scheme.onPrimary else scheme.onSurface)
                            }
                        }
                    }
                }
                if (method == "upi") {
                    OutlinedTextField(value = upiId, onValueChange = { upiId = it.take(100) }, label = { Text("UPI ID (e.g. name@upi)") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                } else {
                    OutlinedTextField(value = holder, onValueChange = { holder = it.take(80) }, label = { Text("Account Holder Name") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = accNo, onValueChange = { accNo = it.take(32) }, label = { Text("Bank Account Number") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = ifsc, onValueChange = { ifsc = it.uppercase().take(16) }, label = { Text("IFSC Code") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                }
                OutlinedTextField(value = note, onValueChange = { note = it.take(300) }, label = { Text("Optional Note") }, maxLines = 2, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SkripzoNeuButton(onClick = onDismiss, height = 48.dp, cornerRadius = 14.dp, modifier = Modifier.weight(1f)) {
                        Text("Cancel", color = scheme.onSurface)
                    }
                    SkripzoNeuButton(
                        onClick = { onSubmit(method, upiId, accNo, ifsc, holder, note) },
                        enabled = valid,
                        isAccent = true,
                        height = 48.dp,
                        cornerRadius = 14.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Submit", fontWeight = FontWeight.Bold, color = scheme.onPrimary)
                    }
                }
            }
        }
    }
}

private fun Context.findHostActivity(): Activity? {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}
