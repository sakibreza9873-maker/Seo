package com.example.ui.plans

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.PromoCodeEvaluator
import com.example.core.PromoCodeManager
import com.example.core.PromoValidationResult
import kotlinx.coroutines.launch
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.IosShare
import androidx.compose.ui.window.DialogProperties
import com.example.core.SubscriptionInvoiceData
import com.example.core.SubscriptionInvoiceGenerator
import com.example.data.model.PaymentCheckoutReceipt
import com.example.data.model.PlayOfferPricingInfo
import com.example.data.model.SubscriptionPlanConfig
import com.example.data.model.TrialEligibilityState
import com.example.data.model.UserProfile
import com.example.ui.components.NeuSegmentItem
import com.example.ui.components.SkripzoNeuButton
import com.example.ui.components.SkripzoNeuSegmentedBar
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.skripzoNeuShadow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun shortDurationLabel(plan: SubscriptionPlanConfig): String = when {
    plan.durationDays > 0 -> if (plan.durationDays == 1) "1 Day" else "${plan.durationDays} Days"
    plan.id == "plan_15d" -> "15 Days"
    plan.id == "plan_1m" -> "30 Days"
    plan.id == "plan_3m" -> "90 Days"
    plan.id == "plan_1y" -> "365 Days"
    else -> "30 Days"
}

