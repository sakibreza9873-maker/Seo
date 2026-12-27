package com.example.ui.studio

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.ChatEditMessage
import com.example.data.model.EditTarget
import com.example.data.model.PlatformPreset
import com.example.data.model.StudioGenerationResult
import com.example.ui.components.ConfigureSkripzoDialogWindow
import com.example.ui.components.SKRIPZO_FOOTER_AI_DISCLAIMER
import com.example.ui.components.SKRIPZO_FOOTER_BRANDING
import com.example.ui.components.SkripzoActionThrottle
import com.example.ui.components.SkripzoBrandingMicroFooter
import com.example.ui.components.SkripzoModalFooterDivider
import com.example.ui.components.SkripzoNeuTokens
import com.example.ui.components.rememberSkripzoSheetInsetState
import com.example.ui.components.rememberSkripzoSheetTopClearance
import com.example.ui.components.skripzoNeuShadow
import com.example.ui.theme.rememberSkripzoReducedMotion
import com.example.viewmodel.StudioUiState

private val SHEET_DIM_COLOR = Color(0xFF0E231C).copy(alpha = 0.42f)

@Composable
private fun NeuSheetContainer(
    onDismiss: () -> Unit,
    initialHeightFraction: Float = 0.72f,
    expandable: Boolean = false,
    fillHeight: Boolean = false,
    content: @Composable ColumnScope.(isExpanded: Boolean, onToggleExpand: () -> Unit) -> Unit
) {
    val reducedMotion = rememberSkripzoReducedMotion()
    val isDark = com.example.ui.theme.LocalMinesafDarkTheme.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        ConfigureSkripzoDialogWindow(lightNavIcons = !isDark)
        BackHandler(onBack = onDismiss)
        var visible by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { visible = true }

        val clampedInitial = initialHeightFraction.coerceIn(0.45f, 0.94f)
        val expandedFraction = 0.95f
        var heightFraction by remember { mutableFloatStateOf(clampedInitial) }
        var isDragging by remember { mutableStateOf(false) }
        val isExpanded = heightFraction >= 0.90f
        val sheetInsets = rememberSkripzoSheetInsetState(
            extraGesturePadding = 12.dp,
            extraThreeButtonPadding = 12.dp,
            extraImePadding = 12.dp,
            fallbackMinClearance = 16.dp
        )
        val safeTop = rememberSkripzoSheetTopClearance()
        val isKeyboardOpen = sheetInsets.isKeyboardOpen
        val targetFraction = when {
            !expandable -> 0.92f
            isKeyboardOpen -> maxOf(heightFraction, 0.94f)
            else -> heightFraction
        }
        val animatedHeightFraction by animateFloatAsState(
            targetValue = targetFraction,
            animationSpec = if (reducedMotion || isDragging) snap() else tween(220),
            label = "neu_sheet_height_fraction"
        )
        val toggleExpand: () -> Unit = {
            if (expandable) {
                heightFraction = if (isExpanded) clampedInitial else expandedFraction
            }
        }
        val density = LocalDensity.current

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(SHEET_DIM_COLOR)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
            contentAlignment = Alignment.BottomCenter
        ) {
            val isWatchWidth = maxWidth < 260.dp
            val floatingOuterHorizontal = if (isWatchWidth) 8.dp else 16.dp
            val floatingBottomMargin = sheetInsets.safeBottomDp.coerceAtLeast(16.dp)
            val containerMaxHeight = (maxHeight - safeTop - floatingBottomMargin).coerceAtLeast(240.dp)
            val sheetMaxHeight = containerMaxHeight * animatedHeightFraction
            val maxHeightPx = with(density) { containerMaxHeight.toPx().coerceAtLeast(1f) }
            val sheetCorner = if (isWatchWidth) 22.dp else 28.dp
            val innerHorizontalPad = if (isWatchWidth) 12.dp else 18.dp

            AnimatedVisibility(
                visible = visible || reducedMotion,
                enter = if (reducedMotion) fadeIn(tween(0)) else slideInVertically(tween(240)) { it / 2 } + fadeIn(tween(200)),
                exit = if (reducedMotion) fadeOut(tween(0)) else slideOutVertically(tween(180)) { it / 2 } + fadeOut(tween(150))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = floatingOuterHorizontal,
                            end = floatingOuterHorizontal,
                            top = safeTop,
                            bottom = floatingBottomMargin
                        ),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 580.dp)
                            .then(
                                if (fillHeight) Modifier.height(sheetMaxHeight)
                                else Modifier.heightIn(max = sheetMaxHeight)
                            )
                            .skripzoNeuShadow(
                                cornerRadius = sheetCorner,
                                darkBlurPx = 34f,
                                darkOffsetXPx = 0f,
                                darkOffsetYPx = 12f,
                                darkAlpha = if (isDark) 0.42f else 0.24f,
                                lightAlpha = 0f
                            )
                            .clip(RoundedCornerShape(sheetCorner))
                            .background(SkripzoNeuTokens.CardSurface)
                            .border(
                                width = 1.dp,
                                color = SkripzoNeuTokens.Divider,
                                shape = RoundedCornerShape(sheetCorner)
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                            .padding(start = innerHorizontalPad, end = innerHorizontalPad, top = 8.dp, bottom = 0.dp)
                    ) {
                        // Draggable & tappable handle area
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (expandable) {
                                        Modifier
                                            .pointerInput(maxHeightPx) {
                                                detectVerticalDragGestures(
                                                    onDragStart = { isDragging = true },
                                                    onDragCancel = { isDragging = false },
                                                    onDragEnd = {
                                                        isDragging = false
                                                        heightFraction = when {
                                                            heightFraction < 0.36f -> {
                                                                onDismiss()
                                                                clampedInitial
                                                            }
                                                            heightFraction > 0.84f -> expandedFraction
                                                            else -> clampedInitial
                                                        }
                                                    }
                                                ) { change, dragAmount ->
                                                    change.consume()
                                                    val deltaFrac = -dragAmount / maxHeightPx
                                                    heightFraction = (heightFraction + deltaFrac).coerceIn(0.28f, expandedFraction)
                                                }
                                            }
                                            .clickable(
                                                interactionSource = remember { MutableInteractionSource() },
                                                indication = null,
                                                onClick = toggleExpand
                                            )
                                    } else {
                                        Modifier
                                    }
                                )
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(42.dp)
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(SkripzoNeuTokens.Divider)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        content(isExpanded, toggleExpand)
                    }
                }
            }
        }
    }
}

