package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.SystemClock
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.mandatorySystemGestures
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

const val SKRIPZO_FOOTER_BRANDING = "Powered by SKRIPZO • minesaf.in"
const val SKRIPZO_FOOTER_AI_DISCLAIMER = "SKRIPZO AI can make mistakes. Review before posting."
const val SKRIPZO_FOOTER_COMPACT = "SKRIPZO • minesaf.in"

/**
 * Snapshot of reactive bottom-sheet safe-area insets across Dialog and ModalBottomSheet windows.
 */
data class SkripzoSheetInsets(
    val navDp: Dp,
    val imeDp: Dp,
    val isKeyboardOpen: Boolean,
    val safeBottomDp: Dp,
    val innerBottomPadDp: Dp
)

/**
 * Lightweight anti-spam / double-tap throttle shared across UI CTAs and ViewModel actions.
 */
object SkripzoActionThrottle {
    private val lastClicks = HashMap<String, Long>()

    @Synchronized
    fun tryAcquire(key: String, cooldownMs: Long = 700L): Boolean {
        val now = runCatching { SystemClock.elapsedRealtime() }.getOrElse { System.currentTimeMillis() }
        val prev = lastClicks[key] ?: 0L
        if (now - prev < cooldownMs) return false
        lastClicks[key] = now
        return true
    }

    @Synchronized
    fun reset(key: String) {
        lastClicks.remove(key)
    }
}

private fun Context.findHostActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

/**
 * Configures a Dialog's window for reliable edge-to-edge inset delivery across Android 7–16+
 * and OEM skins (OnePlus/OxygenOS, ColorOS, MIUI/HyperOS, Samsung OneUI, Pixel).
 */
@Composable
fun ConfigureSkripzoDialogWindow(lightNavIcons: Boolean = true) {
    val view = LocalView.current
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        window.statusBarColor = AndroidColor.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = AndroidColor.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            window.isStatusBarContrastEnforced = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        @Suppress("DEPRECATION")
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightNavigationBars = lightNavIcons
            isAppearanceLightStatusBars = false
        }
        ViewCompat.requestApplyInsets(view)
    }
}

/**
 * Enables [WindowManager.LayoutParams.FLAG_SECURE] while sensitive payment, plan, or review
 * screens are mounted, restoring the host window's prior secure state on dispose.
 */
@Composable
fun SkripzoSecureWindowEffect(enabled: Boolean = true) {
    val view = LocalView.current
    val dialogWindow = (view.parent as? DialogWindowProvider)?.window
    val activityWindow = remember(view) { view.context.findHostActivity()?.window }
    val targetWindow = dialogWindow ?: activityWindow

    DisposableEffect(targetWindow, enabled) {
        val window = targetWindow
        if (window == null || !enabled) {
            return@DisposableEffect onDispose {}
        }
        val wasAlreadySecure =
            (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            if (!wasAlreadySecure) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
        }
    }
}