/**
 * Reference Image 3: "Secure Checkout" Bottom Sheet
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlansSecureCheckoutSheet(
    plan: SubscriptionPlanConfig,
    profile: UserProfile?,
    trialEligibility: TrialEligibilityState,
    billingConfig: com.example.data.model.BillingEnvironmentConfig,
    gstEnabled: Boolean,
    gstPercent: Int,
    globalTaxMode: String = "add_gst",
    gstOffLabel: String,
    uid: String,
    isProcessing: Boolean,
    onPayGooglePlay: (promoCode: String, finalAmountInr: Int, useTrial: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val promoManager = remember(context) { PromoCodeManager(context) }
    val activePromos by remember(promoManager) {
        promoManager.observeActivePromos(PromoCodeEvaluator.SCOPE_APP_SUBSCRIPTIONS)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val showGooglePlay = billingConfig.googlePlayEnabled && plan.googlePlayEnabled
    val canUseTrial = plan.hasValidIntroTrial &&
        !(profile?.hasUsedTrial == true) &&
        (!trialEligibility.checked || trialEligibility.eligible)

    var playOfferPricing by remember(plan.id, canUseTrial, billingConfig.isGlobalTestMode) {
        mutableStateOf<PlayOfferPricingInfo?>(null)
    }
    androidx.compose.runtime.LaunchedEffect(plan.id, canUseTrial, showGooglePlay, billingConfig.isGlobalTestMode) {
        if (showGooglePlay && !billingConfig.isGlobalTestMode) {
            playOfferPricing = com.example.core.BillingVerificationManager
                .queryPlayOfferPricing(context, plan, canUseTrial)
        } else {
            playOfferPricing = null
        }
    }

    var promoInput by remember { mutableStateOf("") }
    var appliedPromoCode by remember { mutableStateOf("") }
    var appliedPromoDiscount by remember { mutableStateOf(0) }
    var promoStatusMsg by remember { mutableStateOf("") }
    var promoIsError by remember { mutableStateOf(false) }

    val durationText = shortDurationLabel(plan)
    val basePrice = plan.effectiveRecurringPriceInr
    val safeDiscount = appliedPromoDiscount.coerceIn(0, (basePrice - 1).coerceAtLeast(0))
    val taxableBase = (basePrice - safeDiscount).coerceAtLeast(1)
    val effectiveGst = if (gstEnabled) gstPercent.coerceIn(0, 30) else 0
    val isTaxInclusive = plan.isTaxInclusive(globalTaxMode.ifBlank { billingConfig.taxMode })
    val gstAmount = if (effectiveGst > 0) {
        if (isTaxInclusive) {
            kotlin.math.round(taxableBase - (taxableBase / (1.0 + effectiveGst / 100.0))).toInt()
        } else {
            kotlin.math.round((taxableBase * effectiveGst) / 100.0).toInt()
        }
    } else 0
    val totalAmount = if (isTaxInclusive) taxableBase else (taxableBase + gstAmount).coerceAtLeast(1)
    val dueTodayInr = if (canUseTrial) plan.trialFeeInr else totalAmount
    val playBasePriceLabel = playOfferPricing?.baseFormattedPrice?.ifBlank { "₹$totalAmount" } ?: "₹$totalAmount"
    val playButtonPriceLabel = if (canUseTrial) {
        playOfferPricing?.trialFormattedPrice?.ifBlank { "₹${plan.trialFeeInr}" } ?: "₹${plan.trialFeeInr}"
    } else {
        playBasePriceLabel
    }

    val applyPromo: (String) -> Unit = { codeToTry ->
        scope.launch {
            val res = promoManager.validateCode(
                rawCode = codeToTry,
                uid = uid,
                scope = com.example.core.PromoCodeEvaluator.SCOPE_APP_SUBSCRIPTIONS,
                orderBaseAmountInr = basePrice
            )
            when (res) {
                is com.example.core.PromoValidationResult.Valid -> {
                    appliedPromoCode = res.promo.code
                    appliedPromoDiscount = res.discountAmountInr
                    promoInput = res.promo.code
                    promoIsError = false
                    promoStatusMsg = if (showGooglePlay && plan.promoOfferId.isBlank()) {
                        "${res.promo.code} noted. Google Play applies store-configured offer pricing at checkout."
                    } else {
                        "${res.promo.code} applied! You save ₹${res.discountAmountInr}."
                    }
                }
                is com.example.core.PromoValidationResult.Invalid -> {
                    appliedPromoCode = ""
                    appliedPromoDiscount = 0
                    promoIsError = true
                    promoStatusMsg = res.reason
                }
            }
        }
    }

    val livePromos = remember(activePromos) { activePromos.filter { it.visibility == "show_live" } }

    com.example.ui.components.SkripzoFloatingModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header: Emerald lock + "Secure Checkout" | Circular close X
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PlansLockIcon(
                        color = SkripzoNeuTokens.EmeraldActive,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "Secure Checkout",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 21.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = SkripzoNeuTokens.InkPrimary
                    )
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(onClick = onDismiss)
                        .testTag("checkout_close_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .skripzoNeuShadow(
                                cornerRadius = 18.dp,
                                darkBlurPx = 12f,
                                darkOffsetXPx = 2f,
                                darkOffsetYPx = 4f,
                                darkAlpha = 0.44f
                            )
                            .clip(CircleShape)
                            .background(com.example.ui.components.SkripzoNeuTokens.CardSurface)
                            .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close Checkout",
                            tint = SkripzoNeuTokens.InkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Introductory Trial / AutoPay Disclosure Card (No One-Time toggle — AutoPay Subscription only)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = SkripzoNeuTokens.MintAccentSoft,
                border = BorderStroke(1.dp, SkripzoNeuTokens.MintRing),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("checkout_autopay_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = if (canUseTrial) {
                            "Introductory Trial • ₹${plan.trialFeeInr} for ${plan.trialDays} Days"
                        } else {
                            "AutoPay Subscription • $durationText"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = SkripzoNeuTokens.EmeraldActive
                    )
                    Text(
                        text = when {
                            canUseTrial -> "Pay ₹${plan.trialFeeInr} today, then auto-renews at ₹$totalAmount every $durationText. Cancel anytime in Account."
                            profile?.hasUsedTrial == true && plan.hasValidIntroTrial -> "Introductory trial already used on this email. Standard AutoPay rate applies; cancel anytime."
                            else -> "Auto-renews every $durationText via UPI/Card/Play Mandate. Cancel anytime in Account."
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                        color = SkripzoNeuTokens.InkSecondary
                    )
                }
            }

            // Live Promo Pills (show_live only)
            if (livePromos.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(livePromos.size) { idx ->
                        val p = livePromos[idx]
                        val selected = appliedPromoCode == p.code
                        val label = if (p.discountType == "flat") "${p.code} • ₹${p.discountValue.toInt()} OFF" else "${p.code} • ${p.discountValue.toInt()}% OFF"
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.MintAccentSoft,
                            border = BorderStroke(1.dp, if (selected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.MintRing),
                            modifier = Modifier
                                .heightIn(min = 40.dp)
                                .clickable { applyPromo(p.code) }
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else SkripzoNeuTokens.EmeraldActive,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }

            // Manual Promo Code Input
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = promoInput,
                    onValueChange = { promoInput = it.uppercase().take(32) },
                    placeholder = { Text("Promo code", fontSize = 13.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("plans_promo_input")
                )
                SkripzoNeuButton(
                    onClick = { applyPromo(promoInput) },
                    enabled = promoInput.isNotBlank(),
                    height = 48.dp,
                    cornerRadius = 12.dp,
                    modifier = Modifier.width(86.dp).testTag("plans_promo_apply_btn")
                ) {
                    Text("Apply", fontWeight = FontWeight.Bold, color = SkripzoNeuTokens.EmeraldActive)
                }
            }
            if (promoStatusMsg.isNotBlank()) {
                Text(
                    text = promoStatusMsg,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (promoIsError) MaterialTheme.colorScheme.error else SkripzoNeuTokens.EmeraldActive
                )
            }

            // Single mint-tinted summary box
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = plan.name,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = SkripzoNeuTokens.InkPrimary
                        )
                        Text(
                            text = "${plan.durationDays} Days • ${plan.effectiveAiCredits} AI Credits • 100% Ad-Free",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                            color = SkripzoNeuTokens.InkSecondary
                        )
                    }

                    HorizontalDivider(color = SkripzoNeuTokens.Divider)

                    SummaryPriceRow(
                        label = if (canUseTrial) "Recurring Plan Price (After Trial)" else "Base Plan Price",
                        value = "₹$basePrice"
                    )
                    if (canUseTrial) {
                        SummaryPriceRow(
                            label = "Introductory Trial (${plan.trialDays} Days)",
                            value = "₹${plan.trialFeeInr}",
                            boldValue = true
                        )
                    }
                    if (safeDiscount > 0) {
                        SummaryPriceRow(
                            label = if (showGooglePlay && plan.promoOfferId.isBlank()) {
                                "Promo ($appliedPromoCode • Play Offer)"
                            } else {
                                "Promo Discount ($appliedPromoCode)"
                            },
                            value = "-₹$safeDiscount"
                        )
                    }
                    if (gstEnabled && effectiveGst > 0) {
                        if (isTaxInclusive) {
                            SummaryPriceRow(label = "GST ($effectiveGst% Included)", value = "Incl. ₹$gstAmount")
                        } else {
                            SummaryPriceRow(label = "GST ($effectiveGst%)", value = "₹$gstAmount")
                        }
                    } else {
                        SummaryPriceRow(label = "GST", value = "₹0")
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = SkripzoNeuTokens.MintAccentSoft,
                            border = BorderStroke(1.dp, SkripzoNeuTokens.MintRing),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = gstOffLabel.ifBlank { "GST FREE — Special Gift From SKRIPZO!" },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = SkripzoNeuTokens.EmeraldActive,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (canUseTrial) "Due Today (Trial)" else "Final Payable Amount",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = SkripzoNeuTokens.InkPrimary
                        )
                        Text(
                            text = "₹$dueTodayInr",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = SkripzoNeuTokens.EmeraldActive
                        )
                    }
                }
            }

            // Google Play AutoPay Payment Button
            if (showGooglePlay) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SkripzoNeuButton(
                        onClick = { onPayGooglePlay(appliedPromoCode, dueTodayInr, canUseTrial) },
                        enabled = !isProcessing,
                        isAccent = true,
                        height = 54.dp,
                        cornerRadius = 16.dp,
                        modifier = Modifier.testTag("checkout_pay_google_play_btn")
                    ) {
                        if (isProcessing) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.2.dp,
                                modifier = Modifier.size(22.dp)
                            )
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(9.dp)
                            ) {
                                PlansShieldCheckIcon(
                                    shieldColor = MaterialTheme.colorScheme.onPrimary,
                                    checkColor = SkripzoNeuTokens.EmeraldActive,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = if (canUseTrial) {
                                        "Start Trial on Google Play • $playButtonPriceLabel"
                                    } else {
                                        "Subscribe on Google Play • $playButtonPriceLabel"
                                    },
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Text(
                        text = if (canUseTrial) {
                            "Then $playBasePriceLabel every $durationText • Cancel anytime"
                        } else if (!billingConfig.isGlobalTestMode && playOfferPricing != null) {
                            "Auto-renews at $playBasePriceLabel every $durationText • Cancel anytime"
                        } else {
                            "AutoPay • Cancel anytime on Google Play"
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = SkripzoNeuTokens.InkSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (!showGooglePlay) {
                Text(
                    text = "Google Play Billing is temporarily paused. Please check back shortly.",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Text(
                text = "AutoPay Subscription • Secured by Google Play Billing",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
                color = SkripzoNeuTokens.InkMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            com.example.ui.components.SkripzoBrandingMicroFooter(
                text = com.example.ui.components.SKRIPZO_FOOTER_BRANDING,
                topSpacing = 8.dp,
                bottomPadding = 16.dp,
                tag = "checkout_micro_footer"
            )
        }
    }
}

/**
 * Reference Image 4: "Payment Successful!" Popup Modal
 */