@Composable
private fun SheetHeaderRow(
    iconContent: @Composable () -> Unit,
    title: String,
    subtitle: String? = null,
    badgeText: String? = null,
    trailingAction: (@Composable () -> Unit)? = null,
    onClose: () -> Unit,
    closeTestTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .skripzoNeuShadow(
                    cornerRadius = 14.dp,
                    darkBlurPx = 14f,
                    darkOffsetXPx = 2f,
                    darkOffsetYPx = 4f,
                    darkAlpha = 0.28f,
                    lightBlurPx = 10f,
                    lightOffsetPx = 3f,
                    lightAlpha = 0.90f
                )
                .clip(RoundedCornerShape(14.dp))
                .background(SkripzoNeuTokens.MintAccentSoft)
                .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            iconContent()
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = SkripzoNeuTokens.InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (!badgeText.isNullOrBlank()) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(SkripzoNeuTokens.MintAccentSoft)
                            .border(1.dp, SkripzoNeuTokens.MintRing, RoundedCornerShape(999.dp))
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = badgeText,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = SkripzoNeuTokens.EmeraldActive,
                            maxLines = 1
                        )
                    }
                }
            }
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(1.dp))
                Text(
                    text = subtitle,
                    fontSize = 12.5.sp,
                    color = SkripzoNeuTokens.InkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailingAction != null) {
            Spacer(Modifier.width(6.dp))
            trailingAction()
        }
        Spacer(Modifier.width(8.dp))
        NeuCircleCanvasButton(
            contentDescription = "Close",
            onClick = onClose,
            visualSize = 38.dp,
            testTag = closeTestTag
        ) {
            ResCloseIcon(color = SkripzoNeuTokens.InkPrimary, modifier = Modifier.size(16.dp))
        }
    }
}

/**
 * Slide-up "Refine with AI" Soft Neumorphism bottom sheet.
 */
