package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.AddCircle
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.AdGateManager
import com.example.core.AdPlacement
import com.example.core.AiModelManagerSync
import com.example.core.AppIntegrityGuard
import com.example.core.BillingEvent
import com.example.core.BillingVerificationManager
import com.example.core.DeviceUtils
import com.example.core.FestivalThemeManager
import com.example.core.MinesafAdManager
import com.example.core.NoteAudioAndDictationManager
import com.example.core.OrderNotificationHelper
import com.example.core.SessionSecurityManager
import com.example.core.SkripzoFirebaseMessagingService
import com.example.core.SkripzoStoriesManager
import com.example.core.SkripzoTtsManager
import com.example.core.SupportSettingsManager
import com.example.core.ToolAccessDecision
import com.example.core.PlansHelpGuideManager
import com.example.core.ToolConfigManager
import com.example.core.TranscriptApiFailoverManager
import com.example.core.UploadReminderScheduler
import com.example.core.configureAppCheck
import com.example.core.isFirebaseInitialized
import com.example.data.ai.StudioUtilityToolId
import com.example.data.local.CachedSessionStore
import com.example.data.local.PreferencesRepository
import com.example.data.local.ScriptNoteEntity
import com.example.data.local.UserAppPreferences
import com.example.data.remote.MinesafFirestoreRepository
import com.google.firebase.firestore.FirebaseFirestore
import java.util.UUID
import com.example.teleprompter.TeleprompterOverlayManager
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.performGoogleSignOut
import com.example.ui.components.FestivalGreetingPopupDialog
import com.example.ui.components.GlobalThemeBackground
import com.example.ui.components.MinesafGradientButton
import com.example.ui.components.MinesafObsidianBackdrop
import com.example.ui.components.NotificationsBottomSheet
import com.example.ui.components.PromoPopupDialog
import com.example.ui.components.SecurityLockScreen
import com.example.ui.components.SkripzoBottomTabKey
import com.example.ui.components.SkripzoSharedBottomBar
import com.example.ui.components.ToolMaintenanceDialog
import com.example.ui.components.minesafGlassTextFieldColors
import com.example.ui.notes.ScriptNotesWorkspace
import com.example.ui.plans.PlansScreen
import com.example.ui.profile.ProfileScreen
import com.example.ui.splash.MinesafSplashScreen
import com.example.ui.studio.FeedPreviewScreen
import com.example.ui.studio.MediaExtractorScreen
import com.example.ui.studio.OfflineLocalStudioScreen
import com.example.ui.studio.FullScreenUtilityToolWorkspace
import com.example.ui.studio.STUDIO_TOOLS
import com.example.ui.studio.StudioHubScreen
import com.example.ui.studio.StudioScreen
import com.example.ui.studio.StudioToolTarget
import com.example.ui.studio.UploadReminderScreen
import com.example.ui.stories.StoryViewerOverlay
import com.example.ui.teleprompter.TeleprompterScreen
import com.example.ui.theme.LocalMinesafDarkTheme
import com.example.ui.theme.MinesafTheme
import com.example.ui.theme.minesafGlassBorderBrush
import com.example.ui.theme.minesafGlassSurfaceColor
import com.example.ui.theme.minesafGlowUnderlineBrush
import com.example.ui.theme.minesafNavPillRimBrush
import com.example.ui.theme.minesafSpecularTopHighlight
import com.example.ui.theme.rememberSkripzoReducedMotion
import com.example.ui.tools.ToolsScreen
import com.example.viewmodel.AuthGateState
import com.example.viewmodel.AuthViewModel
import com.example.viewmodel.MinesafMainViewModel
import com.example.viewmodel.StudioWizardStep
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