@Composable
internal fun PlansPaymentSuccessDialog(
    receipt: PaymentCheckoutReceipt,
    profile: UserProfile?,
    validUntilMillis: Long,
    onStartCreating: () -> Unit,
    onViewHistory: () -> Unit,
    onToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH) }
    val validUntilText = remember(validUntilMillis) {
        if (validUntilMillis > 0L) dateFmt.format(Date(validUntilMillis)) else "Active Now"
    }
    val invoiceData = remember(receipt, profile) {
        SubscriptionInvoiceData.fromReceipt(receipt, profile)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Glowing circular emerald checkmark badge with subtle sparkles
                Box(
                    modifier = Modifier.size(96.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                    )
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    )
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Check,
                            contentDescription = "Success",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    PlansSparkleIcon(
                        color = SkripzoNeuTokens.EmeraldActive.copy(alpha = 0.65f),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(20.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Payment Successful!",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = SkripzoNeuTokens.InkPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (receipt.queued) {
                            "Backup plan queued and ready."
                        } else {
                            "Your Ad-Free Studio is now active."
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                        color = SkripzoNeuTokens.InkSecondary,
                        textAlign = TextAlign.Center
                    )
                }

                // Compact mint summary box
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        SummaryPriceRow(label = "Plan", value = receipt.planName, boldValue = true)
                        HorizontalDivider(color = SkripzoNeuTokens.Divider)
                        SummaryPriceRow(label = "Amount Paid", value = "₹${receipt.totalAmountInr}", boldValue = true)
                        HorizontalDivider(color = SkripzoNeuTokens.Divider)
                        SummaryPriceRow(label = "Valid Until", value = validUntilText, boldValue = true)
                        HorizontalDivider(color = SkripzoNeuTokens.Divider)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Status",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                                color = SkripzoNeuTokens.InkSecondary
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = SkripzoNeuTokens.MintAccentSoft
                            ) {
                                Text(
                                    text = if (receipt.queued) "Queued" else "Active",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = SkripzoNeuTokens.EmeraldActive,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }

                SkripzoNeuButton(
                    onClick = onStartCreating,
                    isAccent = true,
                    height = 50.dp,
                    cornerRadius = 15.dp,
                    modifier = Modifier.testTag("payment_success_start_btn")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Start Creating",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // PDF & PNG Invoice Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SkripzoNeuTokens.MintAccentSoft,
                        border = BorderStroke(1.dp, SkripzoNeuTokens.MintRing),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clickable {
                                SubscriptionInvoiceGenerator.generateAndSharePdf(context, invoiceData)
                                    .onFailure { onToast(it.localizedMessage ?: "Unable to export PDF invoice.") }
                            }
                            .testTag("payment_success_pdf_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CloudDownload,
                                contentDescription = "Download PDF Invoice",
                                tint = SkripzoNeuTokens.EmeraldActive,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "PDF Invoice",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = SkripzoNeuTokens.EmeraldActive,
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clickable {
                                SubscriptionInvoiceGenerator.saveAsPngImage(context, invoiceData)
                                    .onSuccess { msg -> onToast(msg) }
                                    .onFailure { onToast(it.localizedMessage ?: "Unable to save PNG invoice.") }
                            }
                            .testTag("payment_success_png_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.IosShare,
                                contentDescription = "Save as Image PNG",
                                tint = SkripzoNeuTokens.InkPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Save PNG",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = SkripzoNeuTokens.InkPrimary,
                                maxLines = 1
                            )
                        }
                    }
                }

                Text(
                    text = "View Receipt in History",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = SkripzoNeuTokens.EmeraldActive,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable(onClick = onViewHistory)
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .testTag("payment_success_history_link")
                )
            }
        }
    }
}

