package com.example.ui.components

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.core.AdEligibilityState
import com.example.core.AdPlacement
import com.example.core.MinesafAdManager
import com.example.data.model.AdsConfig
import com.example.ui.theme.LocalMinesafDarkTheme
import com.example.ui.theme.minesafGlassBorderBrush
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.nativead.AdChoicesView
import com.google.android.gms.ads.nativead.MediaView
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdOptions
import com.google.android.gms.ads.nativead.NativeAdView
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight slot-keyed NativeAd cache so LazyColumn scrolling never triggers
 * spammy reloads or flickering native ad re-renders.
 */
object MinesafNativeAdCache {
    private const val MAX_CACHED_SLOTS = 6
    private val cache = ConcurrentHashMap<String, NativeAd>()

    fun get(slotKey: String): NativeAd? = cache[slotKey]

    fun put(slotKey: String, ad: NativeAd) {
        if (cache.size >= MAX_CACHED_SLOTS && !cache.containsKey(slotKey)) {
            val oldestKey = cache.keys.firstOrNull()
            if (oldestKey != null) {
                cache.remove(oldestKey)?.destroy()
            }
        }
        cache.put(slotKey, ad)?.destroy()
    }

    fun clearAll() {
        val values = cache.values.toList()
        cache.clear()
        values.forEach { runCatching { it.destroy() } }
    }
}

/**
 * Clean, classic-framed AdMob Banner Ad slot.
 * Renders nothing when the user has an active paid Ad-Free plan or when banners are turned off in Admin Panel.
 */
@Composable
fun MinesafBannerAd(
    placement: AdPlacement,
    adsConfig: AdsConfig,
    isAdFree: Boolean,
    modifier: Modifier = Modifier,
    eligibilityState: AdEligibilityState = MinesafAdManager.adEligibilityState
) {
    if (isAdFree || eligibilityState != AdEligibilityState.SHOW_ADS || !adsConfig.adsEnabled || !adsConfig.bannerEnabled) return

    val context = LocalContext.current
    val unitId = remember(adsConfig.bannerAdUnitId) {
        if (BuildConfig.DEBUG) AdsConfig.TEST_BANNER_AD_UNIT_ID
        else adsConfig.bannerAdUnitId.trim().ifBlank { AdsConfig.TEST_BANNER_AD_UNIT_ID }
    }
    var adLoaded by remember(unitId, placement) { mutableStateOf(false) }

    val adView = remember(context, unitId, placement) {
        runCatching {
            AdView(context).apply {
                setAdSize(AdSize.BANNER)
                adUnitId = unitId
                adListener = object : AdListener() {
                    override fun onAdLoaded() {
                        adLoaded = true
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        adLoaded = false
                        Log.w("MinesafBannerAd", "Banner (${placement.name}) load failed: ${error.message}")
                    }
                }
                loadAd(AdRequest.Builder().build())
            }
        }.getOrNull()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(adView, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> runCatching { adView?.pause() }
                Lifecycle.Event.ON_RESUME -> runCatching { adView?.resume() }
                Lifecycle.Event.ON_DESTROY -> runCatching { adView?.destroy() }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching { adView?.destroy() }
        }
    }

    if (adView == null) return
    val isDark = LocalMinesafDarkTheme.current

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, minesafGlassBorderBrush(isDark)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("banner_ad_${placement.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AndroidView(
                factory = { adView },
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
            )
        }
    }
}

/**
 * Policy-safe Anchored Adaptive Banner Ad for compact tool screens (Timestamp Check, Upload Reminder,
 * Feed Preview, Media Extractor, etc.).
 * - Keeps the AdMob AdView strictly isolated inside its own labeled "Advertisement" card.
 * - Places the "Go Ad-Free →" upgrade card completely OUTSIDE with 16.dp separation so it can
 *   never be mistaken for part of the ad or trigger accidental clicks.
 */