private enum class MainTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    STUDIO("studio", "Studio", Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    CREATE("create", "Create", Icons.Filled.AddCircle, Icons.Outlined.AddCircle),
    PLANS("plans", "Plans", Icons.Filled.WorkspacePremium, Icons.Outlined.WorkspacePremium),
    ACCOUNT("account", "Account", Icons.Filled.Person, Icons.Outlined.Person)
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {

    private var wasBackgrounded: Boolean = false
    private val pendingDeepLinkTarget = androidx.compose.runtime.mutableStateOf<String?>(null)
    private val pendingReferralCode = androidx.compose.runtime.mutableStateOf<String?>(null)
    private val pendingToolDeepLinkId = androidx.compose.runtime.mutableStateOf<String?>(null)

    private fun parseIncomingDeepLink(incomingIntent: Intent?) {
        val fcmDeepLink = incomingIntent?.getStringExtra("deepLink")?.trim().orEmpty()
        val uri = incomingIntent?.data ?: fcmDeepLink.takeIf { it.isNotBlank() }?.let { runCatching { Uri.parse(it) }.getOrNull() } ?: return
        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host?.lowercase().orEmpty()
        val path = uri.path.orEmpty().lowercase()
        val segments = uri.pathSegments.orEmpty().map { it.trim() }.filter { it.isNotBlank() }

        val referralFromQuery = uri.getQueryParameter("code")
            ?: uri.getQueryParameter("ref")
            ?: uri.getQueryParameter("referral")
        when {
            scheme == "skripzo" && host == "referral" -> {
                val code = referralFromQuery?.trim().orEmpty().ifBlank { segments.firstOrNull().orEmpty() }
                if (code.isNotBlank()) pendingReferralCode.value = code.filter { it.isLetterOrDigit() }.take(16)
            }
            scheme == "skripzo" && host == "tool" -> {
                val toolId = segments.firstOrNull().orEmpty().ifBlank { uri.getQueryParameter("id").orEmpty() }
                if (toolId.isNotBlank()) pendingToolDeepLinkId.value = toolId.lowercase()
            }
            (scheme == "https" || scheme == "http") && host == "minesaf.in" && path.startsWith("/skripzo") -> {
                val subPath = segments.dropWhile { it.equals("skripzo", ignoreCase = true) }
                when (subPath.firstOrNull()?.lowercase()) {
                    "referral", "refer", "invite" -> {
                        val code = referralFromQuery?.trim().orEmpty().ifBlank { subPath.getOrNull(1).orEmpty() }
                        if (code.isNotBlank()) pendingReferralCode.value = code.filter { it.isLetterOrDigit() }.take(16)
                    }
                    "tool", "tools" -> {
                        val toolId = subPath.getOrNull(1).orEmpty().ifBlank { uri.getQueryParameter("id").orEmpty() }
                        if (toolId.isNotBlank()) pendingToolDeepLinkId.value = toolId.lowercase()
                    }
                    else -> {
                        if (!referralFromQuery.isNullOrBlank()) {
                            pendingReferralCode.value = referralFromQuery.trim().filter { it.isLetterOrDigit() }.take(16)
                        }
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // CRITICAL: Configure Firebase App Check BEFORE setContent or any Firebase SDK calls
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        val integrityResult = AppIntegrityGuard.check(applicationContext)
        FestivalThemeManager.initializeFromLocalCache(applicationContext)
        AiModelManagerSync.initializeFromLocalCache(applicationContext)
        ToolConfigManager.initializeFromLocalCache(applicationContext)
        PlansHelpGuideManager.initializeFromLocalCache(applicationContext)
        OrderNotificationHelper.ensureChannel(applicationContext)
        pendingDeepLinkTarget.value = intent?.getStringExtra(UploadReminderScheduler.EXTRA_NAV_TARGET)
        parseIncomingDeepLink(intent)

        val prefsRepository = PreferencesRepository(applicationContext)

        setContent {
            val appPrefs by prefsRepository.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = UserAppPreferences()
            )
            val festivalThemeState by FestivalThemeManager.themeState.collectAsStateWithLifecycle()
            val deepLink by pendingDeepLinkTarget
            val refDeepLink by pendingReferralCode
            val toolDeepLink by pendingToolDeepLinkId
            MinesafTheme(themeMode = appPrefs.themeMode) {
                GlobalThemeBackground(themeState = festivalThemeState) {
                    MinesafObsidianBackdrop {
                        if (!integrityResult.isValid) {
                            SecurityLockScreen(
                                message = integrityResult.message,
                                reasonCode = integrityResult.reasonCode
                            )
                        } else {
                            MinesafAppRoot(
                                prefsRepository = prefsRepository,
                                pendingNavTarget = deepLink,
                                onConsumeNavTarget = { pendingDeepLinkTarget.value = null },
                                pendingReferralCode = refDeepLink,
                                onConsumeReferralCode = { pendingReferralCode.value = null },
                                pendingToolDeepLinkId = toolDeepLink,
                                onConsumeToolDeepLink = { pendingToolDeepLinkId.value = null }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (wasBackgrounded) {
            wasBackgrounded = false
            if (MinesafAdManager.adEligibilityState == com.example.core.AdEligibilityState.SHOW_ADS) {
                MinesafAdManager.showAppOpenIfAvailable(this, forceInitialLaunch = false)
            }
        }
    }

    override fun onResume() {
        super.onResume()
    }

    override fun onPause() {
        super.onPause()
        // Immediately stop & release SpeechRecognizer / MediaRecorder so Android's mic indicator turns off cleanly
        if (!isChangingConfigurations) {
            SkripzoTtsManager.stop()
            NoteAudioAndDictationManager.releaseAll(discardActiveMemoRecording = false)
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            wasBackgrounded = true
            SkripzoTtsManager.stop()
            NoteAudioAndDictationManager.releaseAll(discardActiveMemoRecording = false)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (!isChangingConfigurations) {
            SkripzoTtsManager.shutdown()
            NoteAudioAndDictationManager.releaseAll(discardActiveMemoRecording = true)
            TeleprompterOverlayManager.hideOverlay()
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasExtra("FIREBASE_APPCHECK_DEBUG_TOKEN")) {
            configureAppCheck(this, intent)
        }
        intent.getStringExtra(UploadReminderScheduler.EXTRA_NAV_TARGET)?.let { target ->
            pendingDeepLinkTarget.value = target
        }
        parseIncomingDeepLink(intent)
    }
}

private tailrec fun Context.findMainActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findMainActivity()
    else -> null
}

@Composable
private fun MinesafAppRoot(
    prefsRepository: PreferencesRepository,
    pendingNavTarget: String? = null,
    onConsumeNavTarget: () -> Unit = {},
    pendingReferralCode: String? = null,
    onConsumeReferralCode: () -> Unit = {},
    pendingToolDeepLinkId: String? = null,
    onConsumeToolDeepLink: () -> Unit = {}
) {
    val context = LocalContext.current
    val firebaseReady = remember(context) { isFirebaseInitialized(context) }
    if (!firebaseReady) {
        OfflineLocalStudioScreen()
        return
    }

    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val authViewModel: AuthViewModel = viewModel(
        factory = AuthViewModel.provideFactory(context)
    )
    val gateState by authViewModel.gateState.collectAsStateWithLifecycle()
    val currentUser by remember { Firebase.auth.authStateFlow() }
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var autoSignInAttempted by rememberSaveable { mutableStateOf(false) }
    // Fast, non-blocking branded splash (~260ms) while instant local session check runs at t=0
    var showLaunchSplash by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(260L)
        showLaunchSplash = false
    }

    // Only attempt silent CredentialManager auto-sign-in when there is NO active Firebase session.
    // Already logged-in users route straight into Studio after the quick splash with silent background sync.
    LaunchedEffect(Unit) {
        if (!autoSignInAttempted && Firebase.auth.currentUser == null) {
            autoSignInAttempted = true
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { user ->
                    authViewModel.evaluateAuthenticatedSession(user, silentBackground = true)
                },
                onUnauthenticated = {
                    authViewModel.onSignedOut()
                },
                scope = scope
            )
        }
    }

    LaunchedEffect(currentUser?.uid) {
        val user = currentUser
        if (user == null) {
            if (gateState !is AuthGateState.Unauthenticated) {
                authViewModel.onSignedOut()
            }
        } else if (gateState is AuthGateState.Unauthenticated) {
            authViewModel.evaluateAuthenticatedSession(user, silentBackground = false)
        }
    }

    val handleSignOut: () -> Unit = {
        com.example.core.EntitlementCache.clear(context)
        MinesafAdManager.updateState(context, MinesafAdManager.config, com.example.core.AdEligibilityState.CHECKING)
        performGoogleSignOut(
            credentialManager = credentialManager,
            scope = scope,
            onSignOutComplete = { authViewModel.onSignedOut() }
        )
    }

    val sessionStore = remember(context) { CachedSessionStore(context) }
    val firestoreRepo = remember(context) {
        val db = runCatching {
            FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))
        }.getOrElse { FirebaseFirestore.getInstance() }
        MinesafFirestoreRepository(db)
    }
    val appPrefs by prefsRepository.preferencesFlow.collectAsStateWithLifecycle(
        initialValue = UserAppPreferences()
    )
    val readyState = gateState as? AuthGateState.Ready
    val readyUid = readyState?.uid.orEmpty()

    val routeTarget = when {
        showLaunchSplash || gateState is AuthGateState.CheckingProfile -> "splash"
        readyState != null -> "ready_$readyUid"
        else -> "auth"
    }

    val reducedMotion = rememberSkripzoReducedMotion()
    Crossfade(
        targetState = routeTarget,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 220),
        label = "minesaf_root_route"
    ) { target ->
        when {
            target == "splash" -> {
                MinesafSplashScreen(loadingLabel = "Loading...")
            }
            target.startsWith("ready_") -> {
                val readyUid = target.removePrefix("ready_")
                key(readyUid) {
                    MinesafAuthenticatedShell(
                        uid = readyUid,
                        prefsRepository = prefsRepository,
                        pendingNavTarget = pendingNavTarget,
                        onConsumeNavTarget = onConsumeNavTarget,
                        pendingReferralCode = pendingReferralCode,
                        onConsumeReferralCode = onConsumeReferralCode,
                        pendingToolDeepLinkId = pendingToolDeepLinkId,
                        onConsumeToolDeepLink = onConsumeToolDeepLink,
                        onSignOut = handleSignOut,
                        onAccountBlocked = { email, reason ->
                            authViewModel.forceAccountBlocked(email, reason)
                        }
                    )
                }
            }
            else -> {
                AuthScreen(
                    authViewModel = authViewModel,
                    onSignOutRequested = handleSignOut
                )
            }
        }
    }
}

@Composable
private fun MinesafAuthenticatedShell(
    uid: String,
    prefsRepository: PreferencesRepository,
    pendingNavTarget: String? = null,
    onConsumeNavTarget: () -> Unit = {},
    pendingReferralCode: String? = null,
    onConsumeReferralCode: () -> Unit = {},
    pendingToolDeepLinkId: String? = null,
    onConsumeToolDeepLink: () -> Unit = {},
    onSignOut: () -> Unit,
    onAccountBlocked: (email: String, reason: String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val shellScope = rememberCoroutineScope()
    val mainViewModel: MinesafMainViewModel = viewModel(
        key = "minesaf_vm_$uid",
        factory = MinesafMainViewModel.provideFactory(context, uid)
    )

    val promoConfig by mainViewModel.promoConfig.collectAsStateWithLifecycle()
    val showPromoPopup by mainViewModel.showPromoPopup.collectAsStateWithLifecycle()
    val showNewUserReferralPopup by mainViewModel.showNewUserReferralPopup.collectAsStateWithLifecycle()
    val toastMessage by mainViewModel.toastMessage.collectAsStateWithLifecycle()
    val errorBanner by mainViewModel.errorBanner.collectAsStateWithLifecycle()
    val notifications by mainViewModel.notifications.collectAsStateWithLifecycle()
    val plansConfig by mainViewModel.plansConfig.collectAsStateWithLifecycle()
    val isProcessingCommerce by mainViewModel.isProcessingCommerce.collectAsStateWithLifecycle()
    val adsConfig by mainViewModel.adsConfig.collectAsStateWithLifecycle()
    val studioControls by mainViewModel.studioControls.collectAsStateWithLifecycle()
    val adminState by mainViewModel.adminState.collectAsStateWithLifecycle()
    val myPaymentRecords by mainViewModel.myPaymentRecords.collectAsStateWithLifecycle()
    val isAdFreeUser by mainViewModel.isAdFreeUser.collectAsStateWithLifecycle()
    val userProfile by mainViewModel.userProfile.collectAsStateWithLifecycle()
    val studioState by mainViewModel.studioState.collectAsStateWithLifecycle()
    val scriptNotes by mainViewModel.scriptNotes.collectAsStateWithLifecycle()
    val activeTeleprompterDoc by mainViewModel.activeTeleprompterDoc.collectAsStateWithLifecycle()
    val userPrefs by mainViewModel.userPreferences.collectAsStateWithLifecycle()
    val festivalThemeState by FestivalThemeManager.themeState.collectAsStateWithLifecycle()
    val stories by SkripzoStoriesManager.stories.collectAsStateWithLifecycle()
    val activeNotesCount = remember(scriptNotes) { scriptNotes.count { !it.archived } }

    val apiProvidersConfig by mainViewModel.apiProvidersConfig.collectAsStateWithLifecycle()
    val toolConfigs by ToolConfigManager.configs.collectAsStateWithLifecycle()
    val adEligibilityState by mainViewModel.adEligibilityState.collectAsStateWithLifecycle()
    val streakFirestoreRepo = remember(context) {
        val db = runCatching {
            FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))
        }.getOrElse { FirebaseFirestore.getInstance() }
        MinesafFirestoreRepository(db)
    }
    val serverVerifiedSubscribed = remember(userProfile, isAdFreeUser, adEligibilityState) {
        adEligibilityState == com.example.core.AdEligibilityState.HIDE_ADS ||
            AdGateManager.isServerVerifiedSubscribed(userProfile) ||
            (userProfile == null && isAdFreeUser)
    }

    androidx.compose.runtime.DisposableEffect(uid) {
        FestivalThemeManager.attachLiveSync(context, uid)
        SkripzoStoriesManager.attachLiveSync(context, uid)
        AiModelManagerSync.attachLiveSync(context, uid)
        ToolConfigManager.attachLiveSync(context)
        PlansHelpGuideManager.attachLiveSync(context)
        TranscriptApiFailoverManager.startSync(context)
        SupportSettingsManager.startSync(context)
        BillingVerificationManager.attach(context, uid)
        SessionSecurityManager.attachAndRegisterSession(
            context = context,
            uid = uid,
            onCurrentSessionRevoked = {
                mainViewModel.showToast("Signed out from another device.")
                onSignOut()
            }
        )
        onDispose {
            FestivalThemeManager.detachLiveSync()
            SkripzoStoriesManager.detachLiveSync()
            AiModelManagerSync.detachLiveSync()
            ToolConfigManager.detachLiveSync()
            PlansHelpGuideManager.detachLiveSync()
            TranscriptApiFailoverManager.stopSync()
            SupportSettingsManager.stopSync()
            BillingVerificationManager.detach()
            SessionSecurityManager.detach()
        }
    }

    // Immediate lockout if admin blocks this account live while Studio is open
    val shellSessionStore = remember(context) { CachedSessionStore(context) }
    LaunchedEffect(
        userProfile?.blocked,
        userProfile?.hasCompletedOnboarding,
        userProfile?.hasSeenAppGuide,
        userProfile?.hasDismissedReferralPrompt,
        userProfile?.referredByCode
    ) {
        val prof = userProfile ?: return@LaunchedEffect
        if (prof.hasCompletedOnboarding) {
            shellSessionStore.setHasSeenOnboarding(uid, true)
        }
        if (prof.hasSeenAppGuide) {
            shellSessionStore.setHasSeenAppGuide(uid, true)
        }
        if (prof.hasDismissedReferralPrompt || prof.referredByCode.isNotBlank()) {
            shellSessionStore.dismissNewUserReferralPopupPermanently(uid)
        }
        if (prof.isAccountBlocked()) {
            onAccountBlocked(prof.email, prof.blockReason)
        }
    }

    // Register FCM token and subscribe to audience topics (all_users + pro_users/free_users)
    LaunchedEffect(uid, serverVerifiedSubscribed) {
        SkripzoFirebaseMessagingService.syncTokenAndTopics(context, uid, serverVerifiedSubscribed)
    }

    // Collect unified Google Play Billing events (strict real verification feedback)
    LaunchedEffect(uid) {
        BillingVerificationManager.events.collect { event ->
            when (event) {
                is BillingEvent.Success -> mainViewModel.showToast(event.message)
                is BillingEvent.Pending -> mainViewModel.showToast(event.message)
                is BillingEvent.Failure -> {
                    if (event.message.isNotBlank()) mainViewModel.showToast(event.message)
                }
            }
        }
    }

    // Zero-Loss Auto-Recovery & AutoPay Renewal Sync on launch and every resume
    val latestProfile by androidx.compose.runtime.rememberUpdatedState(userProfile)
    val latestPlans by androidx.compose.runtime.rememberUpdatedState(plansConfig.plans)
    LaunchedEffect(uid) {
        val summary = BillingVerificationManager.syncAndRecoverPurchases(
            context = context,
            uid = uid,
            profile = latestProfile,
            availablePlans = latestPlans
        )
        if (summary.recoveredSubscriptions > 0 || summary.expiredOrFailedRenewals > 0) {
            mainViewModel.showToast(summary.message)
        }
    }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner, uid) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                shellScope.launch {
                    val summary = BillingVerificationManager.syncAndRecoverPurchases(
                        context = context,
                        uid = uid,
                        profile = latestProfile,
                        availablePlans = latestPlans
                    )
                    if (summary.recoveredSubscriptions > 0 || summary.expiredOrFailedRenewals > 0) {
                        mainViewModel.showToast(summary.message)
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(userPrefs.ttsSpeed, userPrefs.ttsMuted) {
        com.example.core.SkripzoTtsManager.setSpeechRate(userPrefs.ttsSpeed)
        com.example.core.SkripzoTtsManager.setMuted(userPrefs.ttsMuted)
    }

    var currentTab by rememberSaveable { mutableStateOf(MainTab.STUDIO) }
    var showToolsScreen by rememberSaveable { mutableStateOf(false) }
    var showNotificationsSheet by rememberSaveable { mutableStateOf(false) }
    var showPendingReportDialog by rememberSaveable { mutableStateOf(false) }
    var showScriptNotesSheet by rememberSaveable { mutableStateOf(false) }
    var showTeleprompterReader by rememberSaveable { mutableStateOf(false) }
    var showUploadReminder by rememberSaveable { mutableStateOf(false) }
    var showFeedPreview by rememberSaveable { mutableStateOf(false) }
    var showMediaExtractor by rememberSaveable { mutableStateOf(false) }
    var showStoryViewer by rememberSaveable { mutableStateOf(false) }
    var activeUtilityToolName by rememberSaveable { mutableStateOf<String?>(null) }
    var blockedToolState by remember { mutableStateOf<ToolAccessDecision.Blocked?>(null) }
    var initialAppOpenAttempted by rememberSaveable { mutableStateOf(false) }
    var dismissedAnnouncement by rememberSaveable { mutableStateOf("") }

    val activeUtilityTool = remember(activeUtilityToolName) {
        activeUtilityToolName?.let { name -> StudioUtilityToolId.entries.firstOrNull { it.name == name } }
    }

    val gateToolLaunch: (String, String, () -> Unit) -> Unit = { toolId, fallbackTitle, onAllowed ->
        val decision = ToolConfigManager.evaluateAccess(
            toolId = toolId,
            fallbackTitle = fallbackTitle,
            isSubscribed = serverVerifiedSubscribed
        )
        when (decision) {
            ToolAccessDecision.Allowed -> onAllowed()
            is ToolAccessDecision.Blocked -> blockedToolState = decision
        }
    }

    val openTeleprompterDefault: () -> Unit = {
        gateToolLaunch("teleprompter", "Teleprompter") {
            val currentDoc = activeTeleprompterDoc
            if (currentDoc.body.isBlank()) {
                val latestNote = scriptNotes.firstOrNull { !it.archived && it.body.isNotBlank() }
                when {
                    studioState.scriptText.isNotBlank() -> mainViewModel.openInTeleprompter(
                        title = studioState.result?.titles?.firstOrNull().orEmpty().ifBlank { "Create (+) Script" },
                        body = studioState.scriptText,
                        sourceId = "create_draft",
                        language = studioState.outputLanguage
                    )
                    latestNote != null -> mainViewModel.openInTeleprompter(
                        title = latestNote.title,
                        body = latestNote.body,
                        sourceId = latestNote.id,
                        language = studioState.outputLanguage
                    )
                }
            }
            showTeleprompterReader = true
        }
    }

    LaunchedEffect(pendingNavTarget, toolConfigs) {
        when (pendingNavTarget) {
            UploadReminderScheduler.TARGET_RANKIQ -> {
                onConsumeNavTarget()
                gateToolLaunch("rankiq", "RankIQ + Poll") {
                    mainViewModel.prepareCreateForModule("msr_seo", openSetupIfReady = true)
                    showUploadReminder = false
                    currentTab = MainTab.CREATE
                }
            }
            UploadReminderScheduler.TARGET_TELEPROMPTER -> {
                onConsumeNavTarget()
                showUploadReminder = false
                openTeleprompterDefault()
            }
        }
    }

    LaunchedEffect(pendingReferralCode) {
        val code = pendingReferralCode?.trim().orEmpty()
        if (code.isNotBlank()) {
            currentTab = MainTab.PLANS
            mainViewModel.showToast("Referral code $code pre-filled!")
        }
    }

    LaunchedEffect(pendingToolDeepLinkId, toolConfigs) {
        val rawId = pendingToolDeepLinkId?.trim()?.lowercase().orEmpty()
        if (rawId.isBlank()) return@LaunchedEffect
        onConsumeToolDeepLink()
        when (rawId) {
            "rankiq", "msr_seo" -> gateToolLaunch("rankiq", "RankIQ + Poll") {
                mainViewModel.prepareCreateForModule("msr_seo", openSetupIfReady = true)
                currentTab = MainTab.CREATE
            }
            "hookiq", "msr_hook" -> gateToolLaunch("hookiq", "HookIQ") {
                mainViewModel.prepareCreateForModule("msr_hook", openSetupIfReady = true)
                currentTab = MainTab.CREATE
            }
            "cutiq", "msr_shorts" -> gateToolLaunch("cutiq", "CutIQ") {
                mainViewModel.prepareCreateForModule("msr_shorts", openSetupIfReady = true)
                currentTab = MainTab.CREATE
            }
            "scaniq", "msr_verify" -> gateToolLaunch("scaniq", "ScanIQ") {
                mainViewModel.prepareCreateForModule("msr_verify", openSetupIfReady = true)
                currentTab = MainTab.CREATE
            }
            "teleprompter" -> openTeleprompterDefault()
            "script_notes", "notes" -> gateToolLaunch("script_notes", "Script Notes") { showScriptNotesSheet = true }
            "upload_reminder", "reminder" -> gateToolLaunch("upload_reminder", "Upload Reminder") { showUploadReminder = true }
            "feed_preview", "preview" -> gateToolLaunch("feed_preview", "Feed Preview") { showFeedPreview = true }
            "voxiq", "media_extractor" -> gateToolLaunch("voxiq", "Media Extractor") { showMediaExtractor = true }
            else -> {
                val matchUtil = StudioUtilityToolId.entries.firstOrNull {
                    it.name.equals(rawId, ignoreCase = true) ||
                        it.name.replace("_", "").equals(rawId.replace("_", "").replace("-", ""), ignoreCase = true)
                }
                if (matchUtil != null) {
                    gateToolLaunch(matchUtil.name.lowercase(), matchUtil.title) {
                        activeUtilityToolName = matchUtil.name
                    }
                } else {
                    val matchSpec = STUDIO_TOOLS.firstOrNull { it.id.equals(rawId, ignoreCase = true) }
                    when (val target = matchSpec?.target) {
                        is StudioToolTarget.UtilitySheet -> gateToolLaunch(matchSpec.id, matchSpec.title) {
                            activeUtilityToolName = target.toolId.name
                        }
                        is StudioToolTarget.AiModule -> gateToolLaunch(matchSpec.id, matchSpec.title) {
                            if (target.engineId == null) {
                                showMediaExtractor = true
                            } else {
                                mainViewModel.prepareCreateForModule(target.engineId, openSetupIfReady = true)
                                currentTab = MainTab.CREATE
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }
    }

    BackHandler(enabled = activeUtilityTool != null) {
        activeUtilityToolName = null
    }
    BackHandler(enabled = showUploadReminder) {
        showUploadReminder = false
    }
    BackHandler(enabled = showFeedPreview) {
        showFeedPreview = false
    }
    BackHandler(enabled = showMediaExtractor) {
        showMediaExtractor = false
    }
    BackHandler(enabled = showToolsScreen) {
        showToolsScreen = false
    }
    BackHandler(enabled = showScriptNotesSheet && !showTeleprompterReader) {
        showScriptNotesSheet = false
    }
    BackHandler(enabled = showTeleprompterReader) {
        showTeleprompterReader = false
    }

    val visibleTabs = remember(studioControls.plansSectionEnabled, studioControls.referralSectionEnabled) {
        MainTab.entries.filter { tab ->
            when (tab) {
                MainTab.PLANS -> studioControls.plansSectionEnabled || studioControls.referralSectionEnabled
                else -> true
            }
        }
    }

    LaunchedEffect(visibleTabs, studioControls.toolsSectionEnabled) {
        if (currentTab !in visibleTabs) {
            currentTab = MainTab.STUDIO
        }
        if (showToolsScreen && !studioControls.toolsSectionEnabled) {
            showToolsScreen = false
        }
    }

    val activity = remember(context) { context.findMainActivity() }
    val snackbarHostState = remember { SnackbarHostState() }

    if (userProfile != null && !studioControls.isFromCache && studioControls.maintenanceMode && !adminState.isAdmin) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Build,
                        contentDescription = "Scheduled Maintenance",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(44.dp)
                    )
                    Text(
                        text = "Scheduled Maintenance",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = studioControls.maintenanceMessage
                            .replace(Regex("Minesaf\\s*AI\\s*Studio", RegexOption.IGNORE_CASE), "SKRIPZO")
                            .ifBlank {
                                "SKRIPZO is undergoing quick maintenance. We will be right back shortly."
                            },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Sign Out")
                    }
                }
            }
        }
        return
    }

    LaunchedEffect(adsConfig, adEligibilityState) {
        MinesafAdManager.updateState(context, adsConfig, adEligibilityState)
    }

    LaunchedEffect(userProfile != null, adEligibilityState, adsConfig.adsEnabled) {
        if (userProfile != null &&
            adEligibilityState == com.example.core.AdEligibilityState.SHOW_ADS &&
            !initialAppOpenAttempted
        ) {
            initialAppOpenAttempted = true
            if (adsConfig.adsEnabled && adsConfig.appOpenEnabled && activity != null) {
                MinesafAdManager.showAppOpenIfAvailable(activity, forceInitialLaunch = true)
            }
        }
    }

    // Auto-dismiss toast notifications cleanly after 3 seconds
    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            val showJob = launch {
                snackbarHostState.showSnackbar(
                    message = msg,
                    duration = SnackbarDuration.Indefinite
                )
            }
            delay(3000L)
            snackbarHostState.currentSnackbarData?.dismiss()
            showJob.cancel()
            mainViewModel.consumeToast()
        }
    }

    // Auto-dismiss error alerts after 3 seconds and clear on tab navigation so alerts never persist across screens
    LaunchedEffect(errorBanner) {
        if (!errorBanner.isNullOrBlank()) {
            delay(3000L)
            mainViewModel.clearError()
        }
    }

    LaunchedEffect(currentTab) {
        mainViewModel.clearError()
    }

    if (showToolsScreen) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.navigationBarsPadding()
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                ToolsScreen(
                    viewModel = mainViewModel,
                    onBack = { showToolsScreen = false }
                )
            }
        }
    } else if (showUploadReminder) {
        UploadReminderScreen(
            adsConfig = adsConfig,
            isSubscribed = serverVerifiedSubscribed,
            initialCloudStreak = userProfile?.uploadStreakCount?.toInt() ?: 0,
            initialCloudLastDate = userProfile?.lastUploadDoneDate.orEmpty(),
            onSyncStreakToCloud = { streak, lastDate ->
                shellScope.launch {
                    streakFirestoreRepo.syncUploadStreakToCloud(uid, streak.toLong(), lastDate)
                }
            },
            onOpenRankIq = {
                gateToolLaunch("rankiq", "RankIQ + Poll") {
                    showUploadReminder = false
                    mainViewModel.prepareCreateForModule("msr_seo", openSetupIfReady = true)
                    currentTab = MainTab.CREATE
                }
            },
            onOpenTeleprompter = {
                showUploadReminder = false
                openTeleprompterDefault()
            },
            onOpenPlans = {
                showUploadReminder = false
                currentTab = MainTab.PLANS
            },
            onClose = { showUploadReminder = false },
            onToast = { msg -> mainViewModel.showToast(msg) }
        )
    } else if (showFeedPreview) {
        FeedPreviewScreen(
            initialTitle = studioState.result?.titles?.firstOrNull().orEmpty(),
            adsConfig = adsConfig,
            isSubscribed = serverVerifiedSubscribed,
            activity = activity,
            onOpenPlans = {
                showFeedPreview = false
                currentTab = MainTab.PLANS
            },
            onClose = { showFeedPreview = false }
        )
    } else if (showMediaExtractor) {
        MediaExtractorScreen(
            preferredLanguage = studioState.outputLanguage,
            adsConfig = adsConfig,
            isSubscribed = serverVerifiedSubscribed,
            activity = activity,
            onSendToTeleprompter = { title, body ->
                mainViewModel.openInTeleprompter(title, body, "media_extractor", studioState.outputLanguage)
                showMediaExtractor = false
                showTeleprompterReader = true
            },
            onSaveToScriptNotes = { title, body ->
                val now = System.currentTimeMillis()
                val (wc, cc, est) = ScriptNoteEntity.computeMetrics(body)
                mainViewModel.upsertScriptNote(
                    ScriptNoteEntity(
                        id = "note_${UUID.randomUUID().toString().take(10)}",
                        ownerUid = uid,
                        title = title,
                        body = body,
                        tagLabel = "Extracted",
                        colorHex = "#0F9D6E",
                        wordCount = wc,
                        charCount = cc,
                        estimatedSeconds = est,
                        createdAtMillis = now,
                        updatedAtMillis = now
                    )
                )
                mainViewModel.showToast("Saved to Script Notes!")
            },
            onOpenPlans = {
                showMediaExtractor = false
                currentTab = MainTab.PLANS
            },
            onClose = { showMediaExtractor = false },
            onToast = { msg -> mainViewModel.showToast(msg) }
        )
    } else if (showTeleprompterReader) {
        TeleprompterScreen(
            document = activeTeleprompterDoc,
            availableNotes = scriptNotes,
            currentCreateDraftScript = studioState.scriptText,
            onUpdateActiveDocument = { doc -> mainViewModel.updateTeleprompterDocument(doc) },
            onToast = { msg -> mainViewModel.showToast(msg) },
            onClose = { showTeleprompterReader = false }
        )
    } else if (showScriptNotesSheet) {
        ScriptNotesWorkspace(
            notes = scriptNotes,
            ownerUid = uid,
            defaultLanguage = studioState.outputLanguage,
            unreadNotificationCount = notifications.count { !it.isBroadcast && !it.read },
            onOpenNotifications = { showNotificationsSheet = true },
            onUpsertNote = { note -> mainViewModel.upsertScriptNote(note) },
            onTogglePin = { noteId, pinned -> mainViewModel.togglePinScriptNote(noteId, pinned) },
            onSetArchived = { noteId, archived -> mainViewModel.setScriptNoteArchived(noteId, archived) },
            onDuplicateNote = { noteId -> mainViewModel.duplicateScriptNote(noteId) },
            onDeleteNotePermanently = { note -> mainViewModel.deleteScriptNotePermanently(note) },
            onSendToTeleprompter = { title, body, noteId ->
                mainViewModel.openInTeleprompter(title, body, noteId, studioState.outputLanguage)
                showTeleprompterReader = true
            },
            onSendToCreate = { body ->
                mainViewModel.sendNoteTextToCreate(body)
                showScriptNotesSheet = false
                currentTab = MainTab.CREATE
            },
            onToast = { msg -> mainViewModel.showToast(msg) },
            onClose = { showScriptNotesSheet = false }
        )
    } else if (activeUtilityTool != null) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.navigationBarsPadding()
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                FullScreenUtilityToolWorkspace(
                    tool = activeUtilityTool,
                    initialScript = studioState.scriptText,
                    initialTitleA = studioState.result?.titles?.getOrNull(0).orEmpty(),
                    initialTitleB = studioState.result?.titles?.getOrNull(1).orEmpty(),
                    outputLanguage = studioState.outputLanguage,
                    hasActiveResultBundle = studioState.result != null,
                    adsConfig = adsConfig,
                    isSubscribed = serverVerifiedSubscribed,
                    activity = activity,
                    onApplyScriptToCreate = { updatedText ->
                        mainViewModel.updateStudio { it.copy(scriptText = updatedText) }
                        mainViewModel.prepareCreateForModule(null)
                        activeUtilityToolName = null
                        currentTab = MainTab.CREATE
                    },
                    onExportActiveBundle = {
                        mainViewModel.exportCurrentStudioBundleJson()
                        activeUtilityToolName = null
                    },
                    onOpenPlans = {
                        activeUtilityToolName = null
                        currentTab = MainTab.PLANS
                    },
                    onClose = { activeUtilityToolName = null },
                    onToast = { msg -> mainViewModel.showToast(msg) }
                )
            }
        }
    } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp
                val isResultsDockVisible = currentTab == MainTab.CREATE &&
                    studioState.currentStep == StudioWizardStep.RESULTS &&
                    studioState.result != null &&
                    !studioState.isGenerating

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = {
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier
                                .navigationBarsPadding()
                                .padding(
                                    bottom = when {
                                        useRail -> 16.dp
                                        isResultsDockVisible -> 118.dp
                                        else -> 98.dp
                                    }
                                )
                        )
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding)
                    ) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            if (useRail) {
                                val railDark = LocalMinesafDarkTheme.current
                                NavigationRail(
                                    containerColor = minesafGlassSurfaceColor(isDark = railDark, elevated = true),
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .statusBarsPadding()
                                        .navigationBarsPadding()
                                ) {
                                    visibleTabs.forEach { tab ->
                                        val selected = currentTab == tab
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { currentTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = tab.label,
                                                    maxLines = 1,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                                )
                                            },
                                            colors = NavigationRailItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            modifier = Modifier.testTag("nav_rail_${tab.route}")
                                        )
                                    }
                                }
                                VerticalDivider(thickness = 0.75.dp, color = MaterialTheme.colorScheme.outline)
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            ) {
                                when (currentTab) {
                                    MainTab.STUDIO -> StudioHubScreen(
                                        viewModel = mainViewModel,
                                        onOpenNotifications = { showNotificationsSheet = true },
                                        onOpenPlans = {
                                            if (studioControls.plansSectionEnabled || studioControls.referralSectionEnabled) {
                                                currentTab = MainTab.PLANS
                                            } else {
                                                mainViewModel.showToast("Plans section is temporarily paused by Admin.")
                                            }
                                        },
                                        onOpenScriptNotes = {
                                            gateToolLaunch("script_notes", "Script Notes") {
                                                showScriptNotesSheet = true
                                            }
                                        },
                                        onOpenTeleprompter = openTeleprompterDefault,
                                        onLaunchCreateWithModule = { engineId ->
                                            val spec = STUDIO_TOOLS.firstOrNull {
                                                (it.target as? StudioToolTarget.AiModule)?.engineId == engineId
                                            }
                                            val toolId = spec?.id ?: when (engineId) {
                                                "msr_seo" -> "rankiq"
                                                "msr_hook" -> "hookiq"
                                                "msr_shorts" -> "cutiq"
                                                "msr_verify" -> "scaniq"
                                                null -> "voxiq"
                                                else -> engineId
                                            }
                                            val fallbackTitle = spec?.title ?: "AI Tool"
                                            gateToolLaunch(toolId, fallbackTitle) {
                                                if (engineId == null) {
                                                    showMediaExtractor = true
                                                } else {
                                                    mainViewModel.prepareCreateForModule(engineId, openSetupIfReady = true)
                                                    currentTab = MainTab.CREATE
                                                }
                                            }
                                        },
                                        onOpenUtilityTool = { util ->
                                            val spec = STUDIO_TOOLS.firstOrNull {
                                                (it.target as? StudioToolTarget.UtilitySheet)?.toolId == util
                                            }
                                            gateToolLaunch(spec?.id ?: util.name.lowercase(), spec?.title ?: util.title) {
                                                activeUtilityToolName = util.name
                                            }
                                        },
                                        onOpenUploadReminder = {
                                            gateToolLaunch("upload_reminder", "Upload Reminder") {
                                                showUploadReminder = true
                                            }
                                        },
                                        onOpenFeedPreview = {
                                            gateToolLaunch("feed_preview", "Feed Preview") {
                                                showFeedPreview = true
                                            }
                                        },
                                        onOpenStoryViewer = {
                                            if (stories.isNotEmpty()) {
                                                showStoryViewer = true
                                            }
                                        }
                                    )

                                    MainTab.CREATE -> StudioScreen(
                                        viewModel = mainViewModel,
                                        onOpenTeleprompter = openTeleprompterDefault,
                                        onOpenNotifications = { showNotificationsSheet = true },
                                        onOpenPlans = {
                                            if (studioControls.plansSectionEnabled || studioControls.referralSectionEnabled) {
                                                currentTab = MainTab.PLANS
                                            } else {
                                                mainViewModel.showToast("Plans section is temporarily paused by Admin.")
                                            }
                                        }
                                    )

                                    MainTab.PLANS -> PlansScreen(
                                        viewModel = mainViewModel,
                                        onOpenPendingReport = { showPendingReportDialog = true },
                                        initialReferralCode = pendingReferralCode.orEmpty(),
                                        onConsumeInitialReferralCode = onConsumeReferralCode
                                    )

                                    MainTab.ACCOUNT -> ProfileScreen(
                                        viewModel = mainViewModel,
                                        onOpenCreate = { currentTab = MainTab.CREATE },
                                        onOpenScriptNotes = {
                                            gateToolLaunch("script_notes", "Script Notes") {
                                                showScriptNotesSheet = true
                                            }
                                        },
                                        onOpenPlans = {
                                            if (studioControls.plansSectionEnabled || studioControls.referralSectionEnabled) {
                                                currentTab = MainTab.PLANS
                                            } else {
                                                mainViewModel.showToast("Plans section is temporarily paused by Admin.")
                                            }
                                        },
                                        onOpenPendingReport = { showPendingReportDialog = true },
                                        onSignOut = onSignOut,
                                        onAccountDeleted = onSignOut
                                    )
                                }

                                val bannerText = studioControls.announcementBanner.trim()
                                if (bannerText.isNotBlank() && bannerText != dismissedAnnouncement && errorBanner.isNullOrBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .statusBarsPadding()
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 8.dp)
                                            .clickable(enabled = studioControls.announcementUrl.startsWith("https://") || studioControls.announcementUrl.startsWith("http://")) {
                                                runCatching {
                                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(studioControls.announcementUrl.trim())))
                                                }
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Icon(
                                                Icons.Outlined.Notifications,
                                                contentDescription = "Announcement",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = bannerText,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(onClick = { dismissedAnnouncement = bannerText }) {
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = "Dismiss Announcement",
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                    }
                                }

                                // Non-blocking floating top error banner (auto-dismisses after 3s)
                                if (!errorBanner.isNullOrBlank()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .statusBarsPadding()
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = errorBanner!!,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            IconButton(onClick = { mainViewModel.clearError() }) {
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = "Dismiss Error",
                                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (!useRail) {
                            val sharedTabs = remember(visibleTabs) {
                                visibleTabs.map { tab ->
                                    when (tab) {
                                        MainTab.STUDIO -> SkripzoBottomTabKey.STUDIO
                                        MainTab.CREATE -> SkripzoBottomTabKey.CREATE
                                        MainTab.PLANS -> SkripzoBottomTabKey.PLANS
                                        MainTab.ACCOUNT -> SkripzoBottomTabKey.ACCOUNT
                                    }
                                }
                            }
                            val selectedShared = when (currentTab) {
                                MainTab.STUDIO -> SkripzoBottomTabKey.STUDIO
                                MainTab.CREATE -> SkripzoBottomTabKey.CREATE
                                MainTab.PLANS -> SkripzoBottomTabKey.PLANS
                                MainTab.ACCOUNT -> SkripzoBottomTabKey.ACCOUNT
                            }
                            SkripzoSharedBottomBar(
                                tabs = sharedTabs,
                                selectedTab = selectedShared,
                                onSelectTab = { picked ->
                                    currentTab = when (picked) {
                                        SkripzoBottomTabKey.STUDIO -> MainTab.STUDIO
                                        SkripzoBottomTabKey.CREATE -> MainTab.CREATE
                                        SkripzoBottomTabKey.PLANS -> MainTab.PLANS
                                        SkripzoBottomTabKey.ACCOUNT -> MainTab.ACCOUNT
                                    }
                                },
                                reducedMotion = userPrefs.reducedMotion || rememberSkripzoReducedMotion(),
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }
                }
            }
    }

    if (showNotificationsSheet) {
        NotificationsBottomSheet(
            notifications = notifications,
            onMarkRead = { mainViewModel.markNotificationRead(it) },
            onDismiss = { showNotificationsSheet = false }
        )
    }

    if (showPendingReportDialog) {
        LaunchedEffect(Unit) {
            showPendingReportDialog = false
            currentTab = MainTab.PLANS
            mainViewModel.showToast("Open Plans → History and tap the Report icon on your order to email support.")
        }
    }

    if (showNewUserReferralPopup && userProfile?.referredByCode.isNullOrBlank()) {
        NewUserReferralPopupDialog(
            isSubmitting = isProcessingCommerce,
            myOwnCode = userProfile?.referralCode.orEmpty(),
            initialCode = pendingReferralCode.orEmpty(),
            onApplyCode = { enteredCode ->
                val normalizedCode = DeviceUtils.normalizeReferralCode(enteredCode)
                if (normalizedCode.equals(userProfile?.referralCode.orEmpty(), ignoreCase = true) && normalizedCode.isNotBlank()) {
                    mainViewModel.showToast("Please enter a friend's code — you cannot apply your own referral code.")
                } else {
                    mainViewModel.claimReferralCodeManually(normalizedCode) {
                        mainViewModel.dismissNewUserReferralPopup()
                    }
                }
            },
            onDismissPermanently = {
                mainViewModel.dismissNewUserReferralPopup()
            }
        )
    } else if (showPromoPopup) {
        PromoPopupDialog(
            promo = promoConfig,
            onDismiss = { mainViewModel.dismissPromoPopup() }
        )
    } else if (festivalThemeState.shouldShowGreetingPopup) {
        FestivalGreetingPopupDialog(
            title = festivalThemeState.popupTitle,
            message = festivalThemeState.popupMessage,
            onContinue = {
                FestivalThemeManager.markGreetingPopupSeen(context, festivalThemeState.festivalId)
            }
        )
    }

    if (showStoryViewer && stories.isNotEmpty()) {
        val storyUserName = remember(userProfile) {
            userProfile?.let { "${it.firstName} ${it.lastName}".trim().ifBlank { it.uniqueUserId } }.orEmpty()
        }
        StoryViewerOverlay(
            stories = stories,
            currentUid = uid,
            userName = storyUserName,
            userEmail = userProfile?.email.orEmpty(),
            activePlan = userProfile?.planName.orEmpty().ifBlank { "Free" },
            onClose = { showStoryViewer = false }
        )
    }

    blockedToolState?.let { blocked ->
        ToolMaintenanceDialog(
            toolTitle = blocked.title,
            message = blocked.message,
            isPaidGate = blocked.isPaidGate,
            onUpgradeClick = if (studioControls.plansSectionEnabled) {
                { currentTab = MainTab.PLANS }
            } else null,
            onDismiss = { blockedToolState = null }
        )
    }
}