/**
 * Reference Image 5: "Activation Taking a Moment" Alert Modal
 */
@Composable
internal fun PlansActivationDelayDialog(
    receipt: PaymentCheckoutReceipt,
    isRetrying: Boolean,
    onRetryActivation: () -> Unit,
    onReportIssue: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 14.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(SkripzoNeuTokens.WarningBg)
                        .border(2.dp, Color(0xFFFDE6B8), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    PlansClockAlertIcon(
                        color = Color(0xFFD97706),
                        modifier = Modifier.size(34.dp)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Activation Taking a Moment",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 20.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = SkripzoNeuTokens.InkPrimary,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Your payment was received, but activation is still syncing.\nRetry now or report it for quick verification.",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp
                        ),
                        color = SkripzoNeuTokens.InkSecondary,
                        textAlign = TextAlign.Center
                    )
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFFF0F9F5),
                    border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        SummaryPriceRow(label = "Plan", value = receipt.planName, boldValue = true)
                        HorizontalDivider(color = SkripzoNeuTokens.Divider)
                        SummaryPriceRow(label = "Amount Paid", value = "₹${receipt.totalAmountInr}", boldValue = true)
                        HorizontalDivider(color = SkripzoNeuTokens.Divider)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Status",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                                color = SkripzoNeuTokens.InkSecondary
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = SkripzoNeuTokens.WarningBg
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFD97706))
                                    )
                                    Text(
                                        text = "Pending Sync",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = SkripzoNeuTokens.WarningInk
                                    )
                                }
                            }
                        }
                    }
                }

                SkripzoNeuButton(
                    onClick = onRetryActivation,
                    enabled = !isRetrying,
                    isAccent = true,
                    height = 50.dp,
                    cornerRadius = 15.dp,
                    modifier = Modifier.testTag("activation_delay_retry_btn")
                ) {
                    if (isRetrying) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PlansSyncIcon(color = Color.White, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Check & Retry Activation",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(15.dp),
                    color = Color(0xFFF6FCFA),
                    border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clickable(onClick = onReportIssue)
                        .testTag("activation_delay_report_btn")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlansReportBubbleIcon(
                            color = SkripzoNeuTokens.EmeraldActive,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Report Pending Issue",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = SkripzoNeuTokens.EmeraldActive
                        )
                    }
                }
            }
        }
    }
}