@Composable
fun MinesafAdaptiveBannerAd(
    slotKey: String,
    adsConfig: AdsConfig,
    isAdFree: Boolean,
    modifier: Modifier = Modifier,
    eligibilityState: AdEligibilityState = MinesafAdManager.adEligibilityState,
    onRemoveAdsClick: (() -> Unit)? = null
) {
    if (isAdFree || eligibilityState != AdEligibilityState.SHOW_ADS || !adsConfig.adsEnabled || !adsConfig.bannerEnabled) return

    val context = LocalContext.current
    val unitId = remember(adsConfig.bannerAdUnitId) {
        if (BuildConfig.DEBUG) AdsConfig.TEST_BANNER_AD_UNIT_ID
        else adsConfig.bannerAdUnitId.trim().ifBlank { AdsConfig.TEST_BANNER_AD_UNIT_ID }
    }
    val scheme = MaterialTheme.colorScheme

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        // Strictly isolated Advertisement container
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = scheme.surface,
            border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("adaptive_banner_card_$slotKey")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = scheme.secondaryContainer
                    ) {
                        Text(
                            text = "Advertisement",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = scheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                BoxWithConstraints(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    val widthDp = maxWidth.value.toInt().coerceAtLeast(280)
                    val adaptiveSize = remember(context, widthDp) {
                        AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(context, widthDp)
                    }
                    val adView = remember(context, unitId, slotKey, widthDp) {
                        runCatching {
                            AdView(context).apply {
                                setAdSize(adaptiveSize)
                                adUnitId = unitId
                                adListener = object : AdListener() {
                                    override fun onAdFailedToLoad(error: LoadAdError) {
                                        Log.w("MinesafAdaptiveBanner", "Banner ($slotKey) load failed: ${error.message}")
                                    }
                                }
                                loadAd(AdRequest.Builder().build())
                            }
                        }.getOrNull()
                    }
                    val lifecycleOwner = LocalLifecycleOwner.current
                    DisposableEffect(adView, lifecycleOwner) {
                        val observer = LifecycleEventObserver { _, event ->
                            when (event) {
                                Lifecycle.Event.ON_PAUSE -> runCatching { adView?.pause() }
                                Lifecycle.Event.ON_RESUME -> runCatching { adView?.resume() }
                                Lifecycle.Event.ON_DESTROY -> runCatching { adView?.destroy() }
                                else -> Unit
                            }
                        }
                        lifecycleOwner.lifecycle.addObserver(observer)
                        onDispose {
                            lifecycleOwner.lifecycle.removeObserver(observer)
                            runCatching { adView?.destroy() }
                        }
                    }
                    if (adView != null) {
                        AndroidView(
                            factory = { adView },
                            modifier = Modifier
                                .fillMaxWidth()
                                .wrapContentHeight()
                        )
                    }
                }
            }
        }

        // Completely separate Go Ad-Free upgrade card (>= 16.dp outside the ad container)
        if (onRemoveAdsClick != null) {
            Spacer(Modifier.height(16.dp))
            GoAdFreeStandaloneCard(
                slotKey = slotKey,
                onClick = onRemoveAdsClick
            )
        }
    }
}

