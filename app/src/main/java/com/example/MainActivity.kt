package com.example

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Folder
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.core.AdPlacement
import com.example.core.MinesafAdManager
import com.example.core.RazorpayCheckoutBridge
import com.example.core.configureAppCheck
import com.example.core.isFirebaseInitialized
import com.example.data.local.PreferencesRepository
import com.example.data.local.UserAppPreferences
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.performGoogleSignOut
import com.example.ui.components.MinesafObsidianBackdrop
import com.example.ui.components.NotificationsBottomSheet
import com.example.ui.components.PendingSubscriptionReportDialog
import com.example.ui.components.PromoPopupDialog
import com.example.ui.plans.PlansScreen
import com.example.ui.profile.ProfileScreen
import com.example.ui.projects.ProjectsScreen
import com.example.ui.referral.ReferralScreen
import com.example.ui.splash.MinesafSplashScreen
import com.example.ui.studio.OfflineLocalStudioScreen
import com.example.ui.studio.StudioScreen
import com.example.ui.theme.LocalMinesafDarkTheme
import com.example.ui.theme.MinesafTheme
import com.example.ui.theme.minesafGlassBorderBrush
import com.example.ui.theme.minesafGlowUnderlineBrush
import com.example.ui.theme.minesafNavPillRimBrush
import com.example.ui.theme.minesafSpecularTopHighlight
import com.example.ui.tools.ToolsScreen
import com.example.viewmodel.AuthGateState
import com.example.viewmodel.AuthViewModel
import com.example.viewmodel.MinesafMainViewModel
import com.example.viewmodel.StudioWizardStep
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.razorpay.ExternalWalletListener
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener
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
    STUDIO("studio", "Studio", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    PROJECTS("projects", "Projects", Icons.Filled.Folder, Icons.Outlined.Folder),
    PLANS("plans", "Plans", Icons.Filled.WorkspacePremium, Icons.Outlined.WorkspacePremium),
    REFER("refer", "Refer", Icons.Filled.CardGiftcard, Icons.Outlined.CardGiftcard),
    PROFILE("profile", "Profile", Icons.Filled.Person, Icons.Outlined.Person)
}

private fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity(), PaymentResultWithDataListener, ExternalWalletListener {

    private var wasBackgrounded: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // CRITICAL: Configure Firebase App Check BEFORE setContent or any Firebase SDK calls
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        val prefsRepository = PreferencesRepository(applicationContext)

        setContent {
            val appPrefs by prefsRepository.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = UserAppPreferences()
            )
            MinesafTheme(themeMode = appPrefs.themeMode) {
                MinesafObsidianBackdrop {
                    MinesafAppRoot()
                }
            }
        }

        // Defer non-critical AdMob warm-up until after the first Compose frame draws (<300ms startup)
        window.decorView.post {
            MinesafAdManager.initialize(applicationContext)
        }
    }

    override fun onStart() {
        super.onStart()
        if (wasBackgrounded) {
            wasBackgrounded = false
            MinesafAdManager.showAppOpenIfAvailable(this, forceInitialLaunch = false)
        }
    }

    override fun onResume() {
        super.onResume()
        RazorpayCheckoutBridge.onHostActivityResumed()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            wasBackgrounded = true
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.hasExtra("FIREBASE_APPCHECK_DEBUG_TOKEN")) {
            configureAppCheck(this, intent)
        }
    }

    override fun onPaymentSuccess(razorpayPaymentId: String?, paymentData: PaymentData?) {
        RazorpayCheckoutBridge.onPaymentSuccess(razorpayPaymentId, paymentData)
    }

    override fun onPaymentError(code: Int, response: String?, paymentData: PaymentData?) {
        RazorpayCheckoutBridge.onPaymentError(code, response, paymentData)
    }

    override fun onExternalWalletSelected(walletName: String?, paymentData: PaymentData?) {
        RazorpayCheckoutBridge.onExternalWalletSelected(walletName, paymentData)
    }
}

