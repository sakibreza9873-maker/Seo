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
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.core.AdPlacement
import com.example.data.model.AdsConfig
import com.example.ui.theme.LocalMinesafDarkTheme
import com.example.ui.theme.minesafGlassBorderBrush
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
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
    modifier: Modifier = Modifier
) {
    if (isAdFree || !adsConfig.adsEnabled || !adsConfig.bannerEnabled) return

    val context = LocalContext.current
    val unitId = remember(adsConfig.bannerAdUnitId) {
        adsConfig.bannerAdUnitId.trim().ifBlank { AdsConfig.TEST_BANNER_AD_UNIT_ID }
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

    DisposableEffect(adView) {
        onDispose {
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
 * Clean, cached AdMob Native Ad card designed to blend respectfully into Minesaf's Classic card layout.
 * - Uses [MinesafNativeAdCache] keyed by [slotKey] to avoid re-loading ads on LazyColumn scroll.
 * - Renders nothing for paid Ad-Free subscribers or when Native Ads are disabled in Admin Panel.
 */
@Composable
fun MinesafNativeAdCard(
    slotKey: String,
    adsConfig: AdsConfig,
    isAdFree: Boolean,
    modifier: Modifier = Modifier
) {
    if (isAdFree || !adsConfig.adsEnabled || !adsConfig.nativeEnabled) {
        LaunchedEffect(isAdFree) {
            if (isAdFree) MinesafNativeAdCache.clearAll()
        }
        return
    }

    val context = LocalContext.current
    val unitId = remember(adsConfig.nativeAdUnitId) {
        adsConfig.nativeAdUnitId.trim().ifBlank { AdsConfig.TEST_NATIVE_AD_UNIT_ID }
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

    val surfaceColor = MaterialTheme.colorScheme.surface.toArgb()
    val onSurfaceColor = MaterialTheme.colorScheme.onSurface.toArgb()
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant.toArgb()
    val primaryColor = MaterialTheme.colorScheme.primary.toArgb()
    val onPrimaryColor = MaterialTheme.colorScheme.onPrimary.toArgb()
    val badgeBgColor = MaterialTheme.colorScheme.secondaryContainer.toArgb()
    val badgeFgColor = MaterialTheme.colorScheme.onSecondaryContainer.toArgb()

    val isDark = LocalMinesafDarkTheme.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, minesafGlassBorderBrush(isDark)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("native_ad_card_$slotKey")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        text = "Sponsored",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Text(
                    text = "Go Ad-Free in Plans",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box(modifier = Modifier.fillMaxWidth()) {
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
    }

    val container = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }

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

    val headlineRow = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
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
        setPadding(dpToPx(context, 5), dpToPx(context, 1), dpToPx(context, 5), dpToPx(context, 1))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            marginEnd = dpToPx(context, 6)
        }
    }

    val headlineView = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(onSurfaceColor)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
    }

    val advertiserView = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        setTextColor(mutedColor)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
    }

    headlineRow.addView(adBadge)
    headlineRow.addView(headlineView)
    textCol.addView(headlineRow)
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

    val ctaButton = Button(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
        isAllCaps = false
        setTypeface(typeface, Typeface.BOLD)
        setTextColor(onPrimaryColor)
        background = GradientDrawable().apply {
            setColor(primaryColor)
            cornerRadius = dpToPx(context, 8).toFloat()
        }
        minHeight = dpToPx(context, 42)
        minimumHeight = dpToPx(context, 42)
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dpToPx(context, 8)
        }
    }

    container.addView(topRow)
    container.addView(bodyView)
    container.addView(ctaButton)
    root.addView(container)

    root.iconView = iconView
    root.headlineView = headlineView
    root.advertiserView = advertiserView
    root.bodyView = bodyView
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
    (adView.callToActionView as? Button)?.apply {
        val cta = ad.callToAction.orEmpty()
        text = cta.ifBlank { "Learn More" }
        visibility = if (cta.isBlank()) android.view.View.GONE else android.view.View.VISIBLE
    }
    adView.setNativeAd(ad)
}