@Composable
private fun GoAdFreeStandaloneCard(
    slotKey: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = scheme.surfaceContainerLow,
        border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.28f)),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("go_ad_free_row_$slotKey")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.WorkspacePremium,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Go Ad-Free →",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = scheme.primary
                )
            }
            Text(
                text = "Upgrade to Pro for 100% ad-free tools & higher daily AI limits",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Policy-hardened, cached AdMob Native Ad card.
 * - Explicitly registers adChoicesView, headlineView, bodyView, iconView, mediaView, and callToActionView.
 * - Calls nativeAdView.setNativeAd(ad) LAST after all asset views are assigned and populated.
 * - Places the "Go Ad-Free →" card completely OUTSIDE the ad view container with 16.dp spacing.
 */
@Composable
fun MinesafNativeAdCard(
    slotKey: String,
    adsConfig: AdsConfig,
    isAdFree: Boolean,
    modifier: Modifier = Modifier,
    eligibilityState: AdEligibilityState = MinesafAdManager.adEligibilityState,
    onRemoveAdsClick: (() -> Unit)? = null
) {
    if (isAdFree || eligibilityState != AdEligibilityState.SHOW_ADS || !adsConfig.adsEnabled || !adsConfig.nativeEnabled) {
        LaunchedEffect(isAdFree, eligibilityState) {
            if (isAdFree || eligibilityState == AdEligibilityState.HIDE_ADS) MinesafNativeAdCache.clearAll()
        }
        return
    }

    val context = LocalContext.current
    val unitId = remember(adsConfig.nativeAdUnitId) {
        if (BuildConfig.DEBUG) AdsConfig.TEST_NATIVE_AD_UNIT_ID
        else adsConfig.nativeAdUnitId.trim().ifBlank { AdsConfig.TEST_NATIVE_AD_UNIT_ID }
    }
    val cacheKey = remember(slotKey, unitId) { "${slotKey}_$unitId" }
    var nativeAd by remember(cacheKey) { mutableStateOf(MinesafNativeAdCache.get(cacheKey)) }

    LaunchedEffect(cacheKey) {
        if (nativeAd != null) return@LaunchedEffect
        runCatching {
            val loader = AdLoader.Builder(context.applicationContext, unitId)
                .forNativeAd { loaded ->
                    MinesafNativeAdCache.put(cacheKey, loaded)
                    nativeAd = loaded
                }
                .withAdListener(object : AdListener() {
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        Log.w("MinesafNativeAd", "Native ad ($slotKey) load failed: ${error.message}")
                    }
                })
                .withNativeAdOptions(
                    NativeAdOptions.Builder()
                        .setAdChoicesPlacement(NativeAdOptions.ADCHOICES_TOP_RIGHT)
                        .build()
                )
                .build()
            loader.loadAd(AdRequest.Builder().build())
        }
    }

    val loadedAd = nativeAd ?: return

    val scheme = MaterialTheme.colorScheme
    val surfaceColor = scheme.surface.toArgb()
    val onSurfaceColor = scheme.onSurface.toArgb()
    val mutedColor = scheme.onSurfaceVariant.toArgb()
    val primaryColor = scheme.primary.toArgb()
    val onPrimaryColor = scheme.onPrimary.toArgb()
    val badgeBgColor = scheme.primaryContainer.toArgb()
    val badgeFgColor = scheme.onPrimaryContainer.toArgb()

    Column(
        modifier = modifier.fillMaxWidth()
    ) {
        // Strictly isolated Native Ad container — NO app promo buttons inside
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = scheme.surface,
            tonalElevation = 1.dp,
            shadowElevation = 3.dp,
            border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("native_ad_card_$slotKey")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                AndroidView(
                    factory = { ctx ->
                        createClassicNativeAdView(
                            context = ctx,
                            surfaceColor = surfaceColor,
                            onSurfaceColor = onSurfaceColor,
                            mutedColor = mutedColor,
                            primaryColor = primaryColor,
                            onPrimaryColor = onPrimaryColor,
                            badgeBgColor = badgeBgColor,
                            badgeFgColor = badgeFgColor
                        )
                    },
                    update = { adView ->
                        bindNativeAdView(adView, loadedAd)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Completely separate Go Ad-Free card outside NativeAdView (>= 16.dp spacing)
        if (onRemoveAdsClick != null) {
            Spacer(Modifier.height(16.dp))
            GoAdFreeStandaloneCard(
                slotKey = slotKey,
                onClick = onRemoveAdsClick
            )
        }
    }
}

private fun dpToPx(context: Context, dp: Int): Int {
    return TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        dp.toFloat(),
        context.resources.displayMetrics
    ).toInt()
}

private fun createClassicNativeAdView(
    context: Context,
    surfaceColor: Int,
    onSurfaceColor: Int,
    mutedColor: Int,
    primaryColor: Int,
    onPrimaryColor: Int,
    badgeBgColor: Int,
    badgeFgColor: Int
): NativeAdView {
    val root = NativeAdView(context).apply {
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        setBackgroundColor(surfaceColor)
        clipChildren = true
        clipToPadding = true
    }

    val container = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    // Attribution + AdChoices row inside NativeAdView bounds
    val attrRow = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dpToPx(context, 6)
        }
    }

    val adBadge = TextView(context).apply {
        text = "Ad"
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(badgeFgColor)
        background = GradientDrawable().apply {
            setColor(badgeBgColor)
            cornerRadius = dpToPx(context, 4).toFloat()
        }
        setPadding(dpToPx(context, 6), dpToPx(context, 2), dpToPx(context, 6), dpToPx(context, 2))
    }

    val spacer = android.view.View(context).apply {
        layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
    }

    val adChoicesView = AdChoicesView(context).apply {
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    attrRow.addView(adBadge)
    attrRow.addView(spacer)
    attrRow.addView(adChoicesView)

    val topRow = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

    val iconView = ImageView(context).apply {
        val sz = dpToPx(context, 44)
        layoutParams = LinearLayout.LayoutParams(sz, sz).apply {
            marginEnd = dpToPx(context, 10)
        }
        scaleType = ImageView.ScaleType.CENTER_CROP
    }

    val textCol = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    }

    val headlineView = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(onSurfaceColor)
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
    }

    val advertiserView = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        setTextColor(mutedColor)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }

    textCol.addView(headlineView)
    textCol.addView(advertiserView)

    topRow.addView(iconView)
    topRow.addView(textCol)

    val bodyView = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
        setTextColor(mutedColor)
        maxLines = 2
        ellipsize = TextUtils.TruncateAt.END
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dpToPx(context, 6)
        }
    }

    val mediaView = MediaView(context).apply {
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dpToPx(context, 160)
        ).apply {
            topMargin = dpToPx(context, 8)
        }
        visibility = android.view.View.GONE
    }

    val ctaButton = Button(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        isAllCaps = false
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(onPrimaryColor)
        background = GradientDrawable().apply {
            setColor(primaryColor)
            cornerRadius = dpToPx(context, 8).toFloat()
        }
        minHeight = dpToPx(context, 44)
        minimumHeight = dpToPx(context, 44)
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dpToPx(context, 10)
        }
    }

    container.addView(attrRow)
    container.addView(topRow)
    container.addView(bodyView)
    container.addView(mediaView)
    container.addView(ctaButton)
    root.addView(container)

    root.adChoicesView = adChoicesView
    root.iconView = iconView
    root.headlineView = headlineView
    root.advertiserView = advertiserView
    root.bodyView = bodyView
    root.mediaView = mediaView
    root.callToActionView = ctaButton

    return root
}

