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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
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
    modifier: Modifier = Modifier,
    onRemoveAdsClick: (() -> Unit)? = null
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

    val scheme = MaterialTheme.colorScheme
    val surfaceColor = scheme.surface.toArgb()
    val onSurfaceColor = scheme.onSurface.toArgb()
    val mutedColor = scheme.onSurfaceVariant.toArgb()
    val primaryColor = scheme.primary.toArgb()
    val onPrimaryColor = scheme.onPrimary.toArgb()
    val badgeBgColor = scheme.primaryContainer.toArgb()
    val badgeFgColor = scheme.onPrimaryContainer.toArgb()

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = scheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("native_ad_card_$slotKey")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = scheme.secondaryContainer
                ) {
                    Text(
                        text = "Sponsored",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = scheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                if (onRemoveAdsClick != null) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = scheme.primaryContainer.copy(alpha = 0.75f),
                        border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.30f)),
                        modifier = Modifier
                            .heightIn(min = 32.dp)
                            .clickable(role = Role.Button, onClick = onRemoveAdsClick)
                            .testTag("remove_ads_btn_$slotKey")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WorkspacePremium,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Remove Ads",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = scheme.primary
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                } else {
                    Text(
                        text = "Go Ad-Free in Plans",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant
                    )
                }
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

            if (onRemoveAdsClick != null) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = scheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, scheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable(role = Role.Button, onClick = onRemoveAdsClick)
                        .testTag("go_ad_free_row_$slotKey")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WorkspacePremium,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Go Ad-Free →",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = scheme.primary
                            )
                        }
                        Text(
                            text = "Go Pro for 100% ad-free tools & higher daily AI limits",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = scheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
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
