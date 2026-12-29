package com.example.core

import android.app.Activity
import android.content.Context
import android.util.Log
import com.example.data.model.AdsConfig
import com.example.ui.components.MinesafNativeAdCache
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

enum class AdPlacement {
    APP_OPEN,
    STUDIO_FOOTER_BANNER,
    PLANS_FOOTER_BANNER,
    PROJECTS_FOOTER_BANNER,
    PROJECTS_NATIVE_INLINE,
    GENERATE_REWARDED,
    POST_GENERATION_INTERSTITIAL,
    TOOLS_TRANSITION_INTERSTITIAL
}

/**
 * Centralized Google Mobile Ads (AdMob) manager for Minesaf AI.
 * - Uses official Google Test Ad Unit IDs by default and syncs live overrides from `app_config/ads`.
 * - Immediately bypasses ALL ad formats while AdEligibilityState != SHOW_ADS.
 * - Safe in offline / Robolectric / no-Play-Services environments: never blocks core app features.
 */
object MinesafAdManager {
    private const val TAG = "MinesafAdManager"
    private const val APP_OPEN_MAX_AGE_MS = 4 * 60 * 60 * 1000L // 4 hours per AdMob policy

    private val initialized = AtomicBoolean(false)

    @Volatile
    var config: AdsConfig = AdsConfig()
        private set

    @Volatile
    var isAdFreeUser: Boolean = false
        private set

    @Volatile
    var adEligibilityState: AdEligibilityState = AdEligibilityState.CHECKING
        private set

    @Volatile
    private var appContext: Context? = null

    // Cached full-screen ad instances
    @Volatile
    private var appOpenAd: AppOpenAd? = null

    @Volatile
    private var appOpenLoadedAtMs: Long = 0L

    @Volatile
    private var isLoadingAppOpen: Boolean = false

    @Volatile
    private var isShowingFullScreenAd: Boolean = false

    @Volatile
    private var lastAppOpenShownMs: Long = 0L

    @Volatile
    private var rewardedAd: RewardedAd? = null

    @Volatile
    private var isLoadingRewarded: Boolean = false

    @Volatile
    private var interstitialAd: InterstitialAd? = null

    @Volatile
    private var isLoadingInterstitial: Boolean = false

    @Volatile
    private var lastInterstitialShownMs: Long = 0L

    val shouldServeAds: Boolean
        get() = config.adsEnabled &&
            adEligibilityState == AdEligibilityState.SHOW_ADS &&
            !isAdFreeUser

    private val initScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun initialize(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        if (adEligibilityState != AdEligibilityState.SHOW_ADS || !config.adsEnabled) return
        if (!initialized.compareAndSet(false, true)) return
        initScope.launch {
            sanitizeCorruptVariationsSeedFiles(ctx)
            runCatching {
                MobileAds.initialize(ctx) {
                    Log.d(TAG, "Google Mobile Ads SDK initialized.")
                    initScope.launch {
                        withContext(Dispatchers.Main) {
                            if (shouldServeAds) {
                                preloadAll(ctx)
                            } else {
                                clearCachedAds()
                            }
                        }
                    }
                }
            }.onFailure { err ->
                Log.w(TAG, "MobileAds initialization skipped: ${err.localizedMessage}")
            }
        }
    }

    private fun sanitizeCorruptVariationsSeedFiles(ctx: Context) {
        runCatching {
            val webViewDir = File(ctx.dataDir, "app_webview")
            if (webViewDir.isDirectory) {
                webViewDir.listFiles()?.forEach { f ->
                    if (f.isFile && f.name.startsWith("variations_seed") && f.length() == 0L) {
                        f.delete()
                    }
                }
            }
        }
    }

    fun updateState(context: Context, newConfig: AdsConfig, adFree: Boolean) {
        updateState(
            context = context,
            newConfig = newConfig,
            eligibilityState = if (adFree) AdEligibilityState.HIDE_ADS else AdEligibilityState.SHOW_ADS
        )
    }

    fun updateState(
        context: Context,
        newConfig: AdsConfig,
        eligibilityState: AdEligibilityState
    ) {
        val ctx = context.applicationContext
        appContext = ctx
        val unitIdsChanged = config.appOpenAdUnitId != newConfig.appOpenAdUnitId ||
            config.rewardedAdUnitId != newConfig.rewardedAdUnitId ||
            config.interstitialAdUnitId != newConfig.interstitialAdUnitId

        config = newConfig
        adEligibilityState = eligibilityState
        isAdFreeUser = eligibilityState == AdEligibilityState.HIDE_ADS

        if (!shouldServeAds) {
            clearCachedAds()
            return
        }

        if (!initialized.get()) {
            initialize(ctx)
            return
        }

        if (unitIdsChanged) {
            clearCachedAds()
        }
        preloadAll(ctx)
    }