@Composable
private fun NewUserReferralPopupDialog(
    isSubmitting: Boolean,
    myOwnCode: String,
    initialCode: String = "",
    onApplyCode: (String) -> Unit,
    onDismissPermanently: () -> Unit
) {
    var codeInput by rememberSaveable(initialCode) {
        mutableStateOf(initialCode.trim().filter { it.isLetterOrDigit() }.take(12))
    }
    val glassInputColors = minesafGlassTextFieldColors()

    Dialog(onDismissRequest = onDismissPermanently) {
        val isDark = LocalMinesafDarkTheme.current
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = com.example.ui.theme.minesafGlassSheetColor(isDark),
            border = BorderStroke(1.dp, com.example.ui.theme.minesafGlassBorderBrush(isDark = isDark, highlighted = true)),
            tonalElevation = 0.dp,
            shadowElevation = if (isDark) 0.dp else 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("new_user_referral_popup_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.CardGiftcard,
                                    contentDescription = "Referral Gift",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Have a Referral Code?",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Optional • Quick welcome perk",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismissPermanently,
                        modifier = Modifier.testTag("dismiss_referral_popup_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close referral popup",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = "Welcome to SKRIPZO! If a friend invited you, enter their referral code below — or close this popup to jump straight into your studio.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { raw ->
                        codeInput = raw.trim().filter { it.isLetterOrDigit() }.take(12)
                    },
                    placeholder = { Text("Enter friend's code (optional)", maxLines = 1) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.CardGiftcard,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = glassInputColors,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_user_referral_popup_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismissPermanently,
                        enabled = !isSubmitting,
                        modifier = Modifier
                            .weight(0.9f)
                            .height(48.dp)
                            .testTag("skip_referral_popup_button")
                    ) {
                        Text(
                            text = "Skip for now",
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    MinesafGradientButton(
                        text = "Apply Code",
                        isLoading = isSubmitting,
                        loadingText = "Linking...",
                        enabled = !isSubmitting && codeInput.length >= 4 && !codeInput.equals(myOwnCode, ignoreCase = true),
                        height = 48.dp,
                        onClick = { onApplyCode(codeInput) },
                        modifier = Modifier
                            .weight(1.1f)
                            .testTag("apply_referral_popup_button")
                    )
                }
            }
        }
    }
}

