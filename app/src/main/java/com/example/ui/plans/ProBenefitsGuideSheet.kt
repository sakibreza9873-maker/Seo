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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.PlansHelpGuideManager
import com.example.data.model.SubscriptionPlanConfig
import com.example.ui.components.SkripzoFloatingModalBottomSheet
import com.example.ui.components.SkripzoNeuButton
import com.example.ui.components.SkripzoNeuTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProBenefitsGuideSheet(
    plans: List<SubscriptionPlanConfig>,
    supportEmail: String,
    onRestorePurchases: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scheme = MaterialTheme.colorScheme
    val guide by PlansHelpGuideManager.config.collectAsStateWithLifecycle()
    val effectiveSupportEmail = supportEmail.ifBlank { "support" }

    val step1Detail = remember(guide, plans) {
        guide.resolveStep1Detail(plans)
    }

    SkripzoFloatingModalBottomSheet(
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(SkripzoNeuTokens.MintAccentSoft)
                            .border(1.dp, SkripzoNeuTokens.MintRing, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.WorkspacePremium,
                            contentDescription = null,
                            tint = SkripzoNeuTokens.EmeraldActive,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = guide.headerTitle,
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold),
                            color = scheme.onSurface
                        )
                        Text(
                            text = guide.headerSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = scheme.onSurfaceVariant
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clickable(onClick = onDismiss)
                        .testTag("pro_guide_close_btn"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(scheme.surface)
                            .border(1.dp, SkripzoNeuTokens.Divider, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Close, contentDescription = "Close Guide", tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // 1. Benefits section (Admin editable)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = SkripzoNeuTokens.MintAccentSoft.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, SkripzoNeuTokens.MintRing.copy(alpha = 0.8f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = guide.benefitsHeading,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = SkripzoNeuTokens.EmeraldActive
                    )
                    guide.benefits.forEach { benefit ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = SkripzoNeuTokens.EmeraldActive,
                                modifier = Modifier.padding(top = 2.dp).size(15.dp)
                            )
                            Text(
                                text = benefit,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                                color = scheme.onSurface
                            )
                        }
                    }
                }
            }

            // 2. How to Subscribe (Step 1 auto-synced live from active plans)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = scheme.surface,
                border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = guide.howToSubscribeHeading,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onSurface
                    )
                    GuideStepRow("1", guide.step1Title, step1Detail)
                    guide.steps.forEachIndexed { idx, step ->
                        GuideStepRow(
                            stepNum = (idx + 2).toString(),
                            title = step.title,
                            detail = step.detail.replace("{supportEmail}", effectiveSupportEmail)
                        )
                    }
                }
            }

            // 3. Quick Help Notes (supports {supportEmail} token)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = scheme.background,
                border = BorderStroke(1.dp, SkripzoNeuTokens.Divider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text(
                        text = guide.quickHelpHeading,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = scheme.onSurface
                    )
                    guide.quickHelpNotes.forEachIndexed { idx, rawNote ->
                        val noteText = rawNote.replace("{supportEmail}", effectiveSupportEmail)
                        val icon = when (idx) {
                            0 -> Icons.Outlined.Settings
                            1 -> Icons.Outlined.Refresh
                            else -> Icons.Outlined.Email
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                            Icon(icon, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                            Text(
                                text = noteText,
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SkripzoNeuButton(
                    onClick = {
                        onRestorePurchases()
                        onDismiss()
                    },
                    height = 48.dp,
                    cornerRadius = 14.dp,
                    modifier = Modifier.weight(1f).testTag("pro_guide_restore_btn")
                ) {
                    Text("Sync Purchases", fontWeight = FontWeight.SemiBold, color = scheme.onSurface, fontSize = 13.5.sp)
                }
                SkripzoNeuButton(
                    onClick = onDismiss,
                    isAccent = true,
                    height = 48.dp,
                    cornerRadius = 14.dp,
                    modifier = Modifier.weight(1f).testTag("pro_guide_got_it_btn")
                ) {
                    Text("Got It", fontWeight = FontWeight.Bold, color = Color.White, fontSize = 14.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun GuideStepRow(
    stepNum: String,
    title: String,
    detail: String
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(scheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stepNum,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                color = scheme.onPrimary
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                color = scheme.onSurface
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp, lineHeight = 16.sp),
                color = scheme.onSurfaceVariant
            )
        }
    }
}
