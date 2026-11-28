package com.example.core

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Clean, modular ad-slot architecture prepared for future monetization.
 * Currently disabled (adsEnabled = false) so zero active ads are rendered or loaded.
 */
enum class AdPlacement {
    STUDIO_FOOTER_BANNER,
    PROJECTS_INLINE_BANNER,
    PLANS_FOOTER_BANNER,
    POST_GENERATION_INTERSTITIAL
}

interface AdManager {
    val adsEnabled: Boolean
    fun preload(placement: AdPlacement)
    fun showInterstitialIfReady(placement: AdPlacement, onDismiss: () -> Unit)
}

object NoOpAdManager : AdManager {
    override val adsEnabled: Boolean = false
    override fun preload(placement: AdPlacement) {
        // Intentionally no-op until ads are activated in a future release.
    }

    override fun showInterstitialIfReady(placement: AdPlacement, onDismiss: () -> Unit) {
        onDismiss()
    }
}

object MinesafAds {
    @Volatile
    var manager: AdManager = NoOpAdManager
}

@Composable
fun AdSlotPlaceholder(
    @Suppress("UNUSED_PARAMETER") placement: AdPlacement,
    @Suppress("UNUSED_PARAMETER") modifier: Modifier = Modifier
) {
    if (!MinesafAds.manager.adsEnabled) return
    // Future ad network banner composable mounts here when enabled.
}