private tailrec fun Context.findMainActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findMainActivity()
    else -> null
}

@Composable
private fun MinesafAppRoot() {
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
    // Fast, non-blocking branded splash (~680ms) while instant local session check runs at t=0
    var showLaunchSplash by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(680L)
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
        performGoogleSignOut(
            credentialManager = credentialManager,
            scope = scope,
            onSignOutComplete = { authViewModel.onSignedOut() }
        )
    }

    val routeTarget = when {
        showLaunchSplash -> "splash"
        gateState is AuthGateState.CheckingDeviceAndProfile -> "checking"
        gateState is AuthGateState.Ready -> "ready_${(gateState as AuthGateState.Ready).uid}"
        else -> "auth"
    }

    Crossfade(
        targetState = routeTarget,
        animationSpec = tween(durationMillis = 240),
        label = "minesaf_root_route"
    ) { target ->
        when {
            target == "splash" -> {
                MinesafSplashScreen(loadingLabel = "Loading...")
            }
            target == "checking" -> {
                MinesafSplashScreen(loadingLabel = "Signing in...")
            }
            target.startsWith("ready_") -> {
                val readyUid = target.removePrefix("ready_")
                key(readyUid) {
                    MinesafAuthenticatedShell(
                        uid = readyUid,
                        onSignOut = handleSignOut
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
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val mainViewModel: MinesafMainViewModel = viewModel(
        key = "minesaf_vm_$uid",
        factory = MinesafMainViewModel.provideFactory(context, uid)
    )

    val promoConfig by mainViewModel.promoConfig.collectAsStateWithLifecycle()
    val showPromoPopup by mainViewModel.showPromoPopup.collectAsStateWithLifecycle()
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

    var currentTab by rememberSaveable { mutableStateOf(MainTab.STUDIO) }
    var showToolsScreen by rememberSaveable { mutableStateOf(false) }
    var showNotificationsSheet by rememberSaveable { mutableStateOf(false) }
    var showPendingReportDialog by rememberSaveable { mutableStateOf(false) }
    var initialAppOpenAttempted by rememberSaveable { mutableStateOf(false) }
    var dismissedAnnouncement by rememberSaveable { mutableStateOf("") }

    val visibleTabs = remember(studioControls.plansSectionEnabled, studioControls.referralSectionEnabled) {
        MainTab.entries.filter { tab ->
            when (tab) {
                MainTab.PLANS -> studioControls.plansSectionEnabled
                MainTab.REFER -> studioControls.referralSectionEnabled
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

    if (studioControls.maintenanceMode && !adminState.isAdmin) {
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
                        text = studioControls.maintenanceMessage.ifBlank {
                            "Minesaf AI Studio is undergoing quick maintenance. We will be right back shortly."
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

    LaunchedEffect(adsConfig, isAdFreeUser) {
        MinesafAdManager.updateState(context, adsConfig, isAdFreeUser)
    }

    LaunchedEffect(userProfile != null, isAdFreeUser, adsConfig.adsEnabled) {
        if (userProfile != null && !initialAppOpenAttempted) {
            initialAppOpenAttempted = true
            if (!isAdFreeUser && adsConfig.adsEnabled && adsConfig.appOpenEnabled && activity != null) {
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
    } else {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp
            val isResultsDockVisible = currentTab == MainTab.STUDIO &&
                studioState.currentStep == StudioWizardStep.RESULTS &&
                studioState.result != null &&
                !studioState.isGenerating

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (!useRail) {
                        MinesafDockedBottomBar(
                            tabs = visibleTabs,
                            currentTab = currentTab,
                            onSelectTab = { currentTab = it }
                        )
                    }
                },
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .padding(
                                bottom = when {
                                    useRail -> 16.dp
                                    isResultsDockVisible -> 64.dp
                                    else -> 8.dp
                                }
                            )
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        if (useRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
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
                                MainTab.STUDIO -> StudioScreen(
                                    viewModel = mainViewModel,
                                    onOpenNotifications = { showNotificationsSheet = true },
                                    onOpenPlans = {
                                        if (studioControls.plansSectionEnabled) {
                                            currentTab = MainTab.PLANS
                                        } else {
                                            mainViewModel.showToast("Plans section is temporarily paused by Admin.")
                                        }
                                    }
                                )

                                MainTab.PROJECTS -> ProjectsScreen(
                                    viewModel = mainViewModel,
                                    onOpenInStudio = { currentTab = MainTab.STUDIO }
                                )

                                MainTab.PLANS -> PlansScreen(
                                    viewModel = mainViewModel,
                                    onOpenPendingReport = { showPendingReportDialog = true }
                                )

                                MainTab.REFER -> ReferralScreen(
                                    viewModel = mainViewModel
                                )

                                MainTab.PROFILE -> ProfileScreen(
                                    viewModel = mainViewModel,
                                    onOpenTools = {
                                        if (!studioControls.toolsSectionEnabled) {
                                            mainViewModel.showToast("Creator Tools are temporarily paused by Admin.")
                                        } else {
                                            MinesafAdManager.showInterstitialIfReady(
                                                activity = activity,
                                                placement = AdPlacement.TOOLS_TRANSITION_INTERSTITIAL
                                            ) {
                                                showToolsScreen = true
                                            }
                                        }
                                    },
                                    onOpenPlans = {
                                        if (studioControls.plansSectionEnabled) {
                                            currentTab = MainTab.PLANS
                                        } else {
                                            mainViewModel.showToast("Plans section is temporarily paused by Admin.")
                                        }
                                    },
                                    onOpenNotifications = { showNotificationsSheet = true },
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
        val latestIssueRecord = remember(myPaymentRecords) {
            myPaymentRecords.firstOrNull { it.status == "pending" || it.status == "failed" || it.status == "initiated" }
        }
        PendingSubscriptionReportDialog(
            plans = plansConfig.plans,
            gstPercent = plansConfig.effectiveGstPercent,
            isSubmitting = isProcessingCommerce,
            defaultSubscriptionId = latestIssueRecord?.subscriptionId.orEmpty(),
            defaultPaymentReference = latestIssueRecord?.paymentId.orEmpty(),
            onSubmit = { plan, amt, ref, note, subId ->
                mainViewModel.submitPendingSubscriptionReport(
                    plan = plan,
                    amountPaidInr = amt,
                    paymentReference = ref,
                    issueNote = note,
                    subscriptionId = subId
                ) {
                    showPendingReportDialog = false
                }
            },
            onDismiss = { showPendingReportDialog = false }
        )
    }

    if (showPromoPopup) {
        PromoPopupDialog(
            promo = promoConfig,
            onDismiss = { mainViewModel.dismissPromoPopup() }
        )
    }
}

/**
 * Crisp Docked Google / YouTube Studio Material 3 Bottom Navigation Bar.
 * Pure elevated surface with top hairline divider, clean active pill behind icon,
 * generous 48dp+ touch targets, and proper navigationBarsPadding().
 */
@Composable
private fun MinesafDockedBottomBar(
    tabs: List<MainTab>,
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(0.75.dp)
                    .background(MaterialTheme.colorScheme.outline)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val selected = currentTab == tab
                    val activeTint by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(100),
                        label = "nav_tab_tint_${tab.route}"
                    )
                    val indicatorBg by animateColorAsState(
                        targetValue = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            Color.Transparent
                        },
                        animationSpec = tween(100),
                        label = "nav_indicator_bg_${tab.route}"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true, color = MaterialTheme.colorScheme.primary),
                                onClick = { onSelectTab(tab) }
                            )
                            .testTag("nav_tab_${tab.route}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(52.dp)
                                .height(30.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(indicatorBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label,
                                tint = activeTint,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                lineHeight = 13.sp
                            ),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = activeTint,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
