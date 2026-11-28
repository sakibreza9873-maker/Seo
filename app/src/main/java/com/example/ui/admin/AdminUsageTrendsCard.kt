package com.example.ui.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.remote.MinesafFirestoreRepository
import kotlin.math.max
import kotlin.math.roundToInt

private enum class TrendChartMode(val label: String) {
    COMBINED("Combined"),
    CREDITS("Credits"),
    EVENTS("Events")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminUsageTrendsCard(
    dailyTrend30d: List<MinesafFirestoreRepository.DailyUsageTrendPoint>,
    usageByModel: Map<String, Int>,
    modifier: Modifier = Modifier
) {
    var mode by remember { mutableStateOf(TrendChartMode.COMBINED) }
    var selectedIdx by remember(dailyTrend30d) {
        mutableStateOf(
            if (dailyTrend30d.isNotEmpty()) {
                val lastActive = dailyTrend30d.indexOfLast { it.usageEvents > 0 || it.creditsConsumed > 0 }
                if (lastActive >= 0) lastActive else dailyTrend30d.lastIndex
            } else {
                -1
            }
        )
    }

    val totalConsumed = remember(dailyTrend30d) { dailyTrend30d.sumOf { it.creditsConsumed } }
    val activeDays = remember(dailyTrend30d) { dailyTrend30d.count { it.usageEvents > 0 || it.creditsConsumed > 0 } }
    val peakPoint = remember(dailyTrend30d) { dailyTrend30d.maxByOrNull { it.creditsConsumed } }
    val momentumPct = remember(dailyTrend30d) {
        if (dailyTrend30d.size < 14) 0 else {
            val last7 = dailyTrend30d.takeLast(7).sumOf { it.creditsConsumed }
            val prev7 = dailyTrend30d.dropLast(7).takeLast(7).sumOf { it.creditsConsumed }
            when {
                prev7 > 0L -> (((last7 - prev7).toFloat() / prev7.toFloat()) * 100f).roundToInt()
                last7 > 0L -> 100
                else -> 0
            }
        }
    }

    val healthLabel = when {
        dailyTrend30d.isEmpty() -> "Syncing..."
        activeDays == 0 -> "Quiet • 0 Events"
        momentumPct >= 10 -> "Healthy • +$momentumPct%"
        momentumPct <= -15 -> "Cooling • $momentumPct%"
        else -> "Healthy • Steady"
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val outlineColor = MaterialTheme.colorScheme.outlineVariant
    val surfaceColor = MaterialTheme.colorScheme.surface

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_usage_trends_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "30-Day Credit & Usage Trends",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Platform health pulse • tap any day to inspect",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = when {
                        momentumPct >= 10 && activeDays > 0 -> MaterialTheme.colorScheme.secondaryContainer
                        activeDays == 0 -> MaterialTheme.colorScheme.surfaceVariant
                        else -> MaterialTheme.colorScheme.primaryContainer
                    },
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = healthLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            momentumPct >= 10 && activeDays > 0 -> MaterialTheme.colorScheme.onSecondaryContainer
                            activeDays == 0 -> MaterialTheme.colorScheme.onSurfaceVariant
                            else -> MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            // Quick health stats strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TrendMiniStat(
                    label = "Daily Avg",
                    value = String.format("%.1f cr", totalConsumed / 30.0),
                    modifier = Modifier.weight(1f)
                )
                TrendMiniStat(
                    label = "Peak Day",
                    value = if (peakPoint != null && peakPoint.creditsConsumed > 0L) {
                        "${peakPoint.creditsConsumed} cr"
                    } else "—",
                    modifier = Modifier.weight(1f)
                )
                TrendMiniStat(
                    label = "Active Days",
                    value = "$activeDays / 30",
                    modifier = Modifier.weight(1f)
                )
            }

            // Mode filter chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TrendChartMode.entries.forEach { item ->
                    FilterChip(
                        selected = mode == item,
                        onClick = { mode = item },
                        label = { Text(item.label) },
                        modifier = Modifier.testTag("admin_trend_mode_${item.name.lowercase()}")
                    )
                }
            }

            // Selected Day Inspector Pill
            val activePoint = dailyTrend30d.getOrNull(selectedIdx)
            if (activePoint != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activePoint.shortLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${activePoint.creditsConsumed} cr used • ${activePoint.usageEvents} runs • +${activePoint.creditsGranted} cr",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Native Compose 30-Day Chart Canvas
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (dailyTrend30d.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(176.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Tap Refresh to stream live 30-day usage trends.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(164.dp)
                                .pointerInput(dailyTrend30d) {
                                    detectTapGestures { offset ->
                                        val count = dailyTrend30d.size
                                        if (count > 0 && size.width > 0) {
                                            val idx = ((offset.x / size.width.toFloat()) * count)
                                                .toInt()
                                                .coerceIn(0, count - 1)
                                            selectedIdx = idx
                                        }
                                    }
                                }
                        ) {
                            val padTop = 12.dp.toPx()
                            val padBottom = 10.dp.toPx()
                            val chartH = (size.height - padTop - padBottom).coerceAtLeast(1f)
                            val count = dailyTrend30d.size
                            val slotW = size.width / count.toFloat()

                            // Dashed horizontal gridlines
                            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                            for (step in 0..3) {
                                val y = padTop + (chartH / 3f) * step
                                drawLine(
                                    color = outlineColor,
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = dash
                                )
                            }

                            val maxCredits = max(
                                4f,
                                dailyTrend30d.maxOf { max(it.creditsConsumed, it.creditsGranted) }.toFloat() * 1.15f
                            )
                            val maxEvents = max(
                                4f,
                                dailyTrend30d.maxOf { it.usageEvents }.toFloat() * 1.2f
                            )

                            // Usage Events Bars
                            if (mode == TrendChartMode.COMBINED || mode == TrendChartMode.EVENTS) {
                                val barW = (slotW * 0.56f).coerceAtLeast(3.dp.toPx())
                                dailyTrend30d.forEachIndexed { idx, pt ->
                                    val ratio = (pt.usageEvents / maxEvents).coerceIn(0f, 1f)
                                    val barH = chartH * ratio
                                    val x = idx * slotW + (slotW - barW) / 2f
                                    val y = padTop + chartH - barH
                                    drawRoundRect(
                                        color = if (idx == selectedIdx) tertiaryColor else tertiaryColor.copy(
                                            alpha = if (mode == TrendChartMode.EVENTS) 0.65f else 0.30f
                                        ),
                                        topLeft = Offset(x, y),
                                        size = Size(barW, barH),
                                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                                    )
                                }
                            }

                            // Credits Consumed Area + Smooth Line
                            if (mode == TrendChartMode.COMBINED || mode == TrendChartMode.CREDITS) {
                                val linePath = Path()
                                val areaPath = Path()
                                dailyTrend30d.forEachIndexed { idx, pt ->
                                    val cx = idx * slotW + slotW / 2f
                                    val cy = padTop + chartH * (1f - (pt.creditsConsumed / maxCredits).coerceIn(0f, 1f))
                                    if (idx == 0) {
                                        linePath.moveTo(cx, cy)
                                        areaPath.moveTo(cx, padTop + chartH)
                                        areaPath.lineTo(cx, cy)
                                    } else {
                                        val prevPt = dailyTrend30d[idx - 1]
                                        val prevX = (idx - 1) * slotW + slotW / 2f
                                        val prevY = padTop + chartH * (1f - (prevPt.creditsConsumed / maxCredits).coerceIn(0f, 1f))
                                        val midX = (prevX + cx) / 2f
                                        linePath.cubicTo(midX, prevY, midX, cy, cx, cy)
                                        areaPath.cubicTo(midX, prevY, midX, cy, cx, cy)
                                    }
                                    if (idx == count - 1) {
                                        areaPath.lineTo(cx, padTop + chartH)
                                        areaPath.close()
                                    }
                                }

                                drawPath(
                                    path = areaPath,
                                    brush = Brush.verticalGradient(
                                        colors = listOf(primaryColor.copy(alpha = 0.28f), primaryColor.copy(alpha = 0.02f)),
                                        startY = padTop,
                                        endY = padTop + chartH
                                    )
                                )
                                drawPath(
                                    path = linePath,
                                    brush = Brush.horizontalGradient(listOf(primaryColor, secondaryColor)),
                                    style = Stroke(
                                        width = 2.6.dp.toPx(),
                                        cap = StrokeCap.Round,
                                        join = StrokeJoin.Round
                                    )
                                )
                            }

                            // Active Day Crosshair & Focus Dot
                            if (selectedIdx in dailyTrend30d.indices) {
                                val pt = dailyTrend30d[selectedIdx]
                                val cx = selectedIdx * slotW + slotW / 2f
                                drawLine(
                                    color = primaryColor.copy(alpha = 0.55f),
                                    start = Offset(cx, padTop),
                                    end = Offset(cx, padTop + chartH),
                                    strokeWidth = 1.2.dp.toPx(),
                                    pathEffect = dash
                                )
                                val focusY = if (mode == TrendChartMode.EVENTS) {
                                    padTop + chartH * (1f - (pt.usageEvents / maxEvents).coerceIn(0f, 1f))
                                } else {
                                    padTop + chartH * (1f - (pt.creditsConsumed / maxCredits).coerceIn(0f, 1f))
                                }
                                drawCircle(
                                    color = surfaceColor,
                                    radius = 5.5.dp.toPx(),
                                    center = Offset(cx, focusY)
                                )
                                drawCircle(
                                    color = if (mode == TrendChartMode.EVENTS) tertiaryColor else primaryColor,
                                    radius = 5.5.dp.toPx(),
                                    center = Offset(cx, focusY),
                                    style = Stroke(width = 2.4.dp.toPx())
                                )
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val firstLabel = dailyTrend30d.first().shortLabel
                            val midLabel = dailyTrend30d[dailyTrend30d.size / 2].shortLabel
                            val lastLabel = dailyTrend30d.last().shortLabel
                            Text(firstLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(midLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(lastLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            // Legend row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(primaryColor))
                    Text("Credits Consumed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(modifier = Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(tertiaryColor.copy(alpha = 0.65f)))
                    Text("Usage Events", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // Compact AI Engine Load breakdown
            val topEngines = remember(usageByModel) {
                usageByModel.entries.filter { it.value > 0 }.sortedByDescending { it.value }.take(4)
            }
            if (topEngines.isNotEmpty()) {
                val maxModelCount = topEngines.first().value.coerceAtLeast(1)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "30-Day AI Engine Load",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    topEngines.forEach { (engineName, count) ->
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(engineName, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
                                Text("$count runs", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            LinearProgressIndicator(
                                progress = { (count.toFloat() / maxModelCount.toFloat()).coerceIn(0.05f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TrendMiniStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
    }
}
