package com.example.teleprompter

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.example.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/**
 * Floating Small Window (Smart Overlay) matching the exact Mint Breeze • Light Soft Neumorphism card:
 * - Rounded 22dp crisp white card with 1.5dp #0F9D6E border
 * - Top bar: draggable title, "App" pill, "Min" pill, Close "X"
 * - Control row: Auto, Play/Pause, Top, − 1.2x +, Eye
 * - Scrollable script with soft-mint Eye-Line highlight + bottom-right drag-resize handle (//)
 * - Collapsed tiny emerald floating bubble when minimized
 */
object TeleprompterOverlayManager {

    private val _isOverlayShowing = MutableStateFlow(false)
    val isOverlayShowing: StateFlow<Boolean> = _isOverlayShowing.asStateFlow()

    private val _isOverlayPlaying = MutableStateFlow(false)
    val isOverlayPlaying: StateFlow<Boolean> = _isOverlayPlaying.asStateFlow()

    private var appContextRef: Context? = null
    private var windowManager: WindowManager? = null
    private var rootContainer: FrameLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var prefsStore: TeleprompterPrefsStore? = null

    private var activeDocument: TeleprompterDocument = TeleprompterDocument()
    private var currentSettings: TeleprompterSettings = TeleprompterSettings()
    private var isCollapsedMiniBubble: Boolean = false
    private var isEyeLineVisible: Boolean = true
    private var isAutoMode: Boolean = true