/**
 * Reactive inset state for BOTH Dialog-based sheets and Material3 ModalBottomSheets.
 *
 * Watches native View layout changes on both the sheet view AND the host Activity's decorView
 * so OEM ROMs (OnePlus/ColorOS/MIUI/Samsung) that report 0px on first frame or inside detached
 * Dialog windows always recompose with the real system navigation-bar and IME heights.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun rememberSkripzoSheetInsetState(
    extraGesturePadding: Dp = 20.dp,
    extraThreeButtonPadding: Dp = 18.dp,
    extraImePadding: Dp = 16.dp,
    fallbackMinClearance: Dp = 44.dp
): SkripzoSheetInsets {
    val view = LocalView.current
    val density = LocalDensity.current
    val hostDecor = remember(view) { view.context.findHostActivity()?.window?.decorView }

    var nativeInsetsVersion by remember(view, hostDecor) { mutableIntStateOf(0) }

    DisposableEffect(view, hostDecor) {
        val listener = ViewTreeObserver.OnGlobalLayoutListener {
            nativeInsetsVersion += 1
        }
        val vto = view.viewTreeObserver
        if (vto.isAlive) vto.addOnGlobalLayoutListener(listener)
        val hostVto = hostDecor?.takeIf { it !== view }?.viewTreeObserver
        if (hostVto != null && hostVto.isAlive) hostVto.addOnGlobalLayoutListener(listener)
        ViewCompat.requestApplyInsets(view)
        onDispose {
            val v = view.viewTreeObserver
            if (v.isAlive) v.removeOnGlobalLayoutListener(listener)
            val hv = hostDecor?.takeIf { it !== view }?.viewTreeObserver
            if (hv != null && hv.isAlive) hv.removeOnGlobalLayoutListener(listener)
        }
    }

    // Explicitly read WindowInsets.navigationBars.union(WindowInsets.ime) so Compose tracks both
    val unionBottomPx = WindowInsets.navigationBars.union(WindowInsets.ime).getBottom(density)
    val composeNavPx = maxOf(
        WindowInsets.navigationBars.getBottom(density),
        WindowInsets.navigationBarsIgnoringVisibility.getBottom(density),
        WindowInsets.mandatorySystemGestures.getBottom(density),
        WindowInsets.tappableElement.getBottom(density)
    )
    val composeImePx = WindowInsets.ime.getBottom(density)

    // Touch nativeInsetsVersion to trigger recomposition when native decor insets arrive
    @Suppress("UNUSED_VARIABLE")
    val tick = nativeInsetsVersion

    val viewInsets = ViewCompat.getRootWindowInsets(view)
    val hostInsets = hostDecor?.let { ViewCompat.getRootWindowInsets(it) }

    val navBarMask = WindowInsetsCompat.Type.navigationBars() or
        WindowInsetsCompat.Type.mandatorySystemGestures() or
        WindowInsetsCompat.Type.tappableElement()

    val viewNavPx = viewInsets?.getInsetsIgnoringVisibility(navBarMask)?.bottom ?: 0
    val hostNavPx = hostInsets?.getInsetsIgnoringVisibility(navBarMask)?.bottom ?: 0

    val viewImePx = viewInsets?.getInsets(WindowInsetsCompat.Type.ime())?.bottom ?: 0
    val hostImePx = hostInsets?.getInsets(WindowInsetsCompat.Type.ime())?.bottom ?: 0

    val navPx = maxOf(composeNavPx, viewNavPx, hostNavPx)
    val imePx = maxOf(composeImePx, viewImePx, hostImePx, if (unionBottomPx > composeNavPx) unionBottomPx else 0)

    val navDp = with(density) { navPx.toDp() }
    val imeDp = with(density) { imePx.toDp() }

    // Require clear delta above nav bar so gesture-pill animations never falsely collapse bottom padding
    val isKeyboardOpen = imeDp > navDp + 40.dp

    val safeBottomDp = when {
        isKeyboardOpen -> imeDp + extraImePadding
        navDp >= 36.dp -> navDp + extraThreeButtonPadding
        navDp > 0.dp -> maxOf(navDp, 22.dp) + extraGesturePadding
        else -> fallbackMinClearance
    }

    val innerBottomPadDp = if (isKeyboardOpen) extraImePadding else safeBottomDp

    return SkripzoSheetInsets(
        navDp = navDp,
        imeDp = imeDp,
        isKeyboardOpen = isKeyboardOpen,
        safeBottomDp = safeBottomDp,
        innerBottomPadDp = innerBottomPadDp
    )
}

/**
 * Convenience wrapper returning total bulletproof bottom clearance below a sheet's micro-footer.
 */
@Composable
fun rememberSkripzoSheetBottomClearance(
    extraGesturePadding: Dp = 20.dp,
    extraThreeButtonPadding: Dp = 18.dp,
    extraImePadding: Dp = 16.dp,
    fallbackMinClearance: Dp = 44.dp
): Dp = rememberSkripzoSheetInsetState(
    extraGesturePadding = extraGesturePadding,
    extraThreeButtonPadding = extraThreeButtonPadding,
    extraImePadding = extraImePadding,
    fallbackMinClearance = fallbackMinClearance
).safeBottomDp

