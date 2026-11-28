package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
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
import com.example.ui.components.NotificationsBottomSheet
import com.example.ui.components.PendingSubscriptionReportDialog
import com.example.ui.components.PromoPopupDialog
import com.example.ui.plans.PlansScreen
import com.example.ui.profile.ProfileScreen
import com.example.ui.projects.ProjectsScreen
import com.example.ui.referral.ReferralScreen
import com.example.ui.studio.OfflineLocalStudioScreen
import com.example.ui.studio.StudioScreen
import com.example.ui.theme.MinesafTheme
import com.example.ui.tools.ToolsScreen
import com.example.viewmodel.AuthGateState
import com.example.viewmodel.AuthViewModel
import com.example.viewmodel.MinesafMainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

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

class MainActivity : ComponentActivity(), PaymentResultWithDataListener {

    private var wasBackgrounded: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // CRITICAL: Configure Firebase App Check BEFORE setContent or any Firebase SDK calls
        configureAppCheck(this, intent)
        MinesafAdManager.initialize(this)
        RazorpayCheckoutBridge.preload(this)
        enableEdgeToEdge()

        val prefsRepository = PreferencesRepository(applicationContext)

        setContent {
            val appPrefs by prefsRepository.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = UserAppPreferences()
            )
            MinesafTheme(themeMode = appPrefs.themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MinesafAppRoot()
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        if (wasBackgrounded) {
            wasBackgrounded = false
            MinesafAdManager.showAppOpenIfAvailable(this, forceInitialLaunch = false)
        }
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

    LaunchedEffect(Unit) {
        if (!autoSignInAttempted) {
            autoSignInAttempted = true
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { user ->
                    authViewModel.evaluateAuthenticatedSession(user)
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
            authViewModel.onSignedOut()
        } else if (gateState is AuthGateState.Unauthenticated) {
            authViewModel.evaluateAuthenticatedSession(user)
        }
    }

    val handleSignOut: () -> Unit = {
        performGoogleSignOut(
            credentialManager = credentialManager,
            scope = scope,
            onSignOutComplete = { authViewModel.onSignedOut() }
        )
    }

    when (val state = gateState) {
        is AuthGateState.Ready -> {
            key(state.uid) {
                MinesafAuthenticatedShell(
                    uid = state.uid,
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
    val sessionDisplaced by mainViewModel.sessionDisplaced.collectAsStateWithLifecycle()
    val notifications by mainViewModel.notifications.collectAsStateWithLifecycle()
    val plansConfig by mainViewModel.plansConfig.collectAsStateWithLifecycle()
    val isProcessingCommerce by mainViewModel.isProcessingCommerce.collectAsStateWithLifecycle()
    val adsConfig by mainViewModel.adsConfig.collectAsStateWithLifecycle()
    val isAdFreeUser by mainViewModel.isAdFreeUser.collectAsStateWithLifecycle()
    val userProfile by mainViewModel.userProfile.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(MainTab.STUDIO) }
    var showToolsScreen by rememberSaveable { mutableStateOf(false) }
    var showNotificationsSheet by rememberSaveable { mutableStateOf(false) }
    var showPendingReportDialog by rememberSaveable { mutableStateOf(false) }
    var initialAppOpenAttempted by rememberSaveable { mutableStateOf(false) }

    val activity = remember(context) { context.findMainActivity() }
    val snackbarHostState = remember { SnackbarHostState() }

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

    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            mainViewModel.consumeToast()
        }
    }

    if (showToolsScreen) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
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

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        MinesafClassicBottomBar(
                            currentTab = currentTab,
                            onSelectTab = { currentTab = it }
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            MainTab.entries.forEach { tab ->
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
                        VerticalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        if (!errorBanner.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp)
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

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when (currentTab) {
                                MainTab.STUDIO -> StudioScreen(
                                    viewModel = mainViewModel,
                                    onOpenNotifications = { showNotificationsSheet = true },
                                    onOpenPlans = { currentTab = MainTab.PLANS }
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
                                        MinesafAdManager.showInterstitialIfReady(
                                            activity = activity,
                                            placement = AdPlacement.TOOLS_TRANSITION_INTERSTITIAL
                                        ) {
                                            showToolsScreen = true
                                        }
                                    },
                                    onOpenPlans = { currentTab = MainTab.PLANS },
                                    onOpenNotifications = { showNotificationsSheet = true },
                                    onOpenPendingReport = { showPendingReportDialog = true },
                                    onSignOut = onSignOut,
                                    onAccountDeleted = onSignOut
                                )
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
        PendingSubscriptionReportDialog(
            plans = plansConfig.plans,
            gstPercent = plansConfig.gstPercent,
            isSubmitting = isProcessingCommerce,
            onSubmit = { plan, amt, ref, note ->
                mainViewModel.submitPendingSubscriptionReport(
                    plan = plan,
                    amountPaidInr = amt,
                    paymentReference = ref,
                    issueNote = note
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

    if (sessionDisplaced) {
        AlertDialog(
            onDismissRequest = { onSignOut() },
            title = { Text("Active Session Moved") },
            text = {
                Text(
                    "Your Minesaf AI account was signed in on another device. Because Minesaf AI enforces 1 Email = 1 Active Device at a time, this device has been signed out."
                )
            },
            confirmButton = {
                Button(onClick = { onSignOut() }) {
                    Text("Sign Out")
                }
            }
        )
    }
}

/**
 * Classic Structured Full-Width Bottom Bar with hairline top divider and crisp top accent rule.
 */
@Composable
private fun MinesafClassicBottomBar(
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MainTab.entries.forEach { tab ->
                    val selected = currentTab == tab
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onSelectTab(tab) }
                            .testTag("nav_tab_${tab.route}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .height(2.5.dp)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                                )
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(bottom = 8.dp)
                        ) {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label,
                                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