    private var scrollViewRef: ScrollView? = null
    private var focusStripRef: View? = null
    private var playPauseBtnRef: TextView? = null
    private var autoBtnRef: TextView? = null
    private var eyeBtnRef: TextView? = null
    private var speedLabelRef: TextView? = null
    private var expandedPanelRef: LinearLayout? = null
    private var miniBubbleRef: LinearLayout? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastFrameNanos: Long = 0L
    private var fractionalScrollCarry: Float = 0f
    private val scrollRunnable = object : Runnable {
        override fun run() {
            if (!_isOverlayShowing.value || !_isOverlayPlaying.value || isCollapsedMiniBubble) return
            val sv = scrollViewRef ?: return
            val nowNanos = System.nanoTime()
            val dtSec = if (lastFrameNanos == 0L) 0.016f else ((nowNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0.004f, 0.08f)
            lastFrameNanos = nowNanos

            val pxPerSec = 50f * currentSettings.speedMultiplier
            fractionalScrollCarry += pxPerSec * dtSec
            val deltaInt = fractionalScrollCarry.toInt()
            if (deltaInt >= 1) {
                fractionalScrollCarry -= deltaInt
                val maxScroll = (sv.getChildAt(0)?.height ?: 0) - sv.height
                if (maxScroll > 0) {
                    val nextY = (sv.scrollY + deltaInt).coerceAtMost(maxScroll)
                    sv.scrollTo(0, nextY)
                    if (nextY >= maxScroll) {
                        setPlaying(false)
                        return
                    }
                }
            }
            mainHandler.postDelayed(this, 16L)
        }
    }

    fun canDrawOverlays(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)

    fun showOverlayWithService(
        context: Context,
        document: TeleprompterDocument,
        settings: TeleprompterSettings,
        initialScrollY: Int = 0
    ): Boolean {
        if (!canDrawOverlays(context)) return false
        val ok = showOverlay(context, document, settings, initialScrollY)
        if (ok) TeleprompterOverlayService.startService(context)
        return ok
    }

    @SuppressLint("ClickableViewAccessibility")
    fun showOverlay(
        context: Context,
        document: TeleprompterDocument,
        settings: TeleprompterSettings,
        initialScrollY: Int = 0
    ): Boolean {
        if (!canDrawOverlays(context)) return false
        val appCtx = context.applicationContext
        hideOverlay(stopService = false)

        val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return false
        val store = TeleprompterPrefsStore(appCtx)
        appContextRef = appCtx
        windowManager = wm
        prefsStore = store
        activeDocument = document
        currentSettings = settings.clamped()
        isCollapsedMiniBubble = false
        isEyeLineVisible = currentSettings.showFocusBand
        isAutoMode = true

        val dm = appCtx.resources.displayMetrics
        val density = dm.density
        fun dp(v: Int): Int = (v * density).roundToInt()

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val maxScreenW = (dm.widthPixels - dp(16)).coerceAtLeast(dp(220))
        val targetW = dp(currentSettings.overlayWidthDp).coerceIn(dp(220), maxScreenW)
        val targetH = dp(currentSettings.overlayHeightDp).coerceIn(dp(160), dp(460))

        val params = WindowManager.LayoutParams(
            targetW,
            targetH,
            windowType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = currentSettings.overlayX.coerceIn(0, (dm.widthPixels - targetW).coerceAtLeast(0))
            y = currentSettings.overlayY.coerceIn(0, (dm.heightPixels - targetH).coerceAtLeast(0))
        }
        layoutParams = params

        val emerald = Color.parseColor("#0F9D6E")
        val mintSoft = Color.parseColor("#E4F6EF")
        val recessed = Color.parseColor("#E6F0EC")
        val inkPrimary = Color.parseColor("#0F241D")
        val inkSecondary = Color.parseColor("#4D665D")
        val dividerColor = Color.parseColor("#DCEBE5")
        val danger = Color.parseColor("#DC2626")
        val dangerSoft = Color.parseColor("#FEECEC")

        val root = FrameLayout(appCtx)
        rootContainer = root

        // Rounded 22dp crisp white card with 1.5dp #0F9D6E border
        val expanded = LinearLayout(appCtx).apply {
            orientation = LinearLayout.VERTICAL
            elevation = dp(10).toFloat()
            background = GradientDrawable().apply {
                setColor(Color.argb(248, 255, 255, 255))
                cornerRadius = dp(22).toFloat()
                setStroke((1.5f * density).roundToInt(), emerald)
            }
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        expandedPanelRef = expanded

        // 1. TOP HEADER BAR (draggable): Title | App | Min | X
        val header = LinearLayout(appCtx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(8), dp(6))
        }
        val titleTv = TextView(appCtx).apply {
            text = document.title.ifBlank { "SKRIPZO Script" }
            setTextColor(inkPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val appPill = makeRoundedPill(appCtx, "App", Color.WHITE, inkPrimary, dividerColor, dp(10)) {
            val openApp = Intent(appCtx, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            runCatching { appCtx.startActivity(openApp) }
        }
        val minPill = makeRoundedPill(appCtx, "Min", mintSoft, emerald, emerald, dp(10)) {
            toggleCollapseBubble(appCtx)
        }
        val closeBtn = makeRoundedPill(appCtx, "✕", dangerSoft, danger, dangerSoft, dp(9)) {
            hideOverlay(stopService = true)
        }

        header.addView(titleTv)
        header.addView(appPill, pillLp(dp(4)))
        header.addView(minPill, pillLp(dp(4)))
        header.addView(closeBtn, pillLp(dp(4)))
        attachDragTouchListener(header, params, wm, root, store, dm)

        // Subtle divider
        val div1 = View(appCtx).apply {
            setBackgroundColor(dividerColor)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
        }

        // 2. CONTROL ROW: Auto | Play | Top | − 1.2x + | Eye
        val controls = LinearLayout(appCtx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
        }
        val autoBtn = makeRoundedPill(appCtx, "Auto", mintSoft, emerald, Color.parseColor("#CEE8DF"), dp(10)) {
            isAutoMode = !isAutoMode
            updateAutoVisual(appCtx)
            if (!isAutoMode) setPlaying(false)
        }
        autoBtnRef = autoBtn

        val playBtn = makeRoundedPill(appCtx, "▶ Play", emerald, Color.WHITE, emerald, dp(10)) {
            if (!_isOverlayPlaying.value) isAutoMode = true
            updateAutoVisual(appCtx)
            setPlaying(!_isOverlayPlaying.value)
        }
        playPauseBtnRef = playBtn

        val topBtn = makeRoundedPill(appCtx, "Top", Color.WHITE, inkPrimary, dividerColor, dp(9)) {
            scrollViewRef?.scrollTo(0, 0)
            fractionalScrollCarry = 0f
        }

        // Recessed speed stepper: − 1.2x +
        val stepper = LinearLayout(appCtx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(3), dp(2), dp(3), dp(2))
            background = GradientDrawable().apply {
                setColor(recessed)
                cornerRadius = dp(999).toFloat()
            }
        }
        val minusTv = TextView(appCtx).apply {
            text = "−"
            setTextColor(inkPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(7), dp(3), dp(7), dp(3))
            setOnClickListener { adjustSpeed(-0.1f) }
        }
        val speedTv = TextView(appCtx).apply {
            text = formatSpeed(currentSettings.speedMultiplier)
            setTextColor(inkPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(2), 0, dp(2), 0)
        }
        speedLabelRef = speedTv
        val plusTv = TextView(appCtx).apply {
            text = "+"
            setTextColor(inkPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(7), dp(3), dp(7), dp(3))
            setOnClickListener { adjustSpeed(+0.1f) }
        }
        stepper.addView(minusTv)
        stepper.addView(speedTv)
        stepper.addView(plusTv)

        val eyeBtn = makeRoundedPill(appCtx, "Eye", mintSoft, emerald, Color.parseColor("#CEE8DF"), dp(8)) {
            isEyeLineVisible = !isEyeLineVisible
            focusStripRef?.visibility = if (isEyeLineVisible) View.VISIBLE else View.GONE
            updateEyeVisual(appCtx)
        }
        eyeBtnRef = eyeBtn

        controls.addView(autoBtn)
        controls.addView(playBtn, pillLp(dp(4)))
        controls.addView(topBtn, pillLp(dp(4)))
        val flexGap = View(appCtx).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) }
        controls.addView(flexGap)
        controls.addView(stepper)
        controls.addView(eyeBtn, pillLp(dp(4)))

        val div2 = View(appCtx).apply {
            setBackgroundColor(dividerColor)
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(1))
        }

        // 3. SCROLLABLE SCRIPT AREA + SOFT-MINT EYE-LINE HIGHLIGHT + CORNER RESIZE HANDLE (//)
        val readerFrame = FrameLayout(appCtx).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        val scrollView = ScrollView(appCtx).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }
        scrollViewRef = scrollView