@Composable
fun RefineWithAiNeuSheet(
    studio: StudioUiState,
    selectedEngineName: String = "RankIQ + Poll",
    onSelectTarget: (EditTarget) -> Unit,
    onPromptChange: (String) -> Unit,
    onQuickChipClick: (String) -> Unit,
    onSend: () -> Unit,
    onApplyProposal: (String) -> Unit,
    onCopyProposal: (String) -> Unit = {},
    onRetryMessage: (ChatEditMessage) -> Unit,
    onDismiss: () -> Unit
) {
    val skipsDescription = studio.selectedPlatform.skipsDescription
    val scopes = remember(skipsDescription) {
        buildList {
            add(EditTarget.TITLE)
            if (!skipsDescription) add(EditTarget.DESCRIPTION)
            add(EditTarget.HASHTAGS)
            add(EditTarget.KEYWORDS)
            add(EditTarget.POLL)
            add(EditTarget.COMMENT)
        }
    }
    val activeScope = if (studio.chatTarget in scopes) studio.chatTarget else scopes.first()
    val listState = rememberLazyListState()

    LaunchedEffect(studio.chatMessages.size, studio.isChatProcessing) {
        if (studio.chatMessages.isNotEmpty()) {
            listState.animateScrollToItem((studio.chatMessages.size - 1).coerceAtLeast(0))
        }
    }

    val quickChips = remember(activeScope) {
        when (activeScope) {
            EditTarget.POLL -> listOf(
                "Yes / No Poll" to "Convert to Yes / No poll",
                "4-Choice Poll" to "Create 4 multiple choice options",
                "Shorter Question" to "Make the poll question shorter & punchier",
                "Boost Engagement" to "Make poll options spark debate"
            )
            EditTarget.COMMENT -> listOf(
                "Shorter & Punchier" to "Make the pinned comment shorter & punchier",
                "Keyword First" to "Put the main keyword early in the pinned comment",
                "Friendly Tone" to "Rewrite pinned comment in a warm friendly tone",
                "Boost Engagement" to "Make the pinned comment spark more replies"
            )
            else -> listOf(
                "Shorter & Punchier" to "Make ${activeScope.label} shorter & punchier",
                "Keyword First" to "Put the primary keyword first in ${activeScope.label}",
                "Friendly Tone" to "Rewrite ${activeScope.label} with a friendly tone",
                "Boost Engagement" to "Boost engagement & CTR for ${activeScope.label}"
            )
        }
    }

    NeuSheetContainer(
        onDismiss = onDismiss,
        initialHeightFraction = 0.78f,
        expandable = true,
        fillHeight = true
    ) { isExpanded, onToggleExpand ->
        SheetHeaderRow(
            iconContent = {
                SeoSparkleIcon(color = SkripzoNeuTokens.EmeraldActive, modifier = Modifier.size(22.dp))
            },
            title = "Refine with AI",
            badgeText = selectedEngineName.ifBlank { "Instant" },
            trailingAction = {
                NeuCircleCanvasButton(
                    contentDescription = if (isExpanded) "Restore sheet height" else "Expand to full screen",
                    onClick = onToggleExpand,
                    visualSize = 38.dp,
                    testTag = "refine_sheet_expand_button"
                ) {
                    if (isExpanded) {
                        ResCollapseArrowsIcon(
                            color = SkripzoNeuTokens.InkPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                    } else {
                        ResExpandArrowsIcon(
                            color = SkripzoNeuTokens.InkPrimary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            },
            onClose = onDismiss,
            closeTestTag = "refine_sheet_close_button"
        )

        Spacer(Modifier.height(10.dp))

        // Flexible middle section adapts smoothly when keyboard opens on compact phones
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            val isCompactVertical = maxHeight < 330.dp
            Column(modifier = Modifier.fillMaxSize()) {
                // Standalone horizontal raised Soft Neumorphic scope pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 3.dp, horizontal = 1.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    scopes.forEach { target ->
                        val isSelected = target == activeScope
                        Box(
                            modifier = Modifier
                                .heightIn(min = if (isCompactVertical) 38.dp else 40.dp)
                                .skripzoNeuShadow(
                                    cornerRadius = 999.dp,
                                    darkBlurPx = if (isSelected) 16f else 12f,
                                    darkOffsetXPx = 2f,
                                    darkOffsetYPx = 4f,
                                    darkAlpha = if (isSelected) 0.28f else 0.30f,
                                    lightBlurPx = if (isSelected) 0f else 8f,
                                    lightOffsetPx = if (isSelected) 0f else 3f,
                                    lightAlpha = if (isSelected) 0f else 0.90f
                                )
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (isSelected) SkripzoNeuTokens.EmeraldActive
                                    else SkripzoNeuTokens.CardSurface
                                )
                                .border(
                                    width = 1.dp,
                                    color = if (isSelected) SkripzoNeuTokens.EmeraldActive else Color.White,
                                    shape = RoundedCornerShape(999.dp)
                                )
                                .clickable(
                                    role = Role.Tab,
                                    onClick = { onSelectTarget(target) }
                                )
                                .padding(horizontal = 15.dp, vertical = if (isCompactVertical) 7.dp else 8.dp)
                                .testTag("refine_scope_${target.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when (target) {
                                    EditTarget.POLL -> "Poll"
                                    EditTarget.COMMENT -> "Comment"
                                    else -> target.label
                                },
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isSelected) Color.White else SkripzoNeuTokens.InkPrimary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Spacer(Modifier.width(2.dp))
                }

                Spacer(Modifier.height(if (isCompactVertical) 8.dp else 11.dp))

                // Conversation Feed — softly recessed container, expands dynamically & stays readable above IME
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFFF3FAF7))
                        .border(1.dp, SkripzoNeuTokens.Divider, RoundedCornerShape(20.dp))
                        .padding(if (isCompactVertical) 10.dp else 12.dp)
                ) {
                    if (studio.chatMessages.isEmpty()) {
                        RefineAssistantWelcomeBubble(activeScope)
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(studio.chatMessages, key = { it.id }) { msg ->
                                if (msg.fromUser) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .widthIn(max = 260.dp)
                                                .clip(RoundedCornerShape(16.dp, 16.dp, 4.dp, 16.dp))
                                                .background(SkripzoNeuTokens.EmeraldActive)
                                                .padding(horizontal = 13.dp, vertical = 9.dp)
                                        ) {
                                            Text(
                                                text = msg.text,
                                                fontSize = 13.sp,
                                                color = Color.White,
                                                lineHeight = 18.sp
                                            )
                                        }
                                    }
                                } else {
                                    RefineBotBubble(
                                        msg = msg,
                                        modelBadgeLabel = selectedEngineName,
                                        onCopy = {
                                            val textToCopy = when {
                                                msg.proposedItems.isNotEmpty() -> {
                                                    when (msg.target) {
                                                        EditTarget.HASHTAGS -> msg.proposedItems.joinToString(" ")
                                                        EditTarget.KEYWORDS -> msg.proposedItems.joinToString(", ")
                                                        else -> msg.proposedItems.joinToString("\n")
                                                    }
                                                }
                                                msg.previewBody.isNotBlank() -> msg.previewBody
                                                else -> msg.text
                                            }
                                            onCopyProposal(textToCopy)
                                        },
                                        onApply = { onApplyProposal(msg.id) },
                                        onRetry = { onRetryMessage(msg) }
                                    )
                                }
                            }
                            if (studio.isChatProcessing) {
                                item(key = "typing") {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(SkripzoNeuTokens.MintAccentSoft)
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(14.dp),
                                            color = SkripzoNeuTokens.EmeraldActive,
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Refining ${activeScope.label}...",
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = SkripzoNeuTokens.InkPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(if (isCompactVertical) 8.dp else 12.dp))

                // Quick Action Pills: 2x2 grid normally, sleek 1-row carousel when keyboard is open
                if (isCompactVertical) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        quickChips.forEach { (label, prompt) ->
                            QuickRefinePill(
                                label = label,
                                onClick = { onQuickChipClick(prompt) }
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickRefinePill(
                                label = quickChips[0].first,
                                onClick = { onQuickChipClick(quickChips[0].second) },
                                modifier = Modifier.weight(1f)
                            )
                            QuickRefinePill(
                                label = quickChips[1].first,
                                onClick = { onQuickChipClick(quickChips[1].second) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            QuickRefinePill(
                                label = quickChips[2].first,
                                onClick = { onQuickChipClick(quickChips[2].second) },
                                modifier = Modifier.weight(1f)
                            )
                            QuickRefinePill(
                                label = quickChips[3].first,
                                onClick = { onQuickChipClick(quickChips[3].second) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // Gemini-style multiline auto-grow composer + circular emerald Send button pinned above keyboard
        val composerShape = RoundedCornerShape(26.dp)
        val activeScopeLabel = when (activeScope) {
            EditTarget.COMMENT -> "Comment"
            EditTarget.POLL -> "Poll"
            else -> activeScope.label
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .skripzoNeuShadow(
                    cornerRadius = 26.dp,
                    darkBlurPx = 18f,
                    darkOffsetXPx = 2f,
                    darkOffsetYPx = 5f,
                    darkAlpha = 0.28f,
                    lightBlurPx = 10f,
                    lightOffsetPx = 3f,
                    lightAlpha = 0.92f
                )
                .clip(composerShape)
                .background(SkripzoNeuTokens.CardSurface)
                .border(1.dp, SkripzoNeuTokens.ChipBorder, composerShape)
                .padding(start = 16.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 42.dp)
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (studio.chatPrompt.isBlank()) {
                    Text(
                        text = "Ask AI to refine $activeScopeLabel...",
                        fontSize = 14.sp,
                        color = SkripzoNeuTokens.InkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = studio.chatPrompt,
                    onValueChange = onPromptChange,
                    singleLine = false,
                    minLines = 1,
                    maxLines = 4,
                    textStyle = TextStyle(
                        fontSize = 14.sp,
                        lineHeight = 19.sp,
                        color = SkripzoNeuTokens.InkPrimary,
                        fontWeight = FontWeight.Medium
                    ),
                    cursorBrush = SolidColor(SkripzoNeuTokens.EmeraldActive),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        if (studio.chatPrompt.isNotBlank() && !studio.isChatProcessing) onSend()
                    }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("refine_chat_input")
                )
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(
                        if (studio.chatPrompt.isNotBlank() && !studio.isChatProcessing)
                            SkripzoNeuTokens.EmeraldActive
                        else
                            SkripzoNeuTokens.EmeraldActive.copy(alpha = 0.72f)
                    )
                    .semantics { contentDescription = "Send refinement prompt" }
                    .clickable(
                        enabled = studio.chatPrompt.isNotBlank() && !studio.isChatProcessing,
                        role = Role.Button,
                        onClick = onSend
                    )
                    .testTag("refine_chat_send_button"),
                contentAlignment = Alignment.Center
            ) {
                ResSendPlaneIcon(color = Color.White, modifier = Modifier.size(19.dp))
            }
        }
        SkripzoBrandingMicroFooter(
            text = SKRIPZO_FOOTER_AI_DISCLAIMER,
            topSpacing = 16.dp,
            bottomPadding = 16.dp,
            tag = "refine_ai_disclaimer_footer"
        )
    }
}

@Composable
private fun RefineAssistantWelcomeBubble(scope: EditTarget) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .skripzoNeuShadow(
                cornerRadius = 16.dp,
                darkBlurPx = 14f,
                darkOffsetXPx = 2f,
                darkOffsetYPx = 4f,
                darkAlpha = 0.22f,
                lightBlurPx = 8f,
                lightOffsetPx = 3f,
                lightAlpha = 0.85f
            )
            .clip(RoundedCornerShape(16.dp))
            .background(SkripzoNeuTokens.CardSurface)
            .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(SkripzoNeuTokens.MintAccentSoft),
                contentAlignment = Alignment.Center
            ) {
                SeoSparkleIcon(color = SkripzoNeuTokens.EmeraldActive, modifier = Modifier.size(13.dp))
            }
            Spacer(Modifier.width(7.dp))
            Text(
                text = "SKRIPZO • AI Assistant",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = SkripzoNeuTokens.InkSecondary
            )
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = "Ready to upgrade your ${scope.label}. Pick a quick action below or type a custom request.",
            fontSize = 13.5.sp,
            color = SkripzoNeuTokens.InkPrimary,
            lineHeight = 19.sp
        )
    }
}

@Composable
private fun RefineBotBubble(
    msg: ChatEditMessage,
    modelBadgeLabel: String,
    onCopy: () -> Unit,
    onApply: () -> Unit,
    onRetry: () -> Unit
) {
    val isError = msg.text.startsWith("Error:")
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .skripzoNeuShadow(
                cornerRadius = 16.dp,
                darkBlurPx = 14f,
                darkOffsetXPx = 2f,
                darkOffsetYPx = 4f,
                darkAlpha = if (isError) 0.16f else 0.22f,
                lightBlurPx = 8f,
                lightOffsetPx = 3f,
                lightAlpha = if (isError) 0f else 0.85f
            )
            .clip(RoundedCornerShape(16.dp))
            .background(if (isError) SkripzoNeuTokens.DangerSoft else SkripzoNeuTokens.CardSurface)
            .border(
                1.dp,
                if (isError) SkripzoNeuTokens.Danger.copy(alpha = 0.25f) else Color.White,
                RoundedCornerShape(16.dp)
            )
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (isError) Color.White else SkripzoNeuTokens.MintAccentSoft),
                contentAlignment = Alignment.Center
            ) {
                SeoSparkleIcon(
                    color = if (isError) SkripzoNeuTokens.Danger else SkripzoNeuTokens.EmeraldActive,
                    modifier = Modifier.size(13.dp)
                )
            }
            Spacer(Modifier.width(7.dp))
            Text(
                text = "SKRIPZO • ${modelBadgeLabel.ifBlank { "AI Assistant" }}",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (isError) SkripzoNeuTokens.Danger else SkripzoNeuTokens.InkSecondary
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            text = msg.text,
            fontSize = 13.sp,
            color = SkripzoNeuTokens.InkPrimary,
            lineHeight = 18.sp
        )
        if (msg.previewHeadline.isNotBlank() || msg.previewBody.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color(0xFFF3FAF7))
                    .border(1.dp, SkripzoNeuTokens.MintRing, RoundedCornerShape(12.dp))
                    .padding(10.dp)
            ) {
                if (msg.previewHeadline.isNotBlank()) {
                    Text(
                        text = msg.previewHeadline,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SkripzoNeuTokens.InkPrimary
                    )
                    Spacer(Modifier.height(3.dp))
                }
                if (msg.previewBody.isNotBlank()) {
                    Text(
                        text = msg.previewBody,
                        fontSize = 12.sp,
                        color = SkripzoNeuTokens.InkSecondary,
                        lineHeight = 17.sp,
                        maxLines = 5,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isError) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(SkripzoNeuTokens.CardSurface)
                        .border(1.dp, SkripzoNeuTokens.Danger.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "Retry",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SkripzoNeuTokens.Danger
                    )
                }
            } else {
                // 1. Copy refined text button on every AI response bubble
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(SkripzoNeuTokens.MintAccentSoft)
                        .border(1.dp, SkripzoNeuTokens.MintRing, RoundedCornerShape(999.dp))
                        .clickable(role = Role.Button, onClick = onCopy)
                        .padding(horizontal = 13.dp, vertical = 7.dp)
                        .testTag("refine_copy_proposal_button")
                ) {
                    Text(
                        text = "Copy",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = SkripzoNeuTokens.EmeraldActive
                    )
                }
                // 2. Save / Apply button when this reply contains refined content to update the active pack
                if (msg.proposedItems.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (msg.applied) SkripzoNeuTokens.MintAccentSoft
                                else SkripzoNeuTokens.EmeraldActive
                            )
                            .clickable(enabled = !msg.applied, onClick = onApply)
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                            .testTag("refine_apply_proposal_button")
                    ) {
                        Text(
                            text = if (msg.applied) "✓ Saved" else "Save / Apply",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (msg.applied) SkripzoNeuTokens.EmeraldActive else Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickRefinePill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .skripzoNeuShadow(
                cornerRadius = 15.dp,
                darkBlurPx = 12f,
                darkOffsetXPx = 2f,
                darkOffsetYPx = 4f,
                darkAlpha = 0.24f,
                lightBlurPx = 8f,
                lightOffsetPx = 3f,
                lightAlpha = 0.90f
            )
            .clip(RoundedCornerShape(15.dp))
            .background(Color(0xFFECF8F3))
            .border(1.dp, SkripzoNeuTokens.MintRing, RoundedCornerShape(15.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = SkripzoNeuTokens.InkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Slide-up "Copy SEO Pack" Soft Neumorphism bottom sheet.
 */
@Composable
fun CopySeoPackSheet(
    result: StudioGenerationResult,
    platform: PlatformPreset,
    onCopyPack: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val skipsDescription = platform.skipsDescription
    val hasTitles = result.titles.isNotEmpty()
    val hasDesc = !skipsDescription && result.description.isNotBlank()
    val hasHashtags = result.hashtags.isNotEmpty()
    val hasKeywords = result.keywords.isNotEmpty()
    val hasPoll = result.communityPoll != null && result.communityPoll.question.isNotBlank()
    val hasComment = result.pinnedComment.isNotBlank()

    var includeTitles by remember { mutableStateOf(hasTitles) }
    var includeDesc by remember { mutableStateOf(hasDesc) }
    var includeHashtags by remember { mutableStateOf(hasHashtags) }
    var includeKeywords by remember { mutableStateOf(hasKeywords) }
    var includePoll by remember { mutableStateOf(hasPoll) }
    var includeComment by remember { mutableStateOf(hasComment) }

    val selectedCount = listOf(
        hasTitles && includeTitles,
        hasDesc && includeDesc,
        hasHashtags && includeHashtags,
        hasKeywords && includeKeywords,
        hasPoll && includePoll,
        hasComment && includeComment
    ).count { it }

    NeuSheetContainer(onDismiss = onDismiss) { _, _ ->
        SheetHeaderRow(
            iconContent = {
                SeoCopyIcon(color = SkripzoNeuTokens.EmeraldActive, modifier = Modifier.size(20.dp))
            },
            title = "Copy SEO Pack",
            subtitle = "Choose what to copy at once",
            onClose = onDismiss,
            closeTestTag = "copy_pack_close_button"
        )

        Spacer(Modifier.height(14.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .skripzoNeuShadow(
                    cornerRadius = 20.dp,
                    darkBlurPx = 22f,
                    darkOffsetXPx = 3f,
                    darkOffsetYPx = 8f,
                    darkAlpha = 0.34f,
                    lightBlurPx = 14f,
                    lightOffsetPx = 5f,
                    lightAlpha = 0.92f
                )
                .clip(RoundedCornerShape(20.dp))
                .background(SkripzoNeuTokens.CardSurface)
                .border(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider, RoundedCornerShape(20.dp))
        ) {
            var needsDivider = false
            if (hasTitles) {
                CopyPackCheckRow(
                    title = "Titles (${result.titles.size})",
                    meta = "${result.titles.sumOf { it.length }} chars",
                    checked = includeTitles,
                    onToggle = { includeTitles = !includeTitles }
                )
                needsDivider = true
            }
            if (hasDesc) {
                if (needsDivider) SheetHairlineDivider()
                CopyPackCheckRow(
                    title = "Description",
                    meta = "${result.description.length} chars",
                    checked = includeDesc,
                    onToggle = { includeDesc = !includeDesc }
                )
                needsDivider = true
            }
            if (hasHashtags) {
                if (needsDivider) SheetHairlineDivider()
                CopyPackCheckRow(
                    title = "Hashtags (${result.hashtags.size})",
                    meta = "${result.hashtags.size} tags",
                    checked = includeHashtags,
                    onToggle = { includeHashtags = !includeHashtags }
                )
                needsDivider = true
            }
            if (hasKeywords) {
                if (needsDivider) SheetHairlineDivider()
                CopyPackCheckRow(
                    title = "Keywords (${result.keywords.size})",
                    meta = "${result.keywords.joinToString(", ").length} / 500",
                    checked = includeKeywords,
                    onToggle = { includeKeywords = !includeKeywords }
                )
                needsDivider = true
            }
            if (hasPoll) {
                val communityPoll = result.communityPoll
                if (needsDivider) SheetHairlineDivider()
                val pollTypeLabel = if (communityPoll.pollType == "yes_no") "Yes/No" else "MC"
                CopyPackCheckRow(
                    title = "Community Poll ($pollTypeLabel)",
                    meta = "${communityPoll.options.size} options",
                    checked = includePoll,
                    onToggle = { includePoll = !includePoll }
                )
                needsDivider = true
            }
            if (hasComment) {
                if (needsDivider) SheetHairlineDivider()
                CopyPackCheckRow(
                    title = "Pinned Comment",
                    meta = "${result.pinnedComment.length} chars",
                    checked = includeComment,
                    onToggle = { includeComment = !includeComment }
                )
            }
        }

        Spacer(Modifier.height(12.dp))
        SkripzoModalFooterDivider()
        Spacer(Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    if (selectedCount > 0) {
                        Brush.horizontalGradient(listOf(SkripzoNeuTokens.EmeraldActive, Color(0xFF10B981)))
                    } else {
                        Brush.horizontalGradient(listOf(SkripzoNeuTokens.RecessedTrack, SkripzoNeuTokens.RecessedTrack))
                    }
                )
                .clickable(
                    enabled = selectedCount > 0,
                    role = Role.Button,
                    onClick = {
                        val packed = buildString {
                            if (hasTitles && includeTitles) {
                                appendLine("TITLES:")
                                result.titles.forEachIndexed { i, t -> appendLine("${i + 1}. $t") }
                                appendLine()
                            }
                            if (hasDesc && includeDesc) {
                                appendLine("DESCRIPTION:")
                                appendLine(result.description)
                                appendLine()
                            }
                            if (hasHashtags && includeHashtags) {
                                appendLine("HASHTAGS:")
                                appendLine(result.hashtags.joinToString(" "))
                                appendLine()
                            }
                            if (hasKeywords && includeKeywords) {
                                appendLine("KEYWORDS:")
                                appendLine(result.keywords.joinToString(", "))
                                appendLine()
                            }
                            if (hasPoll && includePoll) {
                                appendLine("COMMUNITY POLL:")
                                appendLine(result.communityPoll.toFormattedCopyText())
                                appendLine()
                            }
                            if (hasComment && includeComment) {
                                appendLine("PINNED COMMENT:")
                                appendLine(result.pinnedComment)
                            }
                        }.trim()
                        onCopyPack(packed)
                    }
                )
                .testTag("copy_selected_pack_button"),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SeoCopyIcon(
                    color = if (selectedCount > 0) Color.White else SkripzoNeuTokens.InkMuted,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Copy Selected Pack",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (selectedCount > 0) Color.White else SkripzoNeuTokens.InkMuted
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        Text(
            text = if (selectedCount > 0) {
                "Copies $selectedCount selected section${if (selectedCount == 1) "" else "s"} formatted for quick pasting."
            } else {
                "Select at least one section to copy."
            },
            fontSize = 12.sp,
            color = SkripzoNeuTokens.InkMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
        SkripzoBrandingMicroFooter(
            text = SKRIPZO_FOOTER_BRANDING,
            topSpacing = 16.dp,
            bottomPadding = 16.dp,
            tag = "copy_pack_micro_footer"
        )
    }
}

@Composable
private fun CopyPackCheckRow(
    title: String,
    meta: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(role = Role.Checkbox, onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (checked) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.CardSurface)
                .border(
                    width = 1.5.dp,
                    color = if (checked) SkripzoNeuTokens.EmeraldActive else SkripzoNeuTokens.ChipBorder,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (checked) {
                ResCheckIcon(color = Color.White, modifier = Modifier.size(13.dp))
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = SkripzoNeuTokens.InkPrimary,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = meta,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = SkripzoNeuTokens.InkSecondary
        )
    }
}

@Composable
private fun SheetHairlineDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp)
            .height(1.dp)
            .background(SkripzoNeuTokens.Divider)
    )
}

/**
 * Slide-up "Save Project" Soft Neumorphism bottom sheet.
 */
@Composable
fun SaveProjectNeuSheet(
    initialProjectName: String,
    channelName: String,
    platformLabel: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var projectName by remember(initialProjectName) { mutableStateOf(initialProjectName) }
    var isSaving by remember { mutableStateOf(false) }

    NeuSheetContainer(onDismiss = onDismiss) { _, _ ->
        SheetHeaderRow(
            iconContent = {
                ResSaveFloppyIcon(color = SkripzoNeuTokens.EmeraldActive, modifier = Modifier.size(20.dp))
            },
            title = "Save Project",
            subtitle = "Save to your SKRIPZO workspace",
            onClose = onDismiss,
            closeTestTag = "save_project_close_button"
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
        ) {
        Spacer(Modifier.height(16.dp))

        Text(
            text = "Project Name",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = SkripzoNeuTokens.InkPrimary
        )
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 52.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(SkripzoNeuTokens.RecessedTrack.copy(alpha = 0.72f))
                .border(1.dp, SkripzoNeuTokens.ChipBorder, RoundedCornerShape(16.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (projectName.isBlank()) {
                    Text(
                        text = "Enter project name...",
                        fontSize = 14.sp,
                        color = SkripzoNeuTokens.InkMuted
                    )
                }
                BasicTextField(
                    value = projectName,
                    onValueChange = { projectName = it.take(120) },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SkripzoNeuTokens.InkPrimary
                    ),
                    cursorBrush = SolidColor(SkripzoNeuTokens.EmeraldActive),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("save_project_name_input")
                )
            }
            Spacer(Modifier.width(8.dp))
            ResEditOutlineIcon(
                color = SkripzoNeuTokens.EmeraldActive,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(Modifier.height(14.dp))

        // Summary pills
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(SkripzoNeuTokens.MintAccentSoft)
                    .border(1.dp, SkripzoNeuTokens.MintRing, RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ResTagIcon(color = SkripzoNeuTokens.EmeraldActive, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Channel: ${channelName.ifBlank { "Default" }}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SkripzoNeuTokens.InkPrimary
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(SkripzoNeuTokens.MintAccentSoft)
                    .border(1.dp, SkripzoNeuTokens.MintRing, RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SeoGlobeIcon(color = SkripzoNeuTokens.EmeraldActive, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Platform: $platformLabel",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = SkripzoNeuTokens.InkPrimary
                    )
                }
            }
        }

        }

        Spacer(Modifier.height(12.dp))
        SkripzoModalFooterDivider()
        Spacer(Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .skripzoNeuShadow(
                    cornerRadius = 16.dp,
                    darkBlurPx = 22f,
                    darkOffsetXPx = 0f,
                    darkOffsetYPx = 8f,
                    darkAlpha = 0.28f,
                    lightBlurPx = 0f,
                    lightOffsetPx = 0f,
                    lightAlpha = 0f
                )
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.horizontalGradient(listOf(SkripzoNeuTokens.EmeraldActive, Color(0xFF10B981)))
                )
                .clickable(
                    enabled = !isSaving,
                    role = Role.Button,
                    onClick = {
                        if (!isSaving && SkripzoActionThrottle.tryAcquire("save_project_cta", 1200L)) {
                            isSaving = true
                            onSave(projectName.trim().ifBlank { initialProjectName })
                        }
                    }
                )
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("confirm_save_project_button"),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ResSaveFloppyIcon(color = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (isSaving) "Saving..." else "Save to Projects",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        SkripzoBrandingMicroFooter(
            text = SKRIPZO_FOOTER_BRANDING,
            topSpacing = 16.dp,
            bottomPadding = 16.dp,
            tag = "save_project_micro_footer"
        )
    }
}

/**
 * Clean Soft Neumorphic modal editor for Title, Description, or Pinned Comment.
 */
@Composable
fun NeuEditTextDialog(
    title: String,
    initialValue: String,
    maxChars: Int = 5000,
    singleLine: Boolean = false,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember(initialValue) { mutableStateOf(initialValue) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SkripzoNeuTokens.CardSurface,
        title = {
            Text(
                text = title,
                fontWeight = FontWeight.ExtraBold,
                color = SkripzoNeuTokens.InkPrimary
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(maxChars) },
                    singleLine = singleLine,
                    minLines = if (singleLine) 1 else 4,
                    maxLines = if (singleLine) 2 else 10,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SkripzoNeuTokens.EmeraldActive,
                        unfocusedBorderColor = SkripzoNeuTokens.ChipBorder,
                        focusedTextColor = SkripzoNeuTokens.InkPrimary,
                        unfocusedTextColor = SkripzoNeuTokens.InkPrimary,
                        cursorColor = SkripzoNeuTokens.EmeraldActive
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${text.length} chars",
                    fontSize = 12.sp,
                    color = SkripzoNeuTokens.InkSecondary,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = SkripzoNeuTokens.InkSecondary)
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(text.trim()) },
                enabled = text.isNotBlank()
            ) {
                Text("Save", fontWeight = FontWeight.Bold, color = SkripzoNeuTokens.EmeraldActive)
            }
        }
    )
}
