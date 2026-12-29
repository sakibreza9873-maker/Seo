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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.BillingVerificationManager
import com.example.core.SupportSettingsManager
import kotlinx.coroutines.launch
import com.example.data.model.SubscriptionPlanConfig
import com.example.data.model.UserProfile
import com.example.ui.components.NeuSegmentItem
import com.example.ui.components.SKRIPZO_FLOATING_NAV_SCROLL_CLEARANCE
import com.example.ui.components.SkripzoLightSystemBarsEffect
import com.example.ui.components.SkripzoNeuButton
import com.example.ui.components.SkripzoNeuCanvasBackground
import com.example.ui.components.SkripzoNeuCard
import com.example.ui.components.SkripzoNeuSegmentedBar
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.SkripzoSecureWindowEffect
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
    SkripzoSecureWindowEffect(enabled = true)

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
    val liveSupportEmail by SupportSettingsManager.supportEmail.collectAsStateWithLifecycle()
    val billingConfig by BillingVerificationManager.billingConfig.collectAsStateWithLifecycle()
    val billingTransactions by BillingVerificationManager.transactions.collectAsStateWithLifecycle()
    val isBillingBusy by BillingVerificationManager.isBusy.collectAsStateWithLifecycle()
    val trialEligibility by viewModel.trialEligibility.collectAsStateWithLifecycle()
    val checkoutScope = rememberCoroutineScope()

    var activeTab by rememberSaveable { mutableStateOf(TAB_PLANS) }
    var selectedPlanId by rememberSaveable { mutableStateOf("") }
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

    val currentUid = profile?.userId.orEmpty().ifBlank { profile?.id.orEmpty() }
    val currentEmail = profile?.email.orEmpty()
    val effectiveGst = plansConfig.effectiveGstPercent
    val gstEnabled = plansConfig.gstEnabled && effectiveGst > 0
    val gstOffLabel = plansConfig.effectiveGstOffLabel
    val enabledPlans = remember(plansConfig.plans, currentUid, currentEmail, billingConfig) {
        plansConfig.plans.filter {
            it.enabled && billingConfig.isTargetAudienceAllowed(it.targetAudience, it.allowedUsers, currentUid, currentEmail)
        }
    }

    LaunchedEffect(enabledPlans) {
        if (enabledPlans.isNotEmpty() && enabledPlans.none { it.id == selectedPlanId }) {
            selectedPlanId = (enabledPlans.firstOrNull { it.hasValidIntroTrial } ?: enabledPlans.first()).id
        } else if (enabledPlans.isEmpty()) {
            selectedPlanId = ""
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

    val selectedPlan = enabledPlans.firstOrNull { it.id == selectedPlanId } ?: enabledPlans.firstOrNull()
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
                val festivalActive = com.example.ui.components.LocalGlobalFestivalThemeState.current.isFestivalActive
                Box(
                    modifier = Modifier.then(
                        if (festivalActive) {
                            Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(scheme.surface.copy(alpha = 0.88f))
                                .border(1.dp, scheme.outlineVariant.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                                .padding(horizontal = 14.dp, vertical = 4.dp)
                        } else Modifier
                    )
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
                }

                // Circular raised "?" Help button (>=48dp touch target)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .semantics {
                            contentDescription = "Pro Benefits and Subscription Guide"
                        }
                        .clickable(
                            role = Role.Button,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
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
                                billingTransactions = billingTransactions,
                                rewards = referralRewards,
                                withdrawals = withdrawalRequests,
                                commissionPercent = referralConfig.effectiveCommissionPercent,
                                supportEmail = liveSupportEmail,
                                onClearSubscriptions = { viewModel.clearPaymentHistory() },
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
                                trialEligibility = trialEligibility,
                                gstEnabled = gstEnabled,
                                effectiveGst = effectiveGst,
                                gstOffLabel = gstOffLabel,
                                reducedMotion = reducedMotion,
                                onSelectPlan = { selectedPlanId = it.id },
                                onContinueToPayment = {
                                    val chosen = selectedPlan ?: return@PlansMainTabContent
                                    if (hasReachedMaxPlans) {
                                        viewModel.showToast("Max 2 plans active (1 Active + 1 Backup).")
                                    } else {
                                        checkoutPlan = chosen
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // Secure Checkout Bottom Sheet (Google Play AutoPay-Only + Introductory Trial Disclosure)
    checkoutPlan?.let { planToBuy ->
        PlansSecureCheckoutSheet(
            plan = planToBuy,
            profile = profile,
            trialEligibility = trialEligibility,
            billingConfig = billingConfig,
            gstEnabled = gstEnabled,
            gstPercent = effectiveGst,
            globalTaxMode = plansConfig.taxMode.ifBlank { billingConfig.taxMode },
            gstOffLabel = gstOffLabel,
            uid = currentUid,
            isProcessing = isProcessing || isBillingBusy,
            onPayGooglePlay = { promoCode, finalAmountInr, useTrial ->
                val hostActivity = context.findHostActivity()
                if (hostActivity == null) {
                    viewModel.showToast("Unable to open Google Play checkout. Please restart the app.")
                    return@PlansSecureCheckoutSheet
                }
                checkoutPlan = null
                checkoutScope.launch {
                    val result = BillingVerificationManager.launchSubscriptionPurchase(
                        activity = hostActivity,
                        uid = currentUid,
                        userEmail = currentEmail,
                        plan = planToBuy,
                        isTrialEligible = useTrial,
                        appliedPromoCode = promoCode,
                        expectedFinalAmountInr = finalAmountInr
                    )
                    if (!result.launched) {
                        viewModel.showToast(result.message)
                    }
                }
            },
            onDismiss = { checkoutPlan = null }
        )
    }

    // Payment Success / Activation Delay Modals with PDF + PNG Invoice downloads
    val receipt = lastReceipt
    if (receipt != null) {
        if (receipt.success) {
            val matchedPlan = enabledPlans.firstOrNull { it.id == receipt.planId }
            val fallbackExpiry = System.currentTimeMillis() + ((matchedPlan?.durationDays ?: 30) * 86_400_000L)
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
                    viewModel.dismissPaymentReceipt()
                    activeTab = TAB_HISTORY
                    viewModel.showToast("Tap the Report icon on this order in History to email support directly.")
                },
                onDismiss = { viewModel.dismissPaymentReceipt() }
            )
        }
    }

    // Pro Benefits & Subscription Guide Sheet (replaces removed Report Payment Issue inbox)
    if (showReportSheet) {
        ProBenefitsGuideSheet(
            plans = enabledPlans,
            supportEmail = liveSupportEmail,
            onRestorePurchases = {
                checkoutScope.launch {
                    val summary = BillingVerificationManager.syncAndRecoverPurchases(
                        context = context,
                        uid = currentUid,
                        profile = profile,
                        availablePlans = enabledPlans
                    )
                    viewModel.showToast(summary.message)
                }
            },
            onDismiss = { showReportSheet = false }
        )
    }
}

@Composable
private fun PlansMainTabContent(
    profile: UserProfile?,
    isAdFree: Boolean,
    hasReachedMaxPlans: Boolean,
    plans: List<SubscriptionPlanConfig>,
    selectedPlan: SubscriptionPlanConfig?,
    trialEligibility: com.example.data.model.TrialEligibilityState,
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
        val activeName = profile?.activePlanName?.ifBlank { profile.planName }?.ifBlank { "Ad-Free Pro" } ?: "Ad-Free Pro"
        if (profile?.isTrialActive == true) "Trial Active: $activeName • 100% Ad-Free Studio" else "Active: $activeName • 100% Ad-Free Studio"
    } else {
        "100% Ad-Free Studio • Full-Screen Tools • AutoPay Subscriptions"
    }

    // 1. Compact GST / Offer Banner Pill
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

    if (plans.isEmpty() || selectedPlan == null) {
        SkripzoNeuCard(
            cornerRadius = 24.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("plans_empty_state_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "No Active Plans Right Now",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = scheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Subscription plans are configured dynamically from the server. Please check back shortly.",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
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
                val pillCanUseTrial = plan.hasValidIntroTrial &&
                    !(profile?.hasUsedTrial == true) &&
                    (!trialEligibility.checked || trialEligibility.eligible)
                val pillPriceLabel = if (pillCanUseTrial) "₹${plan.trialPriceInr} Trial" else "₹${plan.effectiveRecurringPriceInr}"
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
                            text = pillPriceLabel,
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

        // 3. Single Focused Plan Details Card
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
            val speedLabel = plan.processingTier.ifBlank { "Priority Speed" }
            val canUseTrial = plan.hasValidIntroTrial &&
                !(profile?.hasUsedTrial == true) &&
                (!trialEligibility.checked || trialEligibility.eligible)
            val contextForPlay = LocalContext.current
            var playPricing by remember(plan.id, canUseTrial) {
                mutableStateOf<com.example.data.model.PlayOfferPricingInfo?>(null)
            }
            LaunchedEffect(plan.id, canUseTrial, plan.googlePlayProductId) {
                if (plan.googlePlayEnabled && plan.googlePlayProductId.isNotBlank()) {
                    playPricing = BillingVerificationManager.queryPlayOfferPricing(contextForPlay, plan, canUseTrial)
                } else {
                    playPricing = null
                }
            }
            val recurringLabel = playPricing?.baseFormattedPrice?.ifBlank { "₹${plan.effectiveRecurringPriceInr}" }
                ?: "₹${plan.effectiveRecurringPriceInr}"
            val trialLabel = playPricing?.trialFormattedPrice?.ifBlank { "₹${plan.trialPriceInr}" }
                ?: "₹${plan.trialPriceInr}"
            val days = plan.validityDays
            val dailyCr = plan.dailyCredits
            val monthlyCr = plan.monthlyCredits
            val validitySubtitle = if (canUseTrial) {
                "Then $recurringLabel every $days days automatically • Cancel anytime"
            } else {
                "AutoPay • Renews every $days days • Cancel anytime"
            }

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
                    if (canUseTrial) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = scheme.primaryContainer,
                            border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = "${plan.trialDays}-Day Trial • AutoPay",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 11.5.sp
                                ),
                                color = scheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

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
                                text = validitySubtitle,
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
                                    text = "$days days validity • $dailyCr/day ($monthlyCr/month)",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = scheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            if (speedLabel.isNotBlank()) {
                                Text(
                                    text = "$speedLabel processing speed",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant
                                )
                            }
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (canUseTrial) trialLabel else recurringLabel,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = scheme.primary
                            )
                            Text(
                                text = if (canUseTrial) "due today" else "/ $days days",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = scheme.onSurfaceVariant
                            )
                            if (!canUseTrial && gstEnabled) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = scheme.surfaceVariant,
                                    modifier = Modifier.padding(top = 4.dp)
                                ) {
                                    Text(
                                        text = "+ $effectiveGst% GST",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        ),
                                        color = scheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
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
                                    text = if (canUseTrial) {
                                        "Start ${plan.trialDays}-Day Trial for $trialLabel"
                                    } else {
                                        "Subscribe Now • $recurringLabel"
                                    },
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
            PlanCompareRow("AI Credits", "3 daily", "${selectedPlan.effectiveAiCredits} Credits")
            PlanCompareRow("Speed", "Standard", selectedPlan.processingTier.ifBlank { "Priority" })
        }
    }
}

private fun shortPlanPillLabel(plan: SubscriptionPlanConfig): String =
    shortDurationLabel(plan)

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
