package com.example.ui.plans

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.SubscriptionPlanConfig
import com.example.data.model.UserProfile
import com.example.data.model.defaultSubscriptionPlans
import com.example.ui.components.NeuSegmentItem
import com.example.ui.components.SKRIPZO_FLOATING_NAV_SCROLL_CLEARANCE
import com.example.ui.components.SkripzoLightSystemBarsEffect
import com.example.ui.components.SkripzoNeuButton
import com.example.ui.components.SkripzoNeuCanvasBackground
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuSegmentedBar
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.skripzoNeuShadow
import com.example.ui.theme.rememberSkripzoReducedMotion
import com.example.viewmodel.MinesafMainViewModel

private const val TAB_PLANS = "plans"
private const val TAB_REFER = "refer"
private const val TAB_HISTORY = "history"

@Composable
fun PlansScreen(
    viewModel: MinesafMainViewModel,
    onOpenPendingReport: () -> Unit,
    initialReferralCode: String = "",
    onConsumeInitialReferralCode: () -> Unit = {}
) {
    SkripzoLightSystemBarsEffect()

    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val reducedMotion = rememberSkripzoReducedMotion()

    val profile by viewModel.userProfile.collectAsStateWithLifecycle()
    val plansConfig by viewModel.plansConfig.collectAsStateWithLifecycle()
    val studioControls by viewModel.studioControls.collectAsStateWithLifecycle()
    val referralConfig by viewModel.referralConfig.collectAsStateWithLifecycle()
    val referralRewards by viewModel.referralRewards.collectAsStateWithLifecycle()
    val withdrawalRequests by viewModel.withdrawalRequests.collectAsStateWithLifecycle()
    val referralSummary by viewModel.referralWalletSummary.collectAsStateWithLifecycle()
    val visiblePaymentRecords by viewModel.visiblePaymentRecords.collectAsStateWithLifecycle()
    val isProcessing by viewModel.isProcessingCommerce.collectAsStateWithLifecycle()
    val lastReceipt by viewModel.lastPaymentReceipt.collectAsStateWithLifecycle()
    val isAdFree by viewModel.isAdFreeUser.collectAsStateWithLifecycle()
    val pendingReportSubmitError by viewModel.pendingReportSubmitError.collectAsStateWithLifecycle()

    var activeTab by rememberSaveable { mutableStateOf(TAB_PLANS) }
    var selectedPlanId by rememberSaveable { mutableStateOf("plan_3m") }
    var checkoutPlan by remember { mutableStateOf<SubscriptionPlanConfig?>(null) }
    var prefilledReferralCode by rememberSaveable { mutableStateOf("") }

    androidx.compose.runtime.LaunchedEffect(initialReferralCode) {
        val clean = initialReferralCode.trim()
        if (clean.isNotBlank()) {
            prefilledReferralCode = clean
            activeTab = TAB_REFER
            onConsumeInitialReferralCode()
        }
    }

    var showReportSheet by remember { mutableStateOf(false) }
    var reportInitialPlanId by remember { mutableStateOf("") }
    var reportInitialPaymentRef by remember { mutableStateOf("") }
    var reportInitialSubId by remember { mutableStateOf("") }

    val effectiveGst = plansConfig.effectiveGstPercent
    val gstEnabled = plansConfig.gstEnabled && effectiveGst > 0
    val gstOffLabel = plansConfig.effectiveGstOffLabel
    val enabledPlans = remember(plansConfig.plans, effectiveGst) {
        val list = plansConfig.plans.filter { it.enabled }
        if (list.isNotEmpty()) list else defaultSubscriptionPlans(effectiveGst)
    }

    LaunchedEffect(enabledPlans) {
        if (enabledPlans.none { it.id == selectedPlanId }) {
            selectedPlanId = (enabledPlans.firstOrNull { it.id == "plan_3m" } ?: enabledPlans.first()).id
        }
    }

    LaunchedEffect(studioControls.referralSectionEnabled) {
        if (!studioControls.referralSectionEnabled && activeTab == TAB_REFER) {
            activeTab = TAB_PLANS
        }
    }

    // Dismiss silent user-cancelled checkout receipts cleanly so no stray alert appears
    LaunchedEffect(lastReceipt) {
        val r = lastReceipt
        if (r != null && !r.success && r.cancelled) {
            viewModel.dismissPaymentReceipt()
        }
    }

    val selectedPlan = enabledPlans.firstOrNull { it.id == selectedPlanId } ?: enabledPlans.first()
    val hasReachedMaxPlans = profile?.hasReachedMaxPlanLimit() == true

    val segments = remember(studioControls.referralSectionEnabled) {
        buildList {
            add(NeuSegmentItem(TAB_PLANS, "Plans", "plans_tab_plans"))
            if (studioControls.referralSectionEnabled) {
                add(NeuSegmentItem(TAB_REFER, "Refer & Earn", "plans_tab_refer"))
            }
            add(NeuSegmentItem(TAB_HISTORY, "History", "plans_tab_history"))
        }
    }

    SkripzoNeuCanvasBackground(glowCenterYFraction = 0.14f) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 20.dp)
        ) {
            Spacer(Modifier.height(10.dp))

            // 1. Clean Top Header: "Plans" left | circular "?" Help button right (zero clutter)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Plans",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp
                    ),
                    color = scheme.onSurface,
                    modifier = Modifier.testTag("plans_screen_title")
                )

                // Circular raised "?" Help button (>=48dp touch target)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .semantics {
                            contentDescription = "Payment Help & Report Issue"
                        }
                        .clickable(
                            role = Role.Button,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            reportInitialPlanId = selectedPlan.id
                            reportInitialPaymentRef = ""
                            reportInitialSubId = ""
                            viewModel.clearPendingSubscriptionReportDialogState()
                            showReportSheet = true
                        }
                        .testTag("plans_help_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .skripzoNeuShadow(
                                cornerRadius = 19.dp,
                                darkBlurPx = 12f,
                                darkOffsetXPx = 2f,
                                darkOffsetYPx = 4f,
                                darkAlpha = 0.34f,
                                shadowColor = SkripzoNeuTokens.ShadowDark,
                                highlightColor = SkripzoNeuTokens.HighlightLight
                            )
                            .clip(CircleShape)
                            .background(scheme.surface)
                            .border(1.dp, SkripzoNeuTokens.Divider, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "?",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = scheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // 2. Segmented Tabs: Plans | Refer & Earn | History
            SkripzoNeuSegmentedBar(
                items = segments,
                selectedKey = activeTab,
                onSelect = { activeTab = it },
                reducedMotion = reducedMotion
            )

            Spacer(Modifier.height(14.dp))

            // 3. Scrollable Tab Body with full clearance above floating bottom nav
            AnimatedContent(
                targetState = activeTab,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        fadeIn(tween(170)) togetherWith fadeOut(tween(120))
                    }
                },
                label = "plans_tab_switch",
                modifier = Modifier.weight(1f)
            ) { tab ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(bottom = maxOf(110.dp, SKRIPZO_FLOATING_NAV_SCROLL_CLEARANCE)),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (tab) {
                        TAB_REFER -> {
                            PlansReferTab(
                                profile = profile,
                                referralConfig = referralConfig,
                                summary = referralSummary,
                                rewards = referralRewards,
                                withdrawals = withdrawalRequests,
                                isProcessing = isProcessing,
                                prefilledReferralCode = prefilledReferralCode,
                                onApplyReferralCode = { code ->
                                    viewModel.claimReferralCodeManually(code)
                                },
                                onSubmitWithdrawal = { type, amount, brand, upi, acc, ifsc, holder ->
                                    viewModel.submitWithdrawalRequest(
                                        type = type,
                                        amountInr = amount,
                                        voucherBrand = brand,
                                        upiId = upi,
                                        bankAccountNumber = acc,
                                        ifscCode = ifsc,
                                        accountHolderName = holder
                                    )
                                },
                                onToast = { viewModel.showToast(it) }
                            )
                        }

                        TAB_HISTORY -> {
                            PlansHistoryTab(
                                profile = profile,
                                paymentRecords = visiblePaymentRecords,
                                rewards = referralRewards,
                                withdrawals = withdrawalRequests,
                                commissionPercent = referralConfig.effectiveCommissionPercent,
                                onClearSubscriptions = { viewModel.clearPaymentHistory() },
                                onOpenReportSheet = {
                                    reportInitialPlanId = selectedPlan.id
                                    reportInitialPaymentRef = ""
                                    reportInitialSubId = ""
                                    viewModel.clearPendingSubscriptionReportDialogState()
                                    showReportSheet = true
                                },
                                onToast = { viewModel.showToast(it) }
                            )
                        }

                        else -> {
                            PlansMainTabContent(
                                profile = profile,
                                isAdFree = isAdFree,
                                hasReachedMaxPlans = hasReachedMaxPlans,
                                plans = enabledPlans,
                                selectedPlan = selectedPlan,
                                gstEnabled = gstEnabled,
                                effectiveGst = effectiveGst,
                                gstOffLabel = gstOffLabel,
                                reducedMotion = reducedMotion,
                                onSelectPlan = { selectedPlanId = it.id },
                                onContinueToPayment = {
                                    if (hasReachedMaxPlans) {
                                        viewModel.showToast("Max 2 plans active (1 Active + 1 Backup).")
                                    } else {
                                        checkoutPlan = selectedPlan
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Secure Checkout Bottom Sheet with Promo Code + Dynamic GST / GST-OFF Gift Engine
    checkoutPlan?.let { planToBuy ->
        PlansSecureCheckoutSheet(
            plan = planToBuy,
            gstEnabled = gstEnabled,
            gstPercent = effectiveGst,
            gstOffLabel = gstOffLabel,
            uid = profile?.userId.orEmpty().ifBlank { profile?.id.orEmpty() },
            isProcessing = isProcessing,
            onPay = { promoCode, promoDiscountInr ->
                val hostActivity = context.findHostActivity()
                if (hostActivity == null) {
                    viewModel.showToast("Unable to open checkout. Please restart the app and try again.")
                    return@PlansSecureCheckoutSheet
                }
                checkoutPlan = null
                viewModel.launchPlanCheckout(hostActivity, planToBuy, promoCode, promoDiscountInr)
            },
            onDismiss = { checkoutPlan = null }
        )
    }

    // Payment Success / Activation Delay Modals with PDF + PNG Invoice downloads
    val receipt = lastReceipt
    if (receipt != null) {
        if (receipt.success) {
            val matchedPlan = enabledPlans.firstOrNull { it.id == receipt.planId }
            val fallbackExpiry = System.currentTimeMillis() + ((matchedPlan?.durationDays ?: 90) * 86_400_000L)
            val validUntilMs = if (!receipt.queued) {
                profile?.planExpiresAt?.toDate()?.time?.takeIf { it > 0L } ?: fallbackExpiry
            } else {
                profile?.queuedPlans?.lastOrNull()?.let { queuedEntry ->
                    val activeEnd = profile?.planExpiresAt?.toDate()?.time ?: System.currentTimeMillis()
                    activeEnd + (queuedEntry.durationDays * 86_400_000L)
                } ?: fallbackExpiry
            }
            PlansPaymentSuccessDialog(
                receipt = receipt,
                profile = profile,
                validUntilMillis = validUntilMs,
                onStartCreating = { viewModel.dismissPaymentReceipt() },
                onViewHistory = {
                    viewModel.dismissPaymentReceipt()
                    activeTab = TAB_HISTORY
                },
                onToast = { viewModel.showToast(it) },
                onDismiss = { viewModel.dismissPaymentReceipt() }
            )
        } else if (!receipt.cancelled && receipt.paymentId.isNotBlank()) {
            PlansActivationDelayDialog(
                receipt = receipt,
                isRetrying = isProcessing,
                onRetryActivation = { viewModel.retryPendingActivation(receipt) },
                onReportIssue = {
                    reportInitialPlanId = receipt.planId
                    reportInitialPaymentRef = receipt.paymentId
                    reportInitialSubId = receipt.subscriptionId
                    viewModel.dismissPaymentReceipt()
                    viewModel.clearPendingSubscriptionReportDialogState()
                    showReportSheet = true
                },
                onDismiss = { viewModel.dismissPaymentReceipt() }
            )
        }
    }

    // Report Payment Issue Bottom Sheet
    if (showReportSheet) {
        PlansReportIssueSheet(
            plans = enabledPlans,
            gstPercent = effectiveGst,
            initialPlanId = reportInitialPlanId,
            initialPaymentRef = reportInitialPaymentRef,
            initialSubscriptionId = reportInitialSubId,
            isSubmitting = isProcessing,
            submitError = pendingReportSubmitError,
            onSubmit = { plan, amountPaid, ref, whatsapp, note, subId, statusKey ->
                viewModel.submitPendingSubscriptionReport(
                    plan = plan,
                    amountPaidInr = amountPaid,
                    paymentReference = ref,
                    whatsappNumber = whatsapp,
                    issueNote = note,
                    subscriptionId = subId,
                    paymentStatus = statusKey,
                    onSuccess = {
                        showReportSheet = false
                        viewModel.clearPendingSubscriptionReportDialogState()
                    }
                )
            },
            onDismiss = {
                showReportSheet = false
                viewModel.clearPendingSubscriptionReportDialogState()
            }
        )
    }
}

@Composable
private fun PlansMainTabContent(
    profile: UserProfile?,
    isAdFree: Boolean,
    hasReachedMaxPlans: Boolean,
    plans: List<SubscriptionPlanConfig>,
    selectedPlan: SubscriptionPlanConfig,
    gstEnabled: Boolean,
    effectiveGst: Int,
    gstOffLabel: String,
    reducedMotion: Boolean,
    onSelectPlan: (SubscriptionPlanConfig) -> Unit,
    onContinueToPayment: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val bannerText = if (!gstEnabled) {
        gstOffLabel.ifBlank { "GST FREE — Special Gift From SKRIPZO!" }
    } else if (isAdFree) {
        val activeName = profile?.planName?.ifBlank { "Ad-Free Pro" } ?: "Ad-Free Pro"
        "Active: $activeName • 100% Ad-Free Studio"
    } else {
        "100% Ad-Free Studio • Full-Screen Tools • Extra AI Credits"
    }

    // 1. Compact GST / Offer Banner Pill (Matching Pro Channel Review)
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = scheme.primaryContainer,
        border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.40f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("plans_offer_banner_pill")
    ) {
        Text(
            text = bannerText,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 12.5.sp
            ),
            color = scheme.primary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }

    // 2. Sleek Single-Row Horizontal Plan Pills ("Choose Your Plan")
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Choose Your Plan",
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp
            ),
            color = scheme.onSurface
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("plans_horizontal_selector")
        ) {
            items(plans, key = { it.id }) { plan ->
                val isSelected = plan.id == selectedPlan.id
                val pillName = shortPlanPillLabel(plan)
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isSelected) scheme.primary else scheme.surface,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isSelected) scheme.primary else SkripzoNeuTokens.Divider
                    ),
                    shadowElevation = if (isSelected) 3.dp else 0.dp,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { selected = isSelected }
                        .clickable(role = Role.Tab) { onSelectPlan(plan) }
                        .testTag("plan_card_${plan.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = pillName,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (isSelected) scheme.onPrimary else scheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = "₹${plan.priceInr}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (isSelected) scheme.onPrimary.copy(alpha = 0.88f) else scheme.primary,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // 3. Single Focused Plan Details Card (Exact Pro Channel Review split layout)
        AnimatedContent(
            targetState = selectedPlan,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    fadeIn(tween(200)) togetherWith fadeOut(tween(140))
                }
            },
            label = "selected_plan_detail"
        ) { plan ->
            val creditsCount = plan.effectiveAiCredits
            val speedLabel = plan.processingTier.ifBlank { "Priority Speed" }

            SkripzoNeuCard(
                cornerRadius = 24.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("plan_details_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                        .animateContentSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Top Row (Left: Title, Validity, AI Credits Pill | Right: Price + GST Pill)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = plan.name,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 20.sp
                                ),
                                color = scheme.onSurface
                            )
                            Text(
                                text = "Valid for ${plan.durationDays} days • Instant Activation",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = scheme.primary
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = scheme.primaryContainer.copy(alpha = 0.65f)
                            ) {
                                Text(
                                    text = "$creditsCount AI Credits • $speedLabel",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = scheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "₹${plan.priceInr}",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = scheme.primary
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (gstEnabled) scheme.surfaceVariant else scheme.primaryContainer
                            ) {
                                Text(
                                    text = if (gstEnabled) "+ $effectiveGst% GST" else "GST Free",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.5.sp
                                    ),
                                    color = if (gstEnabled) scheme.onSurfaceVariant else scheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = SkripzoNeuTokens.Divider)

                    // Benefits & What You Get Section
                    Text(
                        text = "Benefits & What You Get",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onSurface
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        plan.effectiveFeatures.forEach { feature ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CheckCircle,
                                    contentDescription = null,
                                    tint = scheme.primary,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .padding(top = 2.dp)
                                )
                                Text(
                                    text = feature,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 13.5.sp,
                                        lineHeight = 19.sp
                                    ),
                                    color = scheme.onSurface
                                )
                            }
                        }
                    }

                    // Primary CTA cleanly inside the card
                    if (hasReachedMaxPlans) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = scheme.surfaceVariant,
                            border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .clickable(role = Role.Button, onClick = onContinueToPayment)
                                .testTag("plans_max_limit_btn")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            ) {
                                PlansLockIcon(
                                    color = scheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.size(8.dp))
                                Text(
                                    text = "Max 2 Plans Active (1 Active + 1 Backup)",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = scheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    } else {
                        SkripzoNeuButton(
                            onClick = onContinueToPayment,
                            isAccent = true,
                            height = 50.dp,
                            cornerRadius = 14.dp,
                            reducedMotion = reducedMotion,
                            modifier = Modifier.testTag("plans_continue_pay_btn")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Continue to Checkout",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = scheme.onPrimary
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = scheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 4. Compact Free vs Paid Comparison Strip
    SkripzoNeuCard(
        cornerRadius = 20.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("plans_comparison_strip")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Compare",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onSurface,
                    modifier = Modifier.weight(1.2f)
                )
                Text(
                    text = "Free",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Pro",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = scheme.primary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(color = SkripzoNeuTokens.Divider)
            PlanCompareRow("Ads", "With Ads", "100% Ad-Free")
            PlanCompareRow("AI Credits", "3 / day", "${selectedPlan.effectiveAiCredits} Credits")
            PlanCompareRow("Speed", "Standard", selectedPlan.processingTier.ifBlank { "Priority" })
        }
    }
}

private fun shortPlanPillLabel(plan: SubscriptionPlanConfig): String = when {
    plan.id == "plan_starter" || plan.name.contains("Starter", ignoreCase = true) -> "Starter"
    else -> shortDurationLabel(plan)
}

@Composable
private fun PlanCompareRow(label: String, freeValue: String, paidValue: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
            color = scheme.onSurface,
            modifier = Modifier.weight(1.2f)
        )
        Text(
            text = freeValue,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
            color = scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = paidValue,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
            color = scheme.primary,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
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