        val scriptBodyTv = TextView(appCtx).apply {
            text = document.body.ifBlank { "No script loaded yet." }
            setTextColor(inkPrimary)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, (currentSettings.fontSizeSp * 0.62f).coerceIn(14f, 26f))
            setLineSpacing(0f, currentSettings.lineSpacingMult)
            gravity = when (currentSettings.textAlign) {
                TeleprompterTextAlign.START -> Gravity.START
                TeleprompterTextAlign.CENTER -> Gravity.CENTER_HORIZONTAL
                TeleprompterTextAlign.END -> Gravity.END
            }
            scaleX = if (currentSettings.mirrorHorizontal) -1f else 1f
            scaleY = if (currentSettings.mirrorVertical) -1f else 1f
            setPadding(dp(14), dp(20), dp(18), dp(80))
        }
        scrollView.addView(scriptBodyTv)

        val focusStrip = View(appCtx).apply {
            isClickable = false
            isFocusable = false
            visibility = if (isEyeLineVisible) View.VISIBLE else View.GONE
            background = GradientDrawable().apply {
                setColor(Color.argb(120, 228, 246, 239))
                cornerRadius = dp(6).toFloat()
            }
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                dp(32)
            ).apply {
                gravity = Gravity.TOP
                topMargin = dp(20)
                leftMargin = dp(6)
                rightMargin = dp(6)
            }
        }
        focusStripRef = focusStrip

        val resizeGrip = TextView(appCtx).apply {
            text = "//"
            setTextColor(emerald)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(8), dp(10), dp(6))
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.END
            }
        }
        attachResizeTouchListener(resizeGrip, params, wm, root, store, density, dm)

        readerFrame.addView(focusStrip)
        readerFrame.addView(scrollView)
        readerFrame.addView(resizeGrip)

        expanded.addView(header)
        expanded.addView(div1)
        expanded.addView(controls)
        expanded.addView(div2)
        expanded.addView(readerFrame)

        // 4. COLLAPSED TINY EMERALD FLOATING BUBBLE
        val miniBubble = LinearLayout(appCtx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            elevation = dp(8).toFloat()
            setPadding(dp(12), dp(10), dp(10), dp(10))
            background = GradientDrawable().apply {
                setColor(emerald)
                cornerRadius = dp(999).toFloat()
                setStroke((1.5f * density).roundToInt(), Color.WHITE)
            }
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        }
        val expandBubbleTv = TextView(appCtx).apply {
            text = "▶"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(4), dp(2), dp(8), dp(2))
            setOnClickListener { toggleCollapseBubble(appCtx) }
        }
        val closeBubbleTv = TextView(appCtx).apply {
            text = "✕"
            setTextColor(Color.argb(230, 255, 255, 255))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(dp(6), dp(2), dp(4), dp(2))
            setOnClickListener { hideOverlay(stopService = true) }
        }
        miniBubble.addView(expandBubbleTv)
        miniBubble.addView(closeBubbleTv)
        attachDragTouchListener(miniBubble, params, wm, root, store, dm)
        miniBubbleRef = miniBubble

        root.addView(expanded)
        root.addView(miniBubble)

        runCatching {
            wm.addView(root, params)
            _isOverlayShowing.value = true
            _isOverlayPlaying.value = false
            if (initialScrollY > 0) {
                scrollView.post { scrollView.scrollTo(0, initialScrollY) }
            }
        }.onFailure {
            hideOverlay(stopService = true)
            return false
        }
        return true
    }

    private fun pillLp(startMarginPx: Int): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            marginStart = startMarginPx
        }

    private fun makeRoundedPill(
        context: Context,
        label: String,
        bgColor: Int,
        textColor: Int,
        strokeColor: Int,
        textSp: Int,
        onClick: () -> Unit
    ): TextView {
        val d = context.resources.displayMetrics.density
        return TextView(context).apply {
            text = label
            setTextColor(textColor)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp.toFloat())
            typeface = Typeface.DEFAULT_BOLD
            setPadding((9 * d).roundToInt(), (5 * d).roundToInt(), (9 * d).roundToInt(), (5 * d).roundToInt())
            background = GradientDrawable().apply {
                setColor(bgColor)
                cornerRadius = 999f * d
                setStroke((1f * d).roundToInt(), strokeColor)
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }
        }
    }

    private fun updateAutoVisual(context: Context) {
        val d = context.resources.displayMetrics.density
        val emerald = Color.parseColor("#0F9D6E")
        val mintSoft = Color.parseColor("#E4F6EF")
        val ink = Color.parseColor("#4D665D")
        autoBtnRef?.apply {
            setTextColor(if (isAutoMode) emerald else ink)
            background = GradientDrawable().apply {
                setColor(if (isAutoMode) mintSoft else Color.WHITE)
                cornerRadius = 999f * d
                setStroke((1f * d).roundToInt(), if (isAutoMode) Color.parseColor("#CEE8DF") else Color.parseColor("#DCEBE5"))
            }
        }
    }

    private fun updateEyeVisual(context: Context) {
        val d = context.resources.displayMetrics.density
        val emerald = Color.parseColor("#0F9D6E")
        val mintSoft = Color.parseColor("#E4F6EF")
        val ink = Color.parseColor("#4D665D")
        eyeBtnRef?.apply {
            setTextColor(if (isEyeLineVisible) emerald else ink)
            background = GradientDrawable().apply {
                setColor(if (isEyeLineVisible) mintSoft else Color.WHITE)
                cornerRadius = 999f * d
                setStroke((1f * d).roundToInt(), if (isEyeLineVisible) Color.parseColor("#CEE8DF") else Color.parseColor("#DCEBE5"))
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDragTouchListener(
        handle: View,
        params: WindowManager.LayoutParams,
        wm: WindowManager,
        root: View,
        store: TeleprompterPrefsStore,
        dm: android.util.DisplayMetrics
    ) {
        var startX = 0
        var startY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        handle.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val maxX = (dm.widthPixels - 80).coerceAtLeast(0)
                    val maxY = (dm.heightPixels - 80).coerceAtLeast(0)
                    params.x = (startX + (event.rawX - touchStartX).roundToInt()).coerceIn(0, maxX)
                    params.y = (startY + (event.rawY - touchStartY).roundToInt()).coerceIn(0, maxY)
                    runCatching { wm.updateViewLayout(root, params) }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    currentSettings = currentSettings.copy(overlayX = params.x, overlayY = params.y)
                    store.saveSettings(currentSettings)
                    false
                }
                else -> false
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachResizeTouchListener(
        grip: View,
        params: WindowManager.LayoutParams,
        wm: WindowManager,
        root: View,
        store: TeleprompterPrefsStore,
        density: Float,
        dm: android.util.DisplayMetrics
    ) {
        var startW = 0
        var startH = 0
        var touchStartX = 0f
        var touchStartY = 0f
        val minW = (220 * density).roundToInt()
        val maxW = (dm.widthPixels - (12 * density).roundToInt()).coerceAtLeast(minW)
        val minH = (150 * density).roundToInt()
        val maxH = (480 * density).roundToInt()

        grip.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startW = params.width
                    startH = params.height
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.width = (startW + (event.rawX - touchStartX).roundToInt()).coerceIn(minW, maxW)
                    params.height = (startH + (event.rawY - touchStartY).roundToInt()).coerceIn(minH, maxH)
                    runCatching { wm.updateViewLayout(root, params) }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val wDp = (params.width / density).roundToInt().coerceIn(210, 520)
                    val hDp = (params.height / density).roundToInt().coerceIn(130, 460)
                    currentSettings = currentSettings.copy(overlayWidthDp = wDp, overlayHeightDp = hDp)
                    store.saveSettings(currentSettings)
                    true
                }
                else -> false
            }
        }
    }

    private fun toggleCollapseBubble(context: Context) {
        val wm = windowManager ?: return
        val root = rootContainer ?: return
        val params = layoutParams ?: return
        val expanded = expandedPanelRef ?: return
        val mini = miniBubbleRef ?: return
        val density = context.resources.displayMetrics.density

        isCollapsedMiniBubble = !isCollapsedMiniBubble
        if (isCollapsedMiniBubble) {
            setPlaying(false)
            expanded.visibility = View.GONE
            mini.visibility = View.VISIBLE
            params.width = WindowManager.LayoutParams.WRAP_CONTENT
            params.height = WindowManager.LayoutParams.WRAP_CONTENT
        } else {
            mini.visibility = View.GONE
            expanded.visibility = View.VISIBLE
            params.width = (currentSettings.overlayWidthDp * density).roundToInt()
            params.height = (currentSettings.overlayHeightDp * density).roundToInt()
        }
        runCatching { wm.updateViewLayout(root, params) }
    }

    private fun setPlaying(playing: Boolean) {
        _isOverlayPlaying.value = playing
        playPauseBtnRef?.text = if (playing) "⏸ Pause" else "▶ Play"
        updateKeepScreenOnFlag(playing)
        mainHandler.removeCallbacks(scrollRunnable)
        if (playing) {
            lastFrameNanos = System.nanoTime()
            fractionalScrollCarry = 0f
            mainHandler.post(scrollRunnable)
        } else {
            scrollViewRef?.let { sv ->
                prefsStore?.saveScrollOffset(activeDocument.id, sv.scrollY)
            }
        }
    }

    private fun updateKeepScreenOnFlag(keepOn: Boolean) {
        val wm = windowManager ?: return
        val root = rootContainer ?: return
        val params = layoutParams ?: return
        if (keepOn) {
            params.flags = params.flags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        } else {
            params.flags = params.flags and WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON.inv()
        }
        runCatching { wm.updateViewLayout(root, params) }
    }

    private fun adjustSpeed(delta: Float) {
        val next = (((currentSettings.speedMultiplier + delta).coerceIn(0.1f, 5.0f)) * 10f).roundToInt() / 10f
        currentSettings = currentSettings.copy(speedMultiplier = next)
        speedLabelRef?.text = formatSpeed(next)
        prefsStore?.saveSettings(currentSettings)
    }

    private fun formatSpeed(speed: Float): String = "%.1fx".format(java.util.Locale.US, speed)

    fun hideOverlay(stopService: Boolean = true) {
        mainHandler.removeCallbacks(scrollRunnable)
        scrollViewRef?.let { sv ->
            prefsStore?.saveScrollOffset(activeDocument.id, sv.scrollY)
        }
        val root = rootContainer
        val wm = windowManager
        if (root != null && wm != null) {
            runCatching { wm.removeViewImmediate(root) }
        }
        val ctx = appContextRef
        _isOverlayPlaying.value = false
        _isOverlayShowing.value = false
        isCollapsedMiniBubble = false
        rootContainer = null
        windowManager = null
        layoutParams = null
        scrollViewRef = null
        focusStripRef = null
        playPauseBtnRef = null
        autoBtnRef = null
        eyeBtnRef = null
        speedLabelRef = null
        expandedPanelRef = null
        miniBubbleRef = null
        appContextRef = null
        lastFrameNanos = 0L
        fractionalScrollCarry = 0f
        if (stopService && ctx != null) {
            TeleprompterOverlayService.stopService(ctx)
        }
    }
}