/**
 * Reference Image 9: "Report Payment Issue" Bottom Sheet
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlansReportIssueSheet(
    plans: List<SubscriptionPlanConfig>,
    gstPercent: Int,
    initialPlanId: String = "",
    initialPaymentRef: String = "",
    initialSubscriptionId: String = "",
    isSubmitting: Boolean,
    submitError: String?,
    onSubmit: (
        plan: SubscriptionPlanConfig,
        amountPaidInr: Int,
        paymentReference: String,
        whatsappNumber: String,
        issueNote: String,
        subscriptionId: String,
        paymentStatus: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectablePlans = remember(plans) { plans.take(4) }

    if (selectablePlans.isEmpty()) {
        onDismiss()
        return
    }

    var statusKey by rememberSaveable { mutableStateOf("pending") }
    var selectedPlanId by rememberSaveable(initialPlanId) {
        mutableStateOf(
            selectablePlans.firstOrNull { it.id == initialPlanId }?.id
                ?: selectablePlans.first().id
        )
    }
    val selectedPlan = selectablePlans.firstOrNull { it.id == selectedPlanId } ?: selectablePlans.first()

    var whatsappDigits by rememberSaveable { mutableStateOf("") }
    var amountText by rememberSaveable(selectedPlan.id) {
        mutableStateOf(selectedPlan.totalWithGstInr(gstPercent).toString())
    }
    var utrText by rememberSaveable(initialPaymentRef) { mutableStateOf(initialPaymentRef) }
    var noteText by rememberSaveable { mutableStateOf("") }
    var localErr by remember { mutableStateOf<String?>(null) }

    com.example.ui.components.SkripzoFloatingModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Report Payment Issue",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 20.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = SkripzoNeuTokens.InkPrimary
                )
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .skripzoNeuShadow(cornerRadius = 17.dp, darkBlurPx = 10f, darkOffsetYPx = 4f, darkAlpha = 0.42f)
                            .clip(CircleShape)
                            .background(com.example.ui.components.SkripzoNeuTokens.CardSurface),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Close",
                            tint = SkripzoNeuTokens.InkSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Recessed Pending | Failed Toggle
            SkripzoNeuSegmentedBar(
                items = listOf(
                    NeuSegmentItem("pending", "Pending", "report_status_pending"),
                    NeuSegmentItem("failed", "Failed", "report_status_failed")
                ),
                selectedKey = statusKey,
                onSelect = { statusKey = it }
            )

            // 2x2 Plan Chips with corrected prices
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Select Plan",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                    color = SkripzoNeuTokens.InkPrimary
                )
                selectablePlans.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { plan ->
                            val selected = plan.id == selectedPlan.id
                            val displayPrice = plan.totalWithGstInr(gstPercent)
                            Surface(
                                shape = RoundedCornerShape(13.dp),
                                color = if (selected) Color(0xFFECF8F3) else Color.White,
                                border = BorderStroke(
                                    width = if (selected) 1.6.dp else 1.dp,
                                    color = if (selected) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.Divider
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        selectedPlanId = plan.id
                                        amountText = displayPrice.toString()
                                    }
                                    .testTag("report_plan_chip_${plan.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${shortDurationLabel(plan)} • ₹$displayPrice",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = SkripzoNeuTokens.InkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Outlined.Check,
                                            contentDescription = null,
                                            tint = SkripzoNeuTokens.EmeraldActive,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            // WhatsApp Number (+91, 10-digit required)
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = "WhatsApp Number * (Required)",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    color = SkripzoNeuTokens.InkPrimary
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Color(0xFFF3FAF7))
                        .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(13.dp)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .padding(start = 12.dp, end = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+91",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = SkripzoNeuTokens.InkPrimary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(24.dp)
                            .background(SkripzoNeuTokens.Divider)
                    )
                    NeuInlineInput(
                        value = whatsappDigits,
                        onValueChange = { whatsappDigits = it.filter(Char::isDigit).take(10); localErr = null },
                        placeholder = "Enter 10-digit WhatsApp number",
                        keyboardType = KeyboardType.Phone,
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp).testTag("report_whatsapp_input")
                    )
                }
            }

            // Side-by-side Amount Paid (₹) & UTR/Payment ID (Optional)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier.weight(0.36f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "Amount Paid (₹)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = SkripzoNeuTokens.InkPrimary,
                        maxLines = 1
                    )
                    NeuRecessedTextBox(
                        value = amountText,
                        onValueChange = { amountText = it.filter(Char::isDigit).take(6) },
                        placeholder = "149",
                        keyboardType = KeyboardType.Number,
                        modifier = Modifier.testTag("report_amount_input")
                    )
                }
                Column(
                    modifier = Modifier.weight(0.64f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = "UTR / Payment ID (Optional)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = SkripzoNeuTokens.InkPrimary,
                        maxLines = 1
                    )
                    NeuRecessedTextBox(
                        value = utrText,
                        onValueChange = { utrText = it.take(80) },
                        placeholder = "Enter UTR or Payment ID",
                        modifier = Modifier.testTag("report_utr_input")
                    )
                }
            }

            // Short Note (Optional)
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = "Short Note (Optional)",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = SkripzoNeuTokens.InkPrimary
                )
                NeuRecessedTextBox(
                    value = noteText,
                    onValueChange = { noteText = it.take(300) },
                    placeholder = "Briefly describe your payment issue...",
                    modifier = Modifier.testTag("report_note_input")
                )
            }

            val errToShow = localErr ?: submitError
            if (!errToShow.isNullOrBlank()) {
                Text(
                    text = errToShow,
                    style = MaterialTheme.typography.bodySmall,
                    color = SkripzoNeuTokens.Danger
                )
            }

            // Bottom action row: soft Cancel pill + raised emerald Submit Report button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SkripzoNeuButton(
                    onClick = onDismiss,
                    height = 50.dp,
                    cornerRadius = 15.dp,
                    modifier = Modifier.weight(0.42f)
                ) {
                    Text(
                        text = "Cancel",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = SkripzoNeuTokens.InkPrimary
                    )
                }
                SkripzoNeuButton(
                    onClick = {
                        if (isSubmitting) return@SkripzoNeuButton
                        if (whatsappDigits.length != 10) {
                            localErr = "Enter a valid 10-digit WhatsApp number."
                            return@SkripzoNeuButton
                        }
                        val amountInt = amountText.toIntOrNull()?.coerceAtLeast(1)
                            ?: selectedPlan.totalWithGstInr(gstPercent)
                        val noteFinal = noteText.trim().ifBlank {
                            "Payment ${statusKey} for ${selectedPlan.name} (₹$amountInt)."
                        }
                        onSubmit(
                            selectedPlan,
                            amountInt,
                            utrText.trim(),
                            "+91$whatsappDigits",
                            noteFinal,
                            initialSubscriptionId,
                            statusKey
                        )
                    },
                    enabled = !isSubmitting,
                    isAccent = true,
                    height = 50.dp,
                    cornerRadius = 15.dp,
                    modifier = Modifier.weight(0.58f).testTag("report_submit_btn")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Text(
                            text = "Submit Report",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = Color.White
                        )
                    }
                }
            }
            com.example.ui.components.SkripzoBrandingMicroFooter(
                text = com.example.ui.components.SKRIPZO_FOOTER_BRANDING,
                topSpacing = 16.dp,
                bottomPadding = 16.dp,
                tag = "report_issue_micro_footer"
            )
        }
    }
}

@Composable
private fun SummaryPriceRow(
    label: String,
    value: String,
    boldValue: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
            color = SkripzoNeuTokens.InkSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                fontWeight = if (boldValue) FontWeight.Bold else FontWeight.Medium
            ),
            color = SkripzoNeuTokens.InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun NeuRecessedTextBox(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(Color(0xFFF3FAF7))
            .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(13.dp))
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        NeuInlineInput(
            value = value,
            onValueChange = onValueChange,
            placeholder = placeholder,
            keyboardType = keyboardType,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun NeuInlineInput(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    keyboardType: KeyboardType = KeyboardType.Text,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.CenterStart) {
        if (value.isEmpty()) {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.5.sp),
                color = SkripzoNeuTokens.InkMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            textStyle = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                color = SkripzoNeuTokens.InkPrimary
            ),
            cursorBrush = SolidColor(SkripzoNeuTokens.EmeraldActive),
            modifier = Modifier.fillMaxWidth()
        )
    }
}