/**
 * Reliable top safe-area inset inside detached Dialog windows.
 */
@Composable
fun rememberSkripzoSheetTopClearance(extraTopPadding: Dp = 10.dp): Dp {
    val view = LocalView.current
    val density = LocalDensity.current
    val composeTopPx = WindowInsets.statusBars.getTop(density)
    val viewTopPx = ViewCompat.getRootWindowInsets(view)
        ?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars())?.top ?: 0
    val hostTopPx = view.context.findHostActivity()?.window?.decorView
        ?.let { ViewCompat.getRootWindowInsets(it) }
        ?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.statusBars())?.top ?: 0
    val topDp = with(density) { maxOf(composeTopPx, viewTopPx, hostTopPx).toDp() }
    return maxOf(topDp, 24.dp) + extraTopPadding
}

/**
 * Crisp 1dp theme-synced hairline divider above pinned sheet/screen footers.
 */
@Composable
fun SkripzoModalFooterDivider(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.outlineVariant
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(color)
    )
}

/**
 * Centered pill drag handle displayed at the top of every floating SKRIPZO bottom sheet.
 */
@Composable
fun SkripzoSheetDragHandle(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.outlineVariant
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .width(40.dp)
                .height(4.dp)
                .background(color = color, shape = RoundedCornerShape(999.dp))
        )
    }
}

/**
 * Reusable floating rounded-card ModalBottomSheet with `16.dp` left, right, and bottom margins
 * (`navigationBarsPadding() + 12.dp` or IME clearance when keyboard is open), subtle `1.dp` border,
 * soft elevation, and top centered pill drag handle.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SkripzoFloatingModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant,
    scrimColor: Color = Color.Black.copy(alpha = 0.42f),
    cornerRadius: Dp = 28.dp,
    showDragHandle: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val sheetInsets = rememberSkripzoSheetInsetState(
        extraGesturePadding = 12.dp,
        extraThreeButtonPadding = 12.dp,
        extraImePadding = 12.dp,
        fallbackMinClearance = 16.dp
    )
    val floatingBottomMargin = sheetInsets.safeBottomDp.coerceAtLeast(16.dp)
    val isDark = com.example.ui.theme.LocalMinesafDarkTheme.current

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        contentColor = contentColor,
        scrimColor = scrimColor,
        tonalElevation = 0.dp,
        dragHandle = null,
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
    ) {
        ConfigureSkripzoDialogWindow(lightNavIcons = !isDark)
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = floatingBottomMargin),
            contentAlignment = Alignment.BottomCenter
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .heightIn(max = 760.dp),
                shape = RoundedCornerShape(cornerRadius),
                color = containerColor,
                contentColor = contentColor,
                border = BorderStroke(1.dp, borderColor),
                shadowElevation = 14.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (showDragHandle) {
                        SkripzoSheetDragHandle(color = scheme.outlineVariant)
                    }
                    content()
                }
            }
        }
    }
}

/**
 * Lightweight, subtle branding micro-footer placed beneath every bottom-pinned CTA button,
 * action bar, and AI chat composer across SKRIPZO. Guarantees full legibility of descenders
 * with comfortable 16dp vertical breathing room inside floating sheet cards.
 */
@Composable
fun SkripzoBrandingMicroFooter(
    modifier: Modifier = Modifier,
    text: String = SKRIPZO_FOOTER_BRANDING,
    topSpacing: Dp = 14.dp,
    bottomPadding: Dp = 16.dp,
    includeTopDivider: Boolean = false,
    textColor: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
    maxLines: Int = 2,
    tag: String = "skripzo_micro_footer"
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = bottomPadding),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (includeTopDivider) {
            SkripzoModalFooterDivider()
        }
        if (topSpacing > 0.dp) {
            Spacer(Modifier.height(topSpacing))
        }
        Text(
            text = text,
            fontSize = 11.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.12.sp,
            color = textColor,
            textAlign = TextAlign.Center,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp)
                .testTag(tag)
        )
    }
}