private fun bindNativeAdView(adView: NativeAdView, ad: NativeAd) {
    (adView.headlineView as? TextView)?.text = ad.headline.orEmpty()
    (adView.bodyView as? TextView)?.apply {
        val b = ad.body.orEmpty()
        text = b
        visibility = if (b.isBlank()) android.view.View.GONE else android.view.View.VISIBLE
    }
    (adView.advertiserView as? TextView)?.apply {
        val adv = ad.advertiser.orEmpty().ifBlank { ad.store.orEmpty() }
        text = adv
        visibility = if (adv.isBlank()) android.view.View.GONE else android.view.View.VISIBLE
    }
    (adView.iconView as? ImageView)?.apply {
        val drawable = ad.icon?.drawable
        if (drawable != null) {
            setImageDrawable(drawable)
            visibility = android.view.View.VISIBLE
        } else {
            visibility = android.view.View.GONE
        }
    }
    adView.mediaView?.apply {
        val mc = ad.mediaContent
        if (mc != null && (mc.hasVideoContent() || mc.mainImage != null)) {
            mediaContent = mc
            visibility = android.view.View.VISIBLE
        } else {
            visibility = android.view.View.GONE
        }
    }
    (adView.callToActionView as? Button)?.apply {
        val cta = ad.callToAction.orEmpty()
        text = cta.ifBlank { "Learn More" }
        visibility = if (cta.isBlank()) android.view.View.GONE else android.view.View.VISIBLE
    }
    // CRITICAL AdMob requirement: call setNativeAd LAST after all assets are populated
    adView.setNativeAd(ad)
}

/**
 * Smart space-aware AdMob slot using [BoxWithConstraints].
 * - Strictly renders nothing while eligibility is CHECKING or HIDE_ADS (Pro / Trial / Gifted users).
 * - Renders [MinesafNativeAdCard] (Mint Breeze styled card) when the slot has >= 300.dp width and >= 260.dp height.
 * - Falls back to [MinesafAdaptiveBannerAd] in compact or constrained slots so ads never overlap controls, inputs, or bottom navigation.
 */
@Composable
fun MinesafSpaceAwareAd(
    slotKey: String,
    adsConfig: AdsConfig,
    isAdFree: Boolean,
    eligibilityState: AdEligibilityState,
    modifier: Modifier = Modifier,
    preferCompactBanner: Boolean = false,
    onRemoveAdsClick: (() -> Unit)? = null
) {
    if (isAdFree || eligibilityState != AdEligibilityState.SHOW_ADS || !adsConfig.adsEnabled) return

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth()
    ) {
        val useNativeCard = !preferCompactBanner &&
            maxWidth >= 300.dp &&
            maxHeight >= 260.dp &&
            adsConfig.nativeEnabled

        if (useNativeCard) {
            MinesafNativeAdCard(
                slotKey = slotKey,
                adsConfig = adsConfig,
                isAdFree = isAdFree,
                eligibilityState = eligibilityState
            )
        } else if (adsConfig.bannerEnabled) {
            MinesafAdaptiveBannerAd(
                slotKey = slotKey,
                adsConfig = adsConfig,
                isAdFree = isAdFree,
                eligibilityState = eligibilityState,
                onRemoveAdsClick = onRemoveAdsClick
            )
        }
    }
}