    fun clearCachedAds() {
        appOpenAd = null
        appOpenLoadedAtMs = 0L
        rewardedAd = null
        interstitialAd = null
        runCatching { MinesafNativeAdCache.clearAll() }
    }

    fun preloadAll(context: Context? = appContext) {
        val ctx = context?.applicationContext ?: return
        if (!shouldServeAds) return
        if (config.appOpenEnabled) preloadAppOpen(ctx)
        if (config.rewardedEnabled) preloadRewarded(ctx)
        if (config.interstitialEnabled) preloadInterstitial(ctx)
    }

    // --- 1. App Open Ad (Launch / Resume) ---
    fun preloadAppOpen(context: Context? = appContext) {
        val ctx = context?.applicationContext ?: return
        if (!shouldServeAds || !config.appOpenEnabled) return
        if (isLoadingAppOpen || isAppOpenFresh()) return

        val unitId = config.appOpenAdUnitId.trim().ifBlank { AdsConfig.TEST_APP_OPEN_AD_UNIT_ID }
        isLoadingAppOpen = true
        runCatching {
            AppOpenAd.load(
                ctx,
                unitId,
                AdRequest.Builder().build(),
                object : AppOpenAd.AppOpenAdLoadCallback() {
                    override fun onAdLoaded(ad: AppOpenAd) {
                        appOpenAd = ad
                        appOpenLoadedAtMs = System.currentTimeMillis()
                        isLoadingAppOpen = false
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        isLoadingAppOpen = false
                        Log.w(TAG, "AppOpen failed to load: ${error.message}")
                    }
                }
            )
        }.onFailure {
            isLoadingAppOpen = false
        }
    }

    private fun isAppOpenFresh(): Boolean {
        return appOpenAd != null && (System.currentTimeMillis() - appOpenLoadedAtMs) < APP_OPEN_MAX_AGE_MS
    }

    fun showAppOpenIfAvailable(activity: Activity, forceInitialLaunch: Boolean = false) {
        if (!shouldServeAds || !config.appOpenEnabled) return
        if (isShowingFullScreenAd) return
        if (activity.isFinishing || activity.isDestroyed) return

        val now = System.currentTimeMillis()
        val cooldownMs = config.appOpenCooldownSec.coerceIn(15, 3600) * 1000L
        if (!forceInitialLaunch && lastAppOpenShownMs > 0L && (now - lastAppOpenShownMs) < cooldownMs) {
            return
        }

        val ad = appOpenAd
        if (ad == null || !isAppOpenFresh()) {
            appOpenAd = null
            preloadAppOpen(activity.applicationContext)
            return
        }

        isShowingFullScreenAd = true
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                appOpenAd = null
                isShowingFullScreenAd = false
                lastAppOpenShownMs = System.currentTimeMillis()
                preloadAppOpen(activity.applicationContext)
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                appOpenAd = null
                isShowingFullScreenAd = false
                preloadAppOpen(activity.applicationContext)
            }

            override fun onAdShowedFullScreenContent() {
                lastAppOpenShownMs = System.currentTimeMillis()
            }
        }
        runCatching {
            ad.show(activity)
        }.onFailure {
            appOpenAd = null
            isShowingFullScreenAd = false
        }
    }

    // --- 2. Rewarded Ad (Free User Generate Action) ---
    fun preloadRewarded(context: Context? = appContext) {
        val ctx = context?.applicationContext ?: return
        if (!shouldServeAds || !config.rewardedEnabled) return
        if (isLoadingRewarded || rewardedAd != null) return

        val unitId = config.rewardedAdUnitId.trim().ifBlank { AdsConfig.TEST_REWARDED_AD_UNIT_ID }
        isLoadingRewarded = true
        runCatching {
            RewardedAd.load(
                ctx,
                unitId,
                AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        rewardedAd = ad
                        isLoadingRewarded = false
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        rewardedAd = null
                        isLoadingRewarded = false
                        Log.w(TAG, "Rewarded failed to load: ${error.message}")
                    }
                }
            )
        }.onFailure {
            isLoadingRewarded = false
        }
    }

    /**
     * For paid subscribers (or when ads are disabled), invokes [onUnlocked] immediately.
     * For free users, displays a Rewarded Ad and invokes [onUnlocked] upon earning the reward.
     * If an ad fails to load/fill (e.g. offline/no-inventory), gracefully proceeds so local SEO generation is never dead-ended.
     */
    fun showRewardedForGeneration(
        activity: Activity?,
        onStatusMessage: (String) -> Unit = {},
        onUnlocked: () -> Unit
    ) {
        if (!shouldServeAds || !config.rewardedEnabled || activity == null || activity.isFinishing || activity.isDestroyed) {
            onUnlocked()
            return
        }
        if (isShowingFullScreenAd) {
            onUnlocked()
            return
        }

        val readyAd = rewardedAd
        if (readyAd != null) {
            presentRewardedAd(activity, readyAd, onStatusMessage, onUnlocked)
            return
        }

        // Load on-demand once; if it fails to fill, proceed gracefully without blocking local SEO generation
        val unitId = config.rewardedAdUnitId.trim().ifBlank { AdsConfig.TEST_REWARDED_AD_UNIT_ID }
        onStatusMessage("Loading short ad to unlock SEO generation...")
        runCatching {
            RewardedAd.load(
                activity.applicationContext,
                unitId,
                AdRequest.Builder().build(),
                object : RewardedAdLoadCallback() {
                    override fun onAdLoaded(ad: RewardedAd) {
                        rewardedAd = ad
                        if (!activity.isFinishing && !activity.isDestroyed) {
                            presentRewardedAd(activity, ad, onStatusMessage, onUnlocked)
                        } else {
                            onUnlocked()
                        }
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        Log.w(TAG, "On-demand rewarded ad unavailable (${error.message}); proceeding cleanly.")
                        onUnlocked()
                    }
                }
            )
        }.onFailure {
            onUnlocked()
        }
    }

    private fun presentRewardedAd(
        activity: Activity,
        ad: RewardedAd,
        onStatusMessage: (String) -> Unit,
        onUnlocked: () -> Unit
    ) {
        var rewardEarned = false
        rewardedAd = null
        isShowingFullScreenAd = true

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                isShowingFullScreenAd = false
                preloadRewarded(activity.applicationContext)
                if (rewardEarned) {
                    onUnlocked()
                } else {
                    onStatusMessage("Watch the full ad to unlock generation — or upgrade to an Ad-Free plan.")
                }
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                isShowingFullScreenAd = false
                preloadRewarded(activity.applicationContext)
                onUnlocked()
            }
        }

        runCatching {
            ad.show(activity) {
                rewardEarned = true
            }
        }.onFailure {
            isShowingFullScreenAd = false
            onUnlocked()
        }
    }

    // --- 3. Interstitial Ad (Clean Full-Screen Transitions with Cooldown) ---
    fun preloadInterstitial(context: Context? = appContext) {
        val ctx = context?.applicationContext ?: return
        if (!shouldServeAds || !config.interstitialEnabled) return
        if (isLoadingInterstitial || interstitialAd != null) return

        val unitId = config.interstitialAdUnitId.trim().ifBlank { AdsConfig.TEST_INTERSTITIAL_AD_UNIT_ID }
        isLoadingInterstitial = true
        runCatching {
            InterstitialAd.load(
                ctx,
                unitId,
                AdRequest.Builder().build(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        interstitialAd = ad
                        isLoadingInterstitial = false
                    }

                    override fun onAdFailedToLoad(error: LoadAdError) {
                        interstitialAd = null
                        isLoadingInterstitial = false
                        Log.w(TAG, "Interstitial failed to load: ${error.message}")
                    }
                }
            )
        }.onFailure {
            isLoadingInterstitial = false
        }
    }

    fun showInterstitialIfReady(
        activity: Activity?,
        @Suppress("UNUSED_PARAMETER") placement: AdPlacement,
        onComplete: () -> Unit
    ) {
        if (!shouldServeAds || !config.interstitialEnabled || activity == null || activity.isFinishing || activity.isDestroyed) {
            onComplete()
            return
        }
        if (isShowingFullScreenAd) {
            onComplete()
            return
        }

        val now = System.currentTimeMillis()
        val cooldownMs = config.interstitialCooldownSec.coerceIn(15, 1800) * 1000L
        if (lastInterstitialShownMs > 0L && (now - lastInterstitialShownMs) < cooldownMs) {
            onComplete()
            return
        }

        val ad = interstitialAd
        if (ad == null) {
            preloadInterstitial(activity.applicationContext)
            onComplete()
            return
        }

        interstitialAd = null
        isShowingFullScreenAd = true
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                isShowingFullScreenAd = false
                lastInterstitialShownMs = System.currentTimeMillis()
                preloadInterstitial(activity.applicationContext)
                onComplete()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                isShowingFullScreenAd = false
                preloadInterstitial(activity.applicationContext)
                onComplete()
            }

            override fun onAdShowedFullScreenContent() {
                lastInterstitialShownMs = System.currentTimeMillis()
            }
        }

        runCatching {
            ad.show(activity)
        }.onFailure {
            isShowingFullScreenAd = false
            onComplete()
        }
    }
}
