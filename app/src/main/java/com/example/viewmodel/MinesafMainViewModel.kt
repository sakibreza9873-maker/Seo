package com.example.viewmodel

import android.app.Activity
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.DeviceUtils
import com.example.core.MediaExportUtils
import com.example.core.RazorpayCheckoutBridge
import com.example.core.RazorpayCheckoutEvent
import com.example.data.ai.MinesafAiRepository
import com.example.data.local.BrandKitEntity
import com.example.data.local.MinesafDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectVersionEntity
import com.example.data.local.UserAppPreferences
import com.example.data.model.AdsConfig
import com.example.data.model.AiEngineConfig
import com.example.data.model.AiProviderAdminSecrets
import com.example.data.model.ApiProvidersConfig
import com.example.data.model.ChatEditMessage
import com.example.data.model.CmsConfig
import com.example.data.model.CreditLog
import com.example.data.model.EditTarget
import com.example.data.model.PaymentCheckoutReceipt
import com.example.data.model.PaymentRecord
import com.example.data.model.PendingSubscriptionReport
import com.example.data.model.PlansConfig
import com.example.data.model.PlatformPreset
import com.example.data.model.ProjectBackup
import com.example.data.model.PromoConfig
import com.example.data.model.ReferralConfig
import com.example.data.model.ReferralReward
import com.example.data.model.ScriptAnalysisResult
import com.example.data.model.StudioControlsConfig
import com.example.data.model.StudioGenerationResult
import com.example.data.model.SubscriptionPlanConfig
import com.example.data.model.SupportConfig
import com.example.data.model.ThemeMode
import com.example.data.model.UserNotification
import com.example.data.model.UserProfile
import com.example.data.model.WithdrawalRequest
import com.example.data.model.defaultAiEngines
import com.example.data.model.normalizeAiEngines
import com.example.data.remote.MinesafCommerceRepository
import com.example.data.remote.MinesafFirestoreRepository
import com.example.data.remote.ServerAiApiService
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

enum class StudioWizardStep(
    val stepIndex: Int,
    val numberLabel: String,
    val shortTitle: String,
    val subtitle: String
) {
    SCRIPT(0, "1", "Script", "Write, paste, or extract your video script"),
    PLATFORM_ENGINE(1, "2", "Setup", "Platform, languages & MSR engine"),
    OUTPUTS(2, "3", "Outputs", "Select SEO pack & hashtag count"),
    RESULTS(3, "4", "Results", "Generated SEO assets & Local Editor")
}

data class StudioUiState(
    val currentStep: StudioWizardStep = StudioWizardStep.SCRIPT,
    val highestUnlockedStep: StudioWizardStep = StudioWizardStep.SCRIPT,
    val generationStageLabel: String = "",
    val videoLinkInput: String = "",
    val isExtractingLink: Boolean = false,
    val linkExtractFeedback: String? = null,
    val linkExtractFailed: Boolean = false,
    val isExtractingVideo: Boolean = false,
    val videoExtractProgress: Float = 0f,
    val videoExtractStage: String = "",
    val videosExtractedThisSession: Int = 0,
    val scriptText: String = "",
    val selectedPlatform: PlatformPreset = PlatformPreset.YOUTUBE_LONG,
    val inputLanguage: String = "Auto-Detect",
    val outputLanguage: String = "English",
    val selectedEngineId: String = "msr_seo",
    val toggleTitle: Boolean = true,
    val toggleDescription: Boolean = true,
    val toggleHashtags: Boolean = true,
    val hashtagCount: Int = 10,
    val toggleKeywords: Boolean = true,
    val isGenerating: Boolean = false,
    val isTranslating: Boolean = false,
    val result: StudioGenerationResult? = null,
    val activeResultTab: EditTarget = EditTarget.TITLE,
    val chatTarget: EditTarget = EditTarget.TITLE,
    val chatPrompt: String = "",
    val chatExpanded: Boolean = false,
    val isChatProcessing: Boolean = false,
    val chatMessages: List<ChatEditMessage> = emptyList()
)

data class ReferralWalletSummary(
    val pendingHoldInr: Int = 0,
    val totalUnlockedInr: Int = 0,
    val reservedOrPaidInr: Int = 0,
    val availableToWithdrawInr: Int = 0,
    val totalReferrals: Int = 0
)

data class AdminDashboardState(
    val isAdmin: Boolean = false,
    val isLoading: Boolean = false,
    val isExportingSnapshot: Boolean = false,
    val allUsers: List<UserProfile> = emptyList(),
    val selectedUserLogs: List<CreditLog> = emptyList(),
    val selectedInspectUser: UserProfile? = null,
    val aiProviderSecrets: AiProviderAdminSecrets = AiProviderAdminSecrets(),
    val totalUsageEvents30d: Int = 0,
    val totalCreditsConsumed30d: Long = 0L,
    val totalCloudProjectBackups: Int = 0,
    val dailyTrend30d: List<MinesafFirestoreRepository.DailyUsageTrendPoint> = emptyList(),
    val usageByModel: Map<String, Int> = emptyMap(),
    val lastSnapshotFileName: String? = null
)

class MinesafMainViewModel(
    private val appContext: Context,
    private val currentUserId: String,
    private val firestoreRepository: MinesafFirestoreRepository,
    private val commerceRepository: MinesafCommerceRepository,
    private val aiRepository: MinesafAiRepository,
    private val localDb: MinesafDatabase,
    private val preferencesRepository: PreferencesRepository
) : ViewModel() {

    companion object {
        private const val TAG = "MinesafMainVM"

        fun provideFactory(context: Context, currentUserId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appCtx = context.applicationContext
                val db = runCatching {
                    FirebaseFirestore.getInstance(appCtx.getString(R.string.firestore_database_id))
                }.getOrElse {
                    FirebaseFirestore.getInstance()
                }
                val coreRepo = MinesafFirestoreRepository(db)
                MinesafMainViewModel(
                    appContext = appCtx,
                    currentUserId = currentUserId,
                    firestoreRepository = coreRepo,
                    commerceRepository = MinesafCommerceRepository(coreRepo),
                    aiRepository = MinesafAiRepository(),
                    localDb = MinesafDatabase.getInstance(appCtx),
                    preferencesRepository = PreferencesRepository(appCtx)
                )
            }
        }
    }

    val userPreferences: StateFlow<UserAppPreferences> = preferencesRepository.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserAppPreferences())

    private val _userProfile = MutableStateFlow<UserProfile?>(null)
    val userProfile: StateFlow<UserProfile?> = _userProfile.asStateFlow()

    private val _sessionDisplaced = MutableStateFlow(false)
    val sessionDisplaced: StateFlow<Boolean> = _sessionDisplaced.asStateFlow()

    private val _pendingDeletedCreditLogIds = MutableStateFlow<Set<String>>(emptySet())

    val creditLogs: StateFlow<List<CreditLog>> = combine(
        firestoreRepository.observeCreditLogs30Days(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing credit logs", firestoreError ?: error)
                emit(emptyList())
            },
        _pendingDeletedCreditLogIds
    ) { logs, pendingDeleted ->
        if (pendingDeleted.isEmpty()) logs else logs.filterNot { it.id in pendingDeleted }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val localProjects: StateFlow<List<ProjectEntity>> = localDb.projectDao().observeProjects(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val projectVersions: StateFlow<List<ProjectVersionEntity>> = localDb.projectDao().observeAllVersions(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val brandKit: StateFlow<BrandKitEntity?> = localDb.brandKitDao().observeBrandKit(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    // --- Real-Time Synced Admin Configs ---
    private val _engines = MutableStateFlow(defaultAiEngines())
    val engines: StateFlow<List<AiEngineConfig>> = _engines.asStateFlow()

    val plansConfig: StateFlow<PlansConfig> = firestoreRepository.observePlansConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PlansConfig())

    val referralConfig: StateFlow<ReferralConfig> = firestoreRepository.observeReferralConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ReferralConfig())

    val supportConfig: StateFlow<SupportConfig> = firestoreRepository.observeSupportConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), SupportConfig())

    val promoConfig: StateFlow<PromoConfig> = firestoreRepository.observePromoConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PromoConfig())

    val cmsConfig: StateFlow<CmsConfig> = firestoreRepository.observeCmsConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), CmsConfig())

    val apiProvidersConfig: StateFlow<ApiProvidersConfig> = firestoreRepository.observeApiProvidersConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ApiProvidersConfig())

    val adsConfig: StateFlow<AdsConfig> = firestoreRepository.observeAdsConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AdsConfig())

    val studioControls: StateFlow<StudioControlsConfig> = firestoreRepository.observeStudioControlsConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StudioControlsConfig())

    val isAdFreeUser: StateFlow<Boolean> = userProfile
        .map { it?.hasActivePaidPlan() == true }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    // --- Live Commerce, Payment Ledger, Referrals & Notifications ---
    val myPaymentRecords: StateFlow<List<PaymentRecord>> = commerceRepository.observeMyPaymentRecords(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val visiblePaymentRecords: StateFlow<List<PaymentRecord>> = combine(
        myPaymentRecords,
        userPreferences
    ) { records, prefs ->
        val hidden = prefs.hiddenPaymentRecordIds
        records.filter { record ->
            val isLegacyCreditPack =
                record.planName.contains("credit", ignoreCase = true) ||
                record.planId.contains("credit", ignoreCase = true) ||
                record.paymentId.startsWith("PAY_RZP_TEST_", ignoreCase = true)
            !isLegacyCreditPack && paymentRecordHistoryKey(record) !in hidden
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val lifetimeSpendInr: StateFlow<Long> = combine(userProfile, myPaymentRecords) { profile, records ->
        val recordSum = records.filter { it.status == "successful" }.sumOf { it.amountInr }
        maxOf(profile?.totalPaidInr ?: 0L, recordSum)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0L)

    val notifications: StateFlow<List<UserNotification>> = combine(
        commerceRepository.observeNotifications(currentUserId),
        userProfile
    ) { list, profile ->
        val isPaid = profile?.hasActivePaidPlan() == true
        list.filter { notif ->
            if (!notif.isBroadcast) return@filter true
            val target = notif.targetPlan.lowercase()
            when (target) {
                "free" -> !isPaid
                "paid", "pro", "enterprise" -> isPaid
                else -> true
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val unreadNotificationCount: StateFlow<Int> = notifications
        .map { list -> list.count { !it.isBroadcast && !it.read } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val pendingReports: StateFlow<List<PendingSubscriptionReport>> = commerceRepository.observeMyPendingReports(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val referralRewards: StateFlow<List<ReferralReward>> = commerceRepository.observeMyReferralRewards(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val withdrawalRequests: StateFlow<List<WithdrawalRequest>> = commerceRepository.observeMyWithdrawalRequests(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val referralWalletSummary: StateFlow<ReferralWalletSummary> = combine(
        referralRewards,
        withdrawalRequests
    ) { rewards, withdrawals ->
        val now = System.currentTimeMillis()
        var pendingHold = 0
        var totalUnlocked = 0
        for (r in rewards) {
            if (r.status == "cancelled") continue
            if (r.isUnlockedNow(now)) {
                totalUnlocked += r.bonusInr.toInt()
            } else {
                pendingHold += r.bonusInr.toInt()
            }
        }
        val reservedOrPaid = withdrawals
            .filter { it.status == "pending" || it.status == "processing" || it.status == "successful" }
            .sumOf { it.amountInr.toInt() }
        ReferralWalletSummary(
            pendingHoldInr = pendingHold,
            totalUnlockedInr = totalUnlocked,
            reservedOrPaidInr = reservedOrPaid,
            availableToWithdrawInr = (totalUnlocked - reservedOrPaid).coerceAtLeast(0),
            totalReferrals = rewards.count { it.status != "cancelled" }
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ReferralWalletSummary())

    private val _showPromoPopup = MutableStateFlow(false)
    val showPromoPopup: StateFlow<Boolean> = _showPromoPopup.asStateFlow()

    private val _studioState = MutableStateFlow(StudioUiState())
    val studioState: StateFlow<StudioUiState> = _studioState.asStateFlow()

    private val _scriptAnalysis = MutableStateFlow<ScriptAnalysisResult?>(null)
    val scriptAnalysis: StateFlow<ScriptAnalysisResult?> = _scriptAnalysis.asStateFlow()

    private val _isAnalyzingScript = MutableStateFlow(false)
    val isAnalyzingScript: StateFlow<Boolean> = _isAnalyzingScript.asStateFlow()

    private val _isSyncingCloud = MutableStateFlow(false)
    val isSyncingCloud: StateFlow<Boolean> = _isSyncingCloud.asStateFlow()

    private val _isProcessingCommerce = MutableStateFlow(false)
    val isProcessingCommerce: StateFlow<Boolean> = _isProcessingCommerce.asStateFlow()

    private val _checkoutStatusLabel = MutableStateFlow<String?>(null)
    val checkoutStatusLabel: StateFlow<String?> = _checkoutStatusLabel.asStateFlow()

    private val _lastPaymentReceipt = MutableStateFlow<PaymentCheckoutReceipt?>(null)
    val lastPaymentReceipt: StateFlow<PaymentCheckoutReceipt?> = _lastPaymentReceipt.asStateFlow()

    private val _adminState = MutableStateFlow(AdminDashboardState())
    val adminState: StateFlow<AdminDashboardState> = _adminState.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _errorBanner = MutableStateFlow<String?>(null)
    val errorBanner: StateFlow<String?> = _errorBanner.asStateFlow()

    private var promoAlreadyChecked = false
    private var userModifiedHashtags = false
    private var aiEnginesObserverJob: Job? = null
    private val serverAiApiService = ServerAiApiService()

    init {
        observeProfileAndGuard()
        observeRemoteConfigs()
        observeRazorpayResults()
        viewModelScope.launch {
            firestoreRepository.pruneExpiredCreditLogs(currentUserId)
        }
    }

    private fun observeProfileAndGuard() {
        viewModelScope.launch {
            firestoreRepository.observeUserProfile(currentUserId)
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    Log.w(TAG, "Profile observer error", firestoreError ?: error)
                    _errorBanner.value = (firestoreError ?: error).localizedMessage ?: "Failed to sync profile."
                }
                .collect { profile ->
                    if (profile != null) {
                        _userProfile.value = profile
                        // Ensure unique referral code (fsqnovXXXX / msrXXXX) is always assigned
                        if (!DeviceUtils.isValidReferralCodeFormat(profile.referralCode)) {
                            firestoreRepository.ensureReferralCodeAssigned(profile, referralConfig.value.codePrefix)
                        }
                        // Run 12:00 AM reset (when enabled) OR automatic queued plan advancement if active plan expired
                        val now = System.currentTimeMillis()
                        val planExpMillis = profile.planExpiresAt?.toDate()?.time
                        val paidPlanExpired = profile.planId != "free" && profile.planId.isNotBlank() &&
                            (planExpMillis == null || planExpMillis <= now)
                        val needMidnightSync = studioControls.value.midnightResetEnabled &&
                            profile.lastResetDate != DeviceUtils.formatDateKey()
                        if (needMidnightSync || paidPlanExpired) {
                            firestoreRepository.ensureMidnightCreditReset(profile)
                        }
                        evaluatePromoPopup()
                    }
                }
        }
    }

    private fun observeRemoteConfigs() {
        viewModelScope.launch {
            val isAdmin = firestoreRepository.isCurrentUserAdmin()
            _adminState.update { it.copy(isAdmin = isAdmin) }

            aiEnginesObserverJob?.cancel()
            aiEnginesObserverJob = viewModelScope.launch {
                firestoreRepository.observeAiEngines().collect { liveEngines ->
                    applyEnginesUpdate(liveEngines)
                }
            }
            viewModelScope.launch {
                promoConfig.collect { evaluatePromoPopup() }
            }
            viewModelScope.launch {
                studioControls.collect { ctrl ->
                    _studioState.update { st ->
                        val nextHashtags = if (!userModifiedHashtags) {
                            ctrl.safeDefaultHashtags
                        } else {
                            st.hashtagCount.coerceIn(ctrl.safeMinHashtags, ctrl.safeMaxHashtags)
                        }
                        st.copy(hashtagCount = nextHashtags)
                    }
                }
            }
        }
    }

    private fun observeRazorpayResults() {
        viewModelScope.launch {
            RazorpayCheckoutBridge.events.collect { event ->
                when (event) {
                    is RazorpayCheckoutEvent.Success -> {
                        val profile = _userProfile.value ?: return@collect
                        val effectiveGst = plansConfig.value.effectiveGstPercent
                        val resolvedMode = plansConfig.value.effectiveMode
                        val matchedPlan = plansConfig.value.plans.firstOrNull { it.id == event.planId }
                            ?: SubscriptionPlanConfig(
                                id = event.planId,
                                name = event.planName,
                                durationDays = 30,
                                priceInr = event.baseAmountInr,
                                gstPercent = effectiveGst,
                                dailyCredits = 40
                            )
                        // STRICT GUARD: Reject any non-genuine or blank Razorpay payment ID
                        if (!RazorpayCheckoutBridge.isValidPaymentId(event.paymentId)) {
                            val invalidMsg = "Payment was not completed (invalid Razorpay payment reference). No subscription was activated."
                            if (event.paymentRecordDocId.isNotBlank()) {
                                commerceRepository.markPaymentRecordFailed(
                                    paymentRecordDocId = event.paymentRecordDocId,
                                    reason = "Cancelled / invalid reference: $invalidMsg"
                                )
                            }
                            _errorBanner.value = invalidMsg
                            _lastPaymentReceipt.value = PaymentCheckoutReceipt(
                                success = false,
                                subscriptionId = event.subscriptionId,
                                paymentId = "",
                                planId = matchedPlan.id,
                                planName = matchedPlan.name,
                                baseAmountInr = event.baseAmountInr,
                                gstAmountInr = event.gstAmountInr,
                                totalAmountInr = event.totalAmountInr,
                                queued = event.isQueuedPurchase,
                                mode = resolvedMode,
                                message = invalidMsg,
                                cancelled = true
                            )
                            return@collect
                        }

                        _isProcessingCommerce.value = true
                        try {
                            var verificationMethod = "razorpay_sdk"
                            val providersCfg = apiProvidersConfig.value
                            if (providersCfg.hasValidHttpsBackend) {
                                val idToken = runCatching {
                                    Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
                                }.getOrNull().orEmpty()
                                if (idToken.isBlank()) {
                                    val reason = "Session expired before payment verification could complete. No subscription was activated."
                                    commerceRepository.markPaymentRecordFailed(
                                        paymentRecordDocId = event.paymentRecordDocId,
                                        reason = reason,
                                        verificationMethod = "server_hmac"
                                    )
                                    _errorBanner.value = reason
                                    _lastPaymentReceipt.value = PaymentCheckoutReceipt(
                                        success = false,
                                        subscriptionId = event.subscriptionId,
                                        paymentId = event.paymentId,
                                        planId = matchedPlan.id,
                                        planName = matchedPlan.name,
                                        baseAmountInr = event.baseAmountInr,
                                        gstAmountInr = event.gstAmountInr,
                                        totalAmountInr = event.totalAmountInr,
                                        queued = event.isQueuedPurchase,
                                        mode = resolvedMode,
                                        message = reason
                                    )
                                    return@collect
                                }
                                val serverVerify = serverAiApiService.verifyRazorpayPayment(
                                    backendBaseUrl = providersCfg.backendBaseUrl,
                                    firebaseIdToken = idToken,
                                    paymentId = event.paymentId,
                                    orderId = event.orderId,
                                    signature = event.signature,
                                    subscriptionId = event.subscriptionId,
                                    planId = event.planId,
                                    amountInr = event.totalAmountInr
                                )
                                if (serverVerify.isFailure || serverVerify.getOrNull() != true) {
                                    val reason = serverVerify.exceptionOrNull()?.localizedMessage
                                        ?: "Razorpay server signature verification was not confirmed. No subscription was activated."
                                    commerceRepository.markPaymentRecordFailed(
                                        paymentRecordDocId = event.paymentRecordDocId,
                                        reason = reason,
                                        verificationMethod = "server_hmac"
                                    )
                                    _errorBanner.value = reason
                                    _lastPaymentReceipt.value = PaymentCheckoutReceipt(
                                        success = false,
                                        subscriptionId = event.subscriptionId,
                                        paymentId = event.paymentId,
                                        planId = matchedPlan.id,
                                        planName = matchedPlan.name,
                                        baseAmountInr = event.baseAmountInr,
                                        gstAmountInr = event.gstAmountInr,
                                        totalAmountInr = event.totalAmountInr,
                                        queued = event.isQueuedPurchase,
                                        mode = resolvedMode,
                                        message = reason
                                    )
                                    return@collect
                                }
                                verificationMethod = "server_hmac"
                            }

                            val res = commerceRepository.activateOrQueueSubscriptionPlan(
                                profile = profile,
                                plan = matchedPlan,
                                paymentId = event.paymentId,
                                subscriptionId = event.subscriptionId,
                                totalPaidInr = event.totalAmountInr,
                                referralConfig = referralConfig.value
                            )
                            res.onSuccess { (_, wasQueued) ->
                                commerceRepository.finalizePaymentRecordSuccess(
                                    paymentRecordDocId = event.paymentRecordDocId,
                                    paymentId = event.paymentId,
                                    orderId = event.orderId,
                                    signature = event.signature,
                                    queued = wasQueued,
                                    verificationMethod = verificationMethod,
                                    fallbackProfile = profile,
                                    fallbackPlan = matchedPlan,
                                    fallbackSubscriptionId = event.subscriptionId,
                                    fallbackBaseAmountInr = event.baseAmountInr,
                                    fallbackGstAmountInr = event.gstAmountInr,
                                    fallbackTotalInr = event.totalAmountInr,
                                    fallbackMode = resolvedMode
                                )
                                val msg = if (wasQueued) {
                                    "${matchedPlan.name} (${event.subscriptionId}) queued! Auto-activates next."
                                } else {
                                    "${matchedPlan.name} (${event.subscriptionId}) activated — 100% Ad-Free unlocked!"
                                }
                                _toastMessage.value = msg
                                _lastPaymentReceipt.value = PaymentCheckoutReceipt(
                                    success = true,
                                    subscriptionId = event.subscriptionId,
                                    paymentId = event.paymentId,
                                    planId = matchedPlan.id,
                                    planName = matchedPlan.name,
                                    baseAmountInr = event.baseAmountInr,
                                    gstAmountInr = event.gstAmountInr,
                                    totalAmountInr = event.totalAmountInr,
                                    queued = wasQueued,
                                    mode = resolvedMode,
                                    message = msg
                                )
                            }.onFailure { err ->
                                val failMsg = "Payment received (${event.paymentId} • ${event.subscriptionId}), but activation failed: ${err.localizedMessage}. Tap Report Pending Subscription below."
                                _errorBanner.value = failMsg
                                _lastPaymentReceipt.value = PaymentCheckoutReceipt(
                                    success = false,
                                    subscriptionId = event.subscriptionId,
                                    paymentId = event.paymentId,
                                    planId = matchedPlan.id,
                                    planName = matchedPlan.name,
                                    baseAmountInr = event.baseAmountInr,
                                    gstAmountInr = event.gstAmountInr,
                                    totalAmountInr = event.totalAmountInr,
                                    queued = event.isQueuedPurchase,
                                    mode = resolvedMode,
                                    message = failMsg
                                )
                            }
                        } finally {
                            _isProcessingCommerce.value = false
                        }
                    }

                    is RazorpayCheckoutEvent.Failure -> {
                        val resolvedMode = plansConfig.value.effectiveMode
                        val note = if (event.isCancelled) {
                            if (event.message.contains("cancel", ignoreCase = true)) {
                                event.message
                            } else {
                                "Cancelled by user: ${event.message}"
                            }
                        } else {
                            event.message
                        }
                        if (event.paymentRecordDocId.isNotBlank()) {
                            commerceRepository.markPaymentRecordFailed(
                                paymentRecordDocId = event.paymentRecordDocId,
                                reason = note
                            )
                        }
                        val prefix = if (event.isCancelled) "Payment cancelled" else "Payment not completed"
                        val failText = "$prefix (${event.subscriptionId.ifBlank { "checkout" }}): ${event.message}"
                        _errorBanner.value = failText
                        if (event.subscriptionId.isNotBlank()) {
                            _lastPaymentReceipt.value = PaymentCheckoutReceipt(
                                success = false,
                                subscriptionId = event.subscriptionId,
                                paymentId = "",
                                planId = event.planId,
                                planName = event.planName,
                                baseAmountInr = event.baseAmountInr,
                                gstAmountInr = event.gstAmountInr,
                                totalAmountInr = event.totalAmountInr,
                                queued = event.isQueuedPurchase,
                                mode = resolvedMode,
                                message = event.message,
                                cancelled = event.isCancelled
                            )
                        }
                    }
                }
            }
        }
    }

    fun dismissPaymentReceipt() {
        _lastPaymentReceipt.value = null
    }

    private fun evaluatePromoPopup() {
        if (promoAlreadyChecked) return
        val promo = promoConfig.value
        if (!promo.enabled) return
        promoAlreadyChecked = true
        _showPromoPopup.value = true
    }

    fun dismissPromoPopup() {
        _showPromoPopup.value = false
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    fun clearError() {
        _errorBanner.value = null
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    // --- Subscriptions (+ GST), In-App Razorpay SDK Checkout, Payment Ledger & Pending Reports ---
    fun launchPlanCheckout(activity: Activity?, plan: SubscriptionPlanConfig) {
        val act = activity
        if (act == null) {
            _errorBanner.value = "Unable to open in-app Razorpay checkout right now."
            return
        }
        val profile = _userProfile.value
        if (profile == null) {
            _errorBanner.value = "Loading creator profile... please try again."
            return
        }
        val cfg = plansConfig.value
        if (!cfg.razorpayEnabled) {
            _errorBanner.value = "Subscriptions checkout is temporarily paused by Admin."
            return
        }
        if (!cfg.hasValidRazorpayKey) {
            _errorBanner.value = "Razorpay API Key ID is not configured yet. Connect your Razorpay Key ID & Secret in the Admin Panel first."
            return
        }
        val effectiveGst = cfg.effectiveGstPercent
        var resolvedBase = plan.priceInr
        var resolvedGst = plan.gstAmountInr(effectiveGst)
        var resolvedTotal = plan.totalWithGstInr(effectiveGst)
        val isQueued = profile.hasActivePaidPlan()
        val providersCfg = apiProvidersConfig.value

        viewModelScope.launch {
            _isProcessingCommerce.value = true
            _errorBanner.value = null
            _checkoutStatusLabel.value = "Preparing secure Razorpay checkout..."
            try {
                val subId = DeviceUtils.generateSubscriptionId()
                var effectiveKeyId = RazorpayCheckoutBridge.sanitizeKeyId(cfg.razorpayKeyId)
                var effectiveMode = RazorpayCheckoutBridge.resolveModeForKey(effectiveKeyId, cfg.effectiveMode)
                var razorpayOrderId = ""
                var preCreatedDocId = ""

                // 1. If Server Backend URL is configured, create an official Razorpay Order using Key ID + Key Secret
                if (providersCfg.hasValidHttpsBackend) {
                    _checkoutStatusLabel.value = "Creating secure Razorpay Order..."
                    val idToken = runCatching {
                        Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
                    }.getOrNull().orEmpty()
                    if (idToken.isBlank()) {
                        val msg = "Session expired. Please sign in again to initiate checkout."
                        _errorBanner.value = msg
                        return@launch
                    }
                    val orderRes = serverAiApiService.createRazorpayOrder(
                        backendBaseUrl = providersCfg.backendBaseUrl,
                        firebaseIdToken = idToken,
                        planId = plan.id,
                        subscriptionId = subId,
                        amountInr = resolvedTotal
                    )
                    if (orderRes.isFailure) {
                        val errMsg = orderRes.exceptionOrNull()?.localizedMessage
                            ?: "Could not create Razorpay Order from server backend."
                        commerceRepository.createInitiatedPaymentRecord(
                            profile = profile,
                            subscriptionId = subId,
                            plan = plan,
                            baseAmountInr = resolvedBase,
                            gstAmountInr = resolvedGst,
                            totalPaidInr = resolvedTotal,
                            mode = effectiveMode,
                            verificationMethod = "razorpay_sdk",
                            queued = isQueued,
                            initialStatus = "failed",
                            adminNote = errMsg
                        )
                        _errorBanner.value = errMsg
                        _lastPaymentReceipt.value = PaymentCheckoutReceipt(
                            success = false,
                            subscriptionId = subId,
                            paymentId = "",
                            planId = plan.id,
                            planName = plan.name,
                            baseAmountInr = resolvedBase,
                            gstAmountInr = resolvedGst,
                            totalAmountInr = resolvedTotal,
                            queued = isQueued,
                            mode = effectiveMode,
                            message = errMsg
                        )
                        return@launch
                    }
                    val order = orderRes.getOrThrow()
                    razorpayOrderId = order.orderId
                    if (order.keyId.isNotBlank()) {
                        effectiveKeyId = RazorpayCheckoutBridge.sanitizeKeyId(order.keyId)
                        effectiveMode = RazorpayCheckoutBridge.resolveModeForKey(effectiveKeyId, order.mode)
                    }
                    if (order.amountInr >= 1) {
                        resolvedTotal = order.amountInr
                        resolvedBase = order.baseAmountInr
                        resolvedGst = order.gstAmountInr
                    }
                    preCreatedDocId = order.paymentRecordDocId
                }

                // 2. Preflight verify Razorpay Key ID (+ Order ID) without false-blocking valid keys
                _checkoutStatusLabel.value = "Verifying Razorpay gateway connection..."
                val preflight = RazorpayCheckoutBridge.preflightCheck(
                    keyId = effectiveKeyId,
                    amountPaise = resolvedTotal.toLong() * 100L,
                    orderId = razorpayOrderId
                )
                if (!preflight.ok) {
                    if (preCreatedDocId.isNotBlank()) {
                        commerceRepository.markPaymentRecordFailed(preCreatedDocId, preflight.errorMessage)
                    } else {
                        commerceRepository.createInitiatedPaymentRecord(
                            profile = profile,
                            subscriptionId = subId,
                            plan = plan,
                            baseAmountInr = resolvedBase,
                            gstAmountInr = resolvedGst,
                            totalPaidInr = resolvedTotal,
                            mode = effectiveMode,
                            verificationMethod = "razorpay_sdk",
                            queued = isQueued,
                            initialStatus = "failed",
                            orderId = razorpayOrderId,
                            adminNote = preflight.errorMessage
                        )
                    }
                    _errorBanner.value = preflight.errorMessage
                    _lastPaymentReceipt.value = PaymentCheckoutReceipt(
                        success = false,
                        subscriptionId = subId,
                        paymentId = "",
                        planId = plan.id,
                        planName = plan.name,
                        baseAmountInr = resolvedBase,
                        gstAmountInr = resolvedGst,
                        totalAmountInr = resolvedTotal,
                        queued = isQueued,
                        mode = effectiveMode,
                        message = preflight.errorMessage
                    )
                    return@launch
                }

                // 3. Record initiated ledger entry (or reuse server-created record docId)
                val recDocId = if (preCreatedDocId.isNotBlank()) {
                    preCreatedDocId
                } else {
                    commerceRepository.createInitiatedPaymentRecord(
                        profile = profile,
                        subscriptionId = subId,
                        plan = plan,
                        baseAmountInr = resolvedBase,
                        gstAmountInr = resolvedGst,
                        totalPaidInr = resolvedTotal,
                        mode = effectiveMode,
                        verificationMethod = "razorpay_sdk",
                        queued = isQueued,
                        initialStatus = "initiated",
                        orderId = razorpayOrderId
                    ).getOrNull().orEmpty()
                }

                _checkoutStatusLabel.value = "Launching in-app Razorpay Checkout..."
                val launchRes = RazorpayCheckoutBridge.launchSubscriptionCheckout(
                    activity = act,
                    razorpayKeyId = effectiveKeyId,
                    subscriptionId = subId,
                    paymentRecordDocId = recDocId,
                    planId = plan.id,
                    planName = plan.name,
                    baseAmountInr = resolvedBase,
                    gstAmountInr = resolvedGst,
                    totalAmountInr = resolvedTotal,
                    userEmail = profile.email,
                    userName = profile.fullName,
                    isQueuedPurchase = isQueued,
                    razorpayOrderId = razorpayOrderId
                )
                launchRes.onFailure { err ->
                    val msg = err.localizedMessage ?: "Razorpay checkout could not be launched."
                    if (recDocId.isNotBlank()) commerceRepository.markPaymentRecordFailed(recDocId, msg)
                    _errorBanner.value = msg
                }
            } finally {
                _checkoutStatusLabel.value = null
                _isProcessingCommerce.value = false
            }
        }
    }

    fun submitPendingSubscriptionReport(
        plan: SubscriptionPlanConfig,
        amountPaidInr: Int,
        paymentReference: String,
        issueNote: String,
        subscriptionId: String = "",
        onSuccess: () -> Unit = {}
    ) {
        val profile = _userProfile.value ?: return
        viewModelScope.launch {
            _isProcessingCommerce.value = true
            _errorBanner.value = null
            try {
                commerceRepository.submitPendingSubscriptionReport(
                    profile = profile,
                    plan = plan,
                    amountPaidInr = amountPaidInr,
                    paymentReference = paymentReference,
                    issueNote = issueNote,
                    subscriptionId = subscriptionId
                ).onSuccess {
                    _toastMessage.value = "Pending subscription report sent to Admin for verification."
                    onSuccess()
                }.onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Could not submit report."
                }
            } finally {
                _isProcessingCommerce.value = false
            }
        }
    }

    // --- Referrals, 30-Day Hold & Withdrawals ---
    fun claimReferralCodeManually(rawCode: String, onSuccess: () -> Unit = {}) {
        val profile = _userProfile.value ?: return
        viewModelScope.launch {
            _isProcessingCommerce.value = true
            _errorBanner.value = null
            try {
                commerceRepository.claimReferralCodeManually(profile, rawCode)
                    .onSuccess { applied ->
                        _toastMessage.value = "Referral code '$applied' linked to your account!"
                        onSuccess()
                    }
                    .onFailure { err ->
                        _errorBanner.value = err.localizedMessage ?: "Invalid referral code."
                    }
            } finally {
                _isProcessingCommerce.value = false
            }
        }
    }

    fun submitWithdrawalRequest(
        type: String,
        amountInr: Int,
        voucherBrand: String = "",
        upiId: String = "",
        bankAccountNumber: String = "",
        ifscCode: String = "",
        accountHolderName: String = "",
        onSuccess: () -> Unit = {}
    ) {
        val profile = _userProfile.value ?: return
        val available = referralWalletSummary.value.availableToWithdrawInr
        viewModelScope.launch {
            _isProcessingCommerce.value = true
            _errorBanner.value = null
            try {
                commerceRepository.submitWithdrawalRequest(
                    profile = profile,
                    type = type,
                    amountInr = amountInr,
                    availableUnlockedInr = available,
                    referralConfig = referralConfig.value,
                    voucherBrand = voucherBrand,
                    upiId = upiId,
                    bankAccountNumber = bankAccountNumber,
                    ifscCode = ifscCode,
                    accountHolderName = accountHolderName
                ).onSuccess {
                    _toastMessage.value = "Withdrawal request for ₹$amountInr submitted to Admin!"
                    onSuccess()
                }.onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Withdrawal request failed."
                }
            } finally {
                _isProcessingCommerce.value = false
            }
        }
    }

    fun markNotificationRead(notification: UserNotification) {
        if (notification.isBroadcast || notification.read || notification.id.isBlank()) return
        viewModelScope.launch {
            commerceRepository.markNotificationRead(currentUserId, notification.id)
        }
    }

    // --- Studio State & 4-Step SEO Wizard ---
    fun updateStudio(transform: (StudioUiState) -> StudioUiState) {
        _studioState.update(transform)
    }

    fun continueWizardStep() {
        val state = _studioState.value
        _errorBanner.value = null
        when (state.currentStep) {
            StudioWizardStep.SCRIPT -> {
                if (state.scriptText.trim().length < 10) {
                    _errorBanner.value = "Enter at least 10 characters of script, extract from a link, or upload a clip first."
                    return
                }
                val nextUnlocked = if (state.highestUnlockedStep.stepIndex < StudioWizardStep.PLATFORM_ENGINE.stepIndex) {
                    StudioWizardStep.PLATFORM_ENGINE
                } else state.highestUnlockedStep
                _studioState.update {
                    it.copy(currentStep = StudioWizardStep.PLATFORM_ENGINE, highestUnlockedStep = nextUnlocked)
                }
            }
            StudioWizardStep.PLATFORM_ENGINE,
            StudioWizardStep.OUTPUTS -> {
                val chosenEngine = currentSelectedEngine()
                if (!chosenEngine.enabled) {
                    _errorBanner.value = "No AI model is currently enabled. Contact Admin or check back soon."
                    return
                }
                generateAssets()
            }
            StudioWizardStep.RESULTS -> Unit
        }
    }

    fun goBackWizardStep() {
        val state = _studioState.value
        _errorBanner.value = null
        val previous = when (state.currentStep) {
            StudioWizardStep.SCRIPT -> StudioWizardStep.SCRIPT
            StudioWizardStep.PLATFORM_ENGINE,
            StudioWizardStep.OUTPUTS -> StudioWizardStep.SCRIPT
            StudioWizardStep.RESULTS -> StudioWizardStep.PLATFORM_ENGINE
        }
        _studioState.update { it.copy(currentStep = previous) }
    }

    fun jumpToWizardStep(step: StudioWizardStep) {
        val state = _studioState.value
        val normalizedStep = if (step == StudioWizardStep.OUTPUTS) StudioWizardStep.PLATFORM_ENGINE else step
        if (normalizedStep == state.currentStep) return
        val canJump = normalizedStep == StudioWizardStep.SCRIPT ||
            (normalizedStep == StudioWizardStep.PLATFORM_ENGINE && state.scriptText.trim().length >= 10) ||
            (normalizedStep == StudioWizardStep.RESULTS && (state.result != null || state.isGenerating))
        if (canJump) {
            _errorBanner.value = null
            _studioState.update {
                it.copy(
                    currentStep = normalizedStep,
                    highestUnlockedStep = if (normalizedStep.stepIndex > it.highestUnlockedStep.stepIndex) normalizedStep else it.highestUnlockedStep
                )
            }
        } else if (normalizedStep == StudioWizardStep.PLATFORM_ENGINE && state.scriptText.trim().length < 10) {
            _errorBanner.value = "Add at least 10 characters of script or extract from a link/video first."
        }
    }

    fun startNewStudioSession() {
        _errorBanner.value = null
        _studioState.update { current ->
            StudioUiState(
                selectedPlatform = current.selectedPlatform,
                inputLanguage = current.inputLanguage,
                outputLanguage = current.outputLanguage,
                selectedEngineId = current.selectedEngineId,
                hashtagCount = current.hashtagCount
            )
        }
        _toastMessage.value = "Started a fresh SEO Studio project."
    }

    fun selectPlatform(preset: PlatformPreset) {
        _studioState.update { it.copy(selectedPlatform = preset) }
    }

    private fun applyEnginesUpdate(loadedEngines: List<AiEngineConfig>) {
        val previous = _engines.value
        val normalized = normalizeAiEngines(loadedEngines)
        _engines.value = normalized
        val currentId = _studioState.value.selectedEngineId
        val currentMatch = normalized.firstOrNull { it.id == currentId }
        if (currentMatch == null || !currentMatch.enabled) {
            val fallback = normalized.firstOrNull { it.enabled } ?: normalized.first()
            if (fallback.id != currentId) {
                _studioState.update { it.copy(selectedEngineId = fallback.id) }
                val wasPreviouslyEnabled = previous.firstOrNull { it.id == currentId }?.enabled == true
                if (wasPreviouslyEnabled && currentMatch != null && !currentMatch.enabled) {
                    _toastMessage.value = if (fallback.enabled) {
                        "${currentMatch.displayName} was disabled by Admin. Switched to ${fallback.displayName}."
                    } else {
                        "All AI models are currently disabled by Admin."
                    }
                }
            }
        }
    }

    fun selectEngine(engineId: String) {
        val target = _engines.value.firstOrNull { it.id == engineId } ?: return
        if (!target.enabled) {
            _toastMessage.value = "${target.displayName}: ${target.effectiveDisabledReason}"
            return
        }
        _errorBanner.value = null
        _studioState.update { it.copy(selectedEngineId = target.id) }
    }

    fun currentSelectedEngine(): AiEngineConfig {
        val id = _studioState.value.selectedEngineId
        val all = _engines.value.ifEmpty { defaultAiEngines() }
        val exact = all.firstOrNull { it.id == id }
        if (exact != null && exact.enabled) return exact
        return all.firstOrNull { it.enabled } ?: exact ?: all.first()
    }

    fun setHashtagCount(count: Int) {
        userModifiedHashtags = true
        val ctrl = studioControls.value
        val clamped = count.coerceIn(ctrl.safeMinHashtags, ctrl.safeMaxHashtags)
        _studioState.update { it.copy(hashtagCount = clamped) }
    }

    fun extractFromVideoLink() {
        val currentProviders = apiProvidersConfig.value
        val ctrl = studioControls.value
        if (!ctrl.pasteLinkEnabled || !currentProviders.pasteLinkEnabled) {
            _studioState.update {
                it.copy(
                    linkExtractFailed = true,
                    linkExtractFeedback = currentProviders.effectivePasteLinkLockMessage
                )
            }
            _toastMessage.value = "Paste Link is currently locked by Admin."
            return
        }
        val link = _studioState.value.videoLinkInput.trim()
        if (link.isBlank()) {
            _studioState.update {
                it.copy(
                    linkExtractFailed = true,
                    linkExtractFeedback = "Paste a YouTube, Shorts, or Instagram Reels link first, or use Write Script."
                )
            }
            return
        }
        viewModelScope.launch {
            _studioState.update {
                it.copy(isExtractingLink = true, linkExtractFailed = false, linkExtractFeedback = null)
            }
            _errorBanner.value = null
            try {
                val result = aiRepository.extractLinkToScript(
                    url = link,
                    apiProvidersConfig = apiProvidersConfig.value
                )
                result.onSuccess { extracted ->
                    _studioState.update { state ->
                        val combined = if (state.scriptText.isBlank()) extracted else "${state.scriptText}\n\n$extracted"
                        state.copy(
                            scriptText = combined.take(5000),
                            linkExtractFailed = false,
                            linkExtractFeedback = "Script extracted into editor — ready for SEO setup."
                        )
                    }
                    _toastMessage.value = "Script extracted into editor."
                }.onFailure { err ->
                    val fallbackMsg = err.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "This link couldn't be extracted. Use Write / Paste Script or Upload Video below."
                    _studioState.update {
                        it.copy(linkExtractFailed = true, linkExtractFeedback = fallbackMsg)
                    }
                }
            } finally {
                _studioState.update { it.copy(isExtractingLink = false) }
            }
        }
    }

    fun extractSpokenScriptFromVideo(uri: Uri) {
        if (!studioControls.value.uploadVideoEnabled) {
            _errorBanner.value = "Upload Video script extraction is currently disabled by Admin."
            return
        }
        viewModelScope.launch {
            _studioState.update {
                it.copy(
                    isExtractingVideo = true,
                    videoExtractProgress = 0.08f,
                    videoExtractStage = "Preparing on-device extractor..."
                )
            }
            _errorBanner.value = null
            try {
                val res = aiRepository.extractSpokenScriptFromVideo(
                    context = appContext,
                    videoUri = uri,
                    inputLanguage = _studioState.value.inputLanguage,
                    onProgress = { progress ->
                        _studioState.update { it.copy(videoExtractProgress = progress) }
                    },
                    onStage = { stage ->
                        _studioState.update { it.copy(videoExtractStage = stage) }
                    }
                )
                res.onSuccess { transcript ->
                    _studioState.update {
                        it.copy(
                            scriptText = transcript.take(5000),
                            videosExtractedThisSession = it.videosExtractedThisSession + 1
                        )
                    }
                    _toastMessage.value = "Script extracted 100% on-device (no server used)."
                }.onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Could not transcribe video on-device."
                }
            } finally {
                _studioState.update {
                    it.copy(
                        isExtractingVideo = false,
                        videoExtractProgress = 0f,
                        videoExtractStage = ""
                    )
                }
            }
        }
    }

    // --- 100% Local On-Device Script-to-SEO Pipeline (Zero Thumbnail Generation) ---
    fun generateAssets(
        overrideTitle: Boolean? = null,
        overrideDescription: Boolean? = null,
        overrideHashtags: Boolean? = null,
        overrideKeywords: Boolean? = null,
        actionLabel: String = "Local SEO Pack Generation"
    ) {
        val state = _studioState.value
        val profile = _userProfile.value
        if (profile == null) {
            _errorBanner.value = "Loading creator profile... please try again."
            return
        }
        val ctrl = studioControls.value
        if (ctrl.maintenanceMode && !_adminState.value.isAdmin) {
            _errorBanner.value = ctrl.maintenanceMessage
            return
        }
        if (ctrl.dailyLimitEnabled) {
            val todayStart = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val todayRuns = creditLogs.value.count {
                it.type == "usage" && ((it.createdAt?.toDate()?.time ?: 0L) >= todayStart)
            }
            val cap = if (profile.hasActivePaidPlan()) ctrl.dailyPaidLimit else ctrl.dailyFreeLimit
            if (todayRuns >= cap) {
                _errorBanner.value = "Daily SEO generation limit reached ($todayRuns/$cap today). Resets at 12:00 AM or upgrade plan."
                return
            }
        }
        if (state.scriptText.trim().length < 10) {
            _errorBanner.value = "Enter at least a short script or topic (10+ characters) before generating."
            return
        }

        val wantTitle = (overrideTitle ?: state.toggleTitle) && ctrl.allowTitleOutput
        val wantDesc = (overrideDescription ?: state.toggleDescription) && ctrl.allowDescriptionOutput
        val wantHashtags = (overrideHashtags ?: state.toggleHashtags) && ctrl.allowHashtagsOutput
        val wantKeywords = (overrideKeywords ?: state.toggleKeywords) && ctrl.allowKeywordsOutput

        if (!wantTitle && !wantDesc && !wantHashtags && !wantKeywords) {
            _errorBanner.value = "Select at least one enabled SEO output (Title, Description, Hashtags, or Keywords)."
            return
        }

        val engine = currentSelectedEngine()
        if (!engine.enabled) {
            _errorBanner.value = "${engine.displayName} is currently disabled by Admin. Please select an active model."
            return
        }
        val clampedHashtags = state.hashtagCount.coerceIn(ctrl.safeMinHashtags, ctrl.safeMaxHashtags)

        viewModelScope.launch {
            val hadExistingResult = state.result != null
            _studioState.update {
                it.copy(
                    currentStep = StudioWizardStep.RESULTS,
                    highestUnlockedStep = StudioWizardStep.RESULTS,
                    isGenerating = true,
                    generationStageLabel = "Preparing local SEO engine & 12:00 AM schedule..."
                )
            }
            _errorBanner.value = null

            try {
                firestoreRepository.logGenerationActivity(
                    profile = profile,
                    actionTitle = "$actionLabel (${state.selectedPlatform.label})",
                    engineName = engine.displayName
                )

                val kit = brandKit.value
                val brandContext = if (kit != null && kit.brandName.isNotBlank()) {
                    "Channel: ${kit.brandName}, Niche: ${kit.niche}, Tone: ${kit.toneStyle}"
                } else ""

                _studioState.update {
                    it.copy(generationStageLabel = "Analyzing script & N-grams locally with ${engine.displayName}...")
                }

                val seoBundle = aiRepository.generateSeoAssets(
                    script = state.scriptText,
                    platform = state.selectedPlatform,
                    inputLanguage = state.inputLanguage,
                    outputLanguage = state.outputLanguage,
                    engine = engine,
                    includeTitle = wantTitle,
                    includeDescription = wantDesc,
                    includeHashtags = wantHashtags,
                    hashtagCount = clampedHashtags,
                    includeKeywords = wantKeywords,
                    brandContext = brandContext,
                    apiProvidersConfig = apiProvidersConfig.value
                ).getOrElse { err ->
                    _errorBanner.value = err.localizedMessage ?: "SEO generation failed."
                    if (!hadExistingResult) {
                        _studioState.update { it.copy(currentStep = StudioWizardStep.PLATFORM_ENGINE) }
                    }
                    return@launch
                }

                val existing = state.result
                val projectId = existing?.projectId?.ifBlank { null } ?: "proj_${UUID.randomUUID().toString().take(10)}"
                val nextVersion = (existing?.versionNumber ?: 0) + 1

                val mergedResult = StudioGenerationResult(
                    projectId = projectId,
                    titles = if (wantTitle && seoBundle.titles.isNotEmpty()) seoBundle.titles else existing?.titles.orEmpty(),
                    favoriteTitleIndex = existing?.favoriteTitleIndex ?: -1,
                    description = if (wantDesc && seoBundle.description.isNotBlank()) seoBundle.description else existing?.description.orEmpty(),
                    hashtags = if (wantHashtags && seoBundle.hashtags.isNotEmpty()) seoBundle.hashtags else existing?.hashtags.orEmpty(),
                    keywords = if (wantKeywords && seoBundle.keywords.isNotEmpty()) seoBundle.keywords else existing?.keywords.orEmpty(),
                    qualityAlignmentScore = seoBundle.qualityScore,
                    seoSyncNote = seoBundle.syncBadgeNote,
                    outputLanguage = state.outputLanguage,
                    aiEngineName = engine.displayName,
                    versionNumber = nextVersion
                )

                val defaultTarget = when {
                    mergedResult.titles.isNotEmpty() -> EditTarget.TITLE
                    mergedResult.description.isNotBlank() -> EditTarget.DESCRIPTION
                    mergedResult.hashtags.isNotEmpty() -> EditTarget.HASHTAGS
                    else -> EditTarget.KEYWORDS
                }

                val welcomeBotMsg = ChatEditMessage(
                    id = UUID.randomUUID().toString(),
                    fromUser = false,
                    target = defaultTarget,
                    text = if (nextVersion == 1) {
                        "Your ${state.selectedPlatform.label} SEO pack is ready via ${engine.displayName}! Pick any tab above or tap a quick action below to refine your Title, Desc, Tags, Keys, or Script."
                    } else {
                        "Updated to v$nextVersion via $actionLabel. Pick a scope tab below to refine or audit."
                    }
                )

                _studioState.update { current ->
                    current.copy(
                        currentStep = StudioWizardStep.RESULTS,
                        highestUnlockedStep = StudioWizardStep.RESULTS,
                        result = mergedResult,
                        activeResultTab = defaultTarget,
                        chatTarget = defaultTarget,
                        chatExpanded = false,
                        chatMessages = current.chatMessages + welcomeBotMsg
                    )
                }
                saveResultToLocalAndCloud(mergedResult, state, actionLabel)
                _toastMessage.value = "Local SEO pack generated with ${engine.displayName}!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "SEO generation failed", e)
                _errorBanner.value = e.localizedMessage ?: "Generation failed."
                if (!hadExistingResult) {
                    _studioState.update { it.copy(currentStep = StudioWizardStep.PLATFORM_ENGINE) }
                }
            } finally {
                _studioState.update { it.copy(isGenerating = false, generationStageLabel = "") }
            }
        }
    }

    fun translateCurrentResultToLanguage(targetLanguage: String) {
        val current = _studioState.value.result ?: return
        viewModelScope.launch {
            _studioState.update { it.copy(isTranslating = true, outputLanguage = targetLanguage) }
            _errorBanner.value = null
            try {
                aiRepository.translateAssetInstant(
                    titles = current.titles,
                    description = current.description,
                    hashtags = current.hashtags,
                    keywords = current.keywords,
                    targetLanguage = targetLanguage,
                    apiProvidersConfig = apiProvidersConfig.value
                ).onSuccess { translated ->
                    val updated = current.copy(
                        titles = translated.titles.ifEmpty { current.titles },
                        description = translated.description.ifBlank { current.description },
                        hashtags = translated.hashtags.ifEmpty { current.hashtags },
                        keywords = translated.keywords.ifEmpty { current.keywords },
                        outputLanguage = targetLanguage,
                        seoSyncNote = translated.syncBadgeNote,
                        versionNumber = current.versionNumber + 1
                    )
                    _studioState.update { it.copy(result = updated) }
                    saveResultToLocalAndCloud(updated, _studioState.value, "Translated to $targetLanguage")
                    _toastMessage.value = "Adapted to $targetLanguage."
                }.onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Translation failed."
                }
            } finally {
                _studioState.update { it.copy(isTranslating = false) }
            }
        }
    }

    // --- Direct Inline Result Edits ---
    fun updateTitleAt(index: Int, newTitle: String) {
        val current = _studioState.value.result ?: return
        if (index !in current.titles.indices) return
        val mutable = current.titles.toMutableList().apply { set(index, newTitle) }
        val updated = current.copy(titles = mutable)
        _studioState.update { it.copy(result = updated) }
        viewModelScope.launch { saveResultToLocalAndCloud(updated, _studioState.value, "Edited Title") }
    }

    fun toggleFavoriteTitle(index: Int) {
        val current = _studioState.value.result ?: return
        val nextFav = if (current.favoriteTitleIndex == index) -1 else index
        val updated = current.copy(favoriteTitleIndex = nextFav)
        _studioState.update { it.copy(result = updated) }
        viewModelScope.launch { saveResultToLocalAndCloud(updated, _studioState.value, "Favorited Title") }
    }

    fun updateDescriptionText(newDesc: String) {
        val current = _studioState.value.result ?: return
        val updated = current.copy(description = newDesc)
        _studioState.update { it.copy(result = updated) }
        viewModelScope.launch { saveResultToLocalAndCloud(updated, _studioState.value, "Edited Description") }
    }

    fun removeHashtag(tag: String) {
        val current = _studioState.value.result ?: return
        val updated = current.copy(hashtags = current.hashtags.filterNot { it == tag })
        _studioState.update { it.copy(result = updated) }
        viewModelScope.launch { saveResultToLocalAndCloud(updated, _studioState.value, "Updated Hashtags") }
    }

    fun addKeyword(keyword: String) {
        val clean = keyword.trim()
        val current = _studioState.value.result ?: return
        if (clean.isBlank() || current.keywords.contains(clean)) return
        val candidate = current.keywords + clean
        if (candidate.joinToString(", ").length > 500) {
            _toastMessage.value = "500-character YouTube tags budget reached."
            return
        }
        val updated = current.copy(keywords = candidate)
        _studioState.update { it.copy(result = updated) }
        viewModelScope.launch { saveResultToLocalAndCloud(updated, _studioState.value, "Added Keyword") }
    }

    fun removeKeyword(keyword: String) {
        val current = _studioState.value.result ?: return
        val updated = current.copy(keywords = current.keywords.filterNot { it == keyword })
        _studioState.update { it.copy(result = updated) }
        viewModelScope.launch { saveResultToLocalAndCloud(updated, _studioState.value, "Removed Keyword") }
    }

    fun setActiveResultTab(tab: EditTarget) {
        if (tab == EditTarget.SCRIPT) return
        _studioState.update {
            it.copy(
                activeResultTab = tab,
                chatTarget = tab
            )
        }
    }

    fun openRefineChatSheet() {
        _studioState.update { state ->
            state.copy(
                chatExpanded = true,
                chatTarget = state.activeResultTab.takeIf { it != EditTarget.SCRIPT } ?: EditTarget.TITLE
            )
        }
    }

    fun closeRefineChatSheet() {
        _studioState.update { it.copy(chatExpanded = false) }
    }

    // --- Interactive Refine with AI Bottom-Sheet Chat Drawer ---
    fun sendChatEditCommand(
        customPrompt: String? = null,
        overrideTarget: EditTarget? = null
    ) {
        val state = _studioState.value
        val prompt = (customPrompt ?: state.chatPrompt).trim()
        if (prompt.isBlank()) return

        val profile = _userProfile.value ?: return
        val engine = currentSelectedEngine()
        if (!engine.enabled) {
            _errorBanner.value = "${engine.displayName} is currently disabled by Admin."
            return
        }
        val target = overrideTarget ?: state.chatTarget

        val userMsg = ChatEditMessage(
            id = UUID.randomUUID().toString(),
            fromUser = true,
            target = target,
            text = prompt,
            sourceInstruction = prompt
        )
        _studioState.update {
            it.copy(
                chatTarget = target,
                chatPrompt = if (customPrompt == null) "" else it.chatPrompt,
                chatExpanded = true,
                isChatProcessing = true,
                chatMessages = it.chatMessages + userMsg
            )
        }

        viewModelScope.launch {
            _errorBanner.value = null
            try {
                firestoreRepository.logGenerationActivity(
                    profile = profile,
                    actionTitle = "SEO Refine: ${target.label}",
                    engineName = engine.displayName
                )

                val currentResult = state.result ?: StudioGenerationResult(
                    projectId = "proj_${UUID.randomUUID().toString().take(10)}",
                    outputLanguage = state.outputLanguage,
                    aiEngineName = engine.displayName
                )

                val currentContent = when (target) {
                    EditTarget.TITLE -> currentResult.titles.joinToString("\n")
                    EditTarget.DESCRIPTION -> currentResult.description
                    EditTarget.HASHTAGS -> currentResult.hashtags.joinToString(" ")
                    EditTarget.KEYWORDS -> currentResult.keywords.joinToString(", ")
                    EditTarget.SCRIPT -> state.scriptText
                }

                val editRes = aiRepository.editTextAssetWithChat(
                    target = target,
                    currentValue = currentContent,
                    scriptContext = state.scriptText,
                    instruction = prompt,
                    outputLanguage = state.outputLanguage,
                    engine = engine,
                    currentTitles = currentResult.titles,
                    currentDescription = currentResult.description,
                    currentHashtags = currentResult.hashtags,
                    currentKeywords = currentResult.keywords,
                    apiProvidersConfig = apiProvidersConfig.value
                )

                editRes.onSuccess { resp ->
                    val botMsg = ChatEditMessage(
                        id = UUID.randomUUID().toString(),
                        fromUser = false,
                        target = target,
                        text = resp.reply,
                        previewHeadline = resp.previewHeadline,
                        previewBody = resp.previewBody,
                        proposedItems = resp.proposedItems,
                        applyKind = resp.applyKind,
                        sourceInstruction = prompt,
                        applied = false
                    )
                    _studioState.update { it.copy(chatMessages = it.chatMessages + botMsg) }
                }.onFailure { err ->
                    val msg = err.localizedMessage ?: "Refinement failed."
                    appendChatReply(target, "Error: $msg")
                    _errorBanner.value = msg
                }
            } finally {
                _studioState.update { it.copy(isChatProcessing = false) }
            }
        }
    }

    fun applyChatProposal(messageId: String) {
        val state = _studioState.value
        val msg = state.chatMessages.firstOrNull { it.id == messageId } ?: return
        if (msg.proposedItems.isEmpty()) return

        val engine = currentSelectedEngine()
        val currentResult = state.result ?: StudioGenerationResult(
            projectId = "proj_${UUID.randomUUID().toString().take(10)}",
            outputLanguage = state.outputLanguage,
            aiEngineName = engine.displayName
        )

        var updatedScript = state.scriptText
        var updatedResult = currentResult
        var resultChanged = false
        var appliedLabel = msg.target.label

        when {
            msg.applyKind == "update_script" -> {
                val revised = msg.proposedItems.firstOrNull().orEmpty().trim()
                if (revised.isNotBlank()) {
                    updatedScript = revised.take(5000)
                }
                appliedLabel = "Script"
            }
            msg.applyKind == "merge_keywords" -> {
                val merged = (msg.proposedItems + currentResult.keywords)
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .distinctBy { it.lowercase() }
                    .let { candidates ->
                        val fitted = mutableListOf<String>()
                        var chars = 0
                        for (kw in candidates) {
                            val nextChars = if (fitted.isEmpty()) kw.length else chars + 2 + kw.length
                            if (nextChars <= 500) {
                                fitted.add(kw)
                                chars = nextChars
                            }
                        }
                        fitted.ifEmpty { candidates.take(10) }
                    }
                updatedResult = currentResult.copy(
                    keywords = merged,
                    versionNumber = currentResult.versionNumber + 1
                )
                resultChanged = true
                appliedLabel = "Keywords"
            }
            else -> {
                updatedResult = when (msg.target) {
                    EditTarget.TITLE -> currentResult.copy(
                        titles = msg.proposedItems.ifEmpty { currentResult.titles },
                        versionNumber = currentResult.versionNumber + 1
                    )
                    EditTarget.DESCRIPTION -> currentResult.copy(
                        description = msg.proposedItems.firstOrNull().orEmpty().ifBlank { currentResult.description },
                        versionNumber = currentResult.versionNumber + 1
                    )
                    EditTarget.HASHTAGS -> currentResult.copy(
                        hashtags = msg.proposedItems.map { if (it.startsWith("#")) it else "#$it" }.ifEmpty { currentResult.hashtags },
                        versionNumber = currentResult.versionNumber + 1
                    )
                    EditTarget.KEYWORDS -> currentResult.copy(
                        keywords = msg.proposedItems.ifEmpty { currentResult.keywords },
                        versionNumber = currentResult.versionNumber + 1
                    )
                    EditTarget.SCRIPT -> {
                        val revised = msg.proposedItems.firstOrNull().orEmpty().trim()
                        if (revised.isNotBlank()) updatedScript = revised.take(5000)
                        currentResult
                    }
                }
                resultChanged = msg.target != EditTarget.SCRIPT
            }
        }

        val updatedMessages = state.chatMessages.map { entry ->
            if (entry.id == messageId) entry.copy(applied = true) else entry
        }
        val nextActiveTab = if (msg.applyKind == "merge_keywords") {
            EditTarget.KEYWORDS
        } else if (msg.target != EditTarget.SCRIPT) {
            msg.target
        } else {
            state.activeResultTab
        }

        _studioState.update {
            it.copy(
                scriptText = updatedScript,
                result = updatedResult,
                activeResultTab = nextActiveTab,
                chatMessages = updatedMessages
            )
        }

        if (resultChanged) {
            viewModelScope.launch {
                saveResultToLocalAndCloud(
                    updatedResult,
                    _studioState.value,
                    "Applied AI ${msg.target.label} edit"
                )
            }
        }
        _toastMessage.value = "Applied to $appliedLabel."
    }

    fun retryChatMessage(message: ChatEditMessage) {
        val retryPrompt = message.sourceInstruction.ifBlank { "Improve ${message.target.label}" }
        sendChatEditCommand(customPrompt = retryPrompt, overrideTarget = message.target)
    }

    private fun appendChatReply(target: EditTarget, text: String) {
        val msg = ChatEditMessage(
            id = UUID.randomUUID().toString(),
            fromUser = false,
            target = target,
            text = text
        )
        _studioState.update { it.copy(chatMessages = it.chatMessages + msg) }
    }

    // --- Projects Save, Export & Cloud Metadata Backup ---
    fun saveCurrentStudioToProjects() {
        val current = _studioState.value.result ?: return
        viewModelScope.launch {
            saveResultToLocalAndCloud(current, _studioState.value, "Saved manually from Studio")
            _toastMessage.value = "SEO pack saved to Projects Workspace."
        }
    }

    fun exportProjectPack(project: ProjectEntity) {
        val titles = parseStringList(project.titlesJson)
        val hashtags = parseStringList(project.hashtagsJson)
        val keywords = parseStringList(project.keywordsJson)
        val formattedPack = buildString {
            appendLine("=== Minesaf AI Video SEO Pack ===")
            appendLine("Project: ${project.projectTitle}")
            appendLine("Platform: ${project.platform} | Language: ${project.outputLanguage} | Model: ${project.aiEngine}")
            appendLine()
            if (titles.isNotEmpty()) {
                appendLine("TITLES:")
                titles.forEachIndexed { idx, t -> appendLine("${idx + 1}. $t") }
                appendLine()
            }
            if (project.descriptionText.isNotBlank()) {
                appendLine("DESCRIPTION:")
                appendLine(project.descriptionText)
                appendLine()
            }
            if (hashtags.isNotEmpty()) {
                appendLine("HASHTAGS:")
                appendLine(hashtags.joinToString(" "))
                appendLine()
            }
            if (keywords.isNotEmpty()) {
                appendLine("KEYWORDS / TAGS:")
                appendLine(keywords.joinToString(", "))
            }
        }.trim()

        runCatching {
            val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(android.content.Intent.EXTRA_SUBJECT, "Minesaf AI SEO Pack: ${project.projectTitle}")
                putExtra(android.content.Intent.EXTRA_TEXT, formattedPack)
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = android.content.Intent.createChooser(shareIntent, "Export Minesaf AI SEO Pack").apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(chooser)
        }
        _toastMessage.value = "Exporting SEO pack for \"${project.projectTitle.take(28)}\""
    }

    private suspend fun saveResultToLocalAndCloud(
        result: StudioGenerationResult,
        studio: StudioUiState,
        changeSummary: String
    ) {
        val now = System.currentTimeMillis()
        val existing = localDb.projectDao().getById(result.projectId)
        val projectTitle = result.titles.firstOrNull()?.take(120)
            ?: studio.scriptText.lineSequence().firstOrNull()?.take(80)
            ?: "Untitled SEO Project"

        val entity = ProjectEntity(
            id = result.projectId,
            ownerUid = currentUserId,
            projectTitle = projectTitle,
            platform = studio.selectedPlatform.label,
            inputLanguage = studio.inputLanguage,
            outputLanguage = result.outputLanguage,
            aiEngine = result.aiEngineName,
            scriptText = studio.scriptText,
            titlesJson = JSONArray(result.titles).toString(),
            favoriteTitleIndex = result.favoriteTitleIndex,
            descriptionText = result.description,
            hashtagsJson = JSONArray(result.hashtags).toString(),
            keywordsJson = JSONArray(result.keywords).toString(),
            thumbnailPath = null,
            thumbnailPrompt = "",
            aspectRatio = "SEO",
            qualityScore = result.qualityAlignmentScore,
            qualityNote = result.seoSyncNote,
            favorite = existing?.favorite ?: false,
            downloaded = existing?.downloaded ?: false,
            versionNumber = result.versionNumber,
            createdAtMillis = existing?.createdAtMillis ?: now,
            updatedAtMillis = now
        )
        localDb.projectDao().upsertProject(entity)
        localDb.projectDao().insertVersion(
            ProjectVersionEntity(
                projectId = entity.id,
                ownerUid = currentUserId,
                versionNumber = entity.versionNumber,
                changeSummary = changeSummary,
                titlesJson = entity.titlesJson,
                descriptionText = entity.descriptionText,
                hashtagsJson = entity.hashtagsJson,
                keywordsJson = entity.keywordsJson,
                thumbnailPath = null,
                createdAtMillis = now
            )
        )

        if (userPreferences.value.cloudSyncEnabled) {
            uploadEntityToCloud(entity)
        }
    }

    private suspend fun uploadEntityToCloud(entity: ProjectEntity) {
        val backup = ProjectBackup(
            userId = currentUserId,
            title = entity.projectTitle,
            platform = entity.platform,
            inputLanguage = entity.inputLanguage,
            outputLanguage = entity.outputLanguage,
            aiEngine = entity.aiEngine,
            scriptText = entity.scriptText,
            titles = parseStringList(entity.titlesJson),
            description = entity.descriptionText,
            hashtags = parseStringList(entity.hashtagsJson),
            keywords = parseStringList(entity.keywordsJson),
            qualityNote = entity.qualityNote,
            aspectRatio = "SEO",
            favorite = entity.favorite,
            versionNumber = entity.versionNumber.toLong()
        )
        val res = firestoreRepository.uploadProjectBackup(currentUserId, backup, entity.id)
        if (res.isSuccess) {
            preferencesRepository.setLastBackupTimestamp(System.currentTimeMillis())
        }
    }

    fun openProjectInStudio(project: ProjectEntity) {
        val platform = PlatformPreset.entries.firstOrNull { it.label == project.platform } ?: PlatformPreset.YOUTUBE_LONG
        val loadedTitles = parseStringList(project.titlesJson)
        val loadedDesc = project.descriptionText
        val loadedHashtags = parseStringList(project.hashtagsJson)
        val loadedKeywords = parseStringList(project.keywordsJson)
        val defaultTarget = when {
            loadedTitles.isNotEmpty() -> EditTarget.TITLE
            loadedDesc.isNotBlank() -> EditTarget.DESCRIPTION
            loadedHashtags.isNotEmpty() -> EditTarget.HASHTAGS
            else -> EditTarget.KEYWORDS
        }
        _studioState.update {
            it.copy(
                currentStep = StudioWizardStep.RESULTS,
                highestUnlockedStep = StudioWizardStep.RESULTS,
                scriptText = project.scriptText,
                selectedPlatform = platform,
                inputLanguage = project.inputLanguage,
                outputLanguage = project.outputLanguage,
                activeResultTab = defaultTarget,
                chatTarget = defaultTarget,
                chatExpanded = false,
                chatMessages = listOf(
                    ChatEditMessage(
                        id = UUID.randomUUID().toString(),
                        fromUser = false,
                        target = defaultTarget,
                        text = "Loaded '${project.projectTitle}'. Switch tabs above or tap a quick action below to refine Title, Desc, Tags, Keys, or Script."
                    )
                ),
                result = StudioGenerationResult(
                    projectId = project.id,
                    titles = loadedTitles,
                    favoriteTitleIndex = project.favoriteTitleIndex,
                    description = loadedDesc,
                    hashtags = loadedHashtags,
                    keywords = loadedKeywords,
                    qualityAlignmentScore = project.qualityScore,
                    seoSyncNote = project.qualityNote,
                    outputLanguage = project.outputLanguage,
                    aiEngineName = project.aiEngine,
                    versionNumber = project.versionNumber
                )
            )
        }
        _toastMessage.value = "Loaded '${project.projectTitle}' in Studio."
    }

    fun toggleProjectFavorite(project: ProjectEntity) {
        viewModelScope.launch { localDb.projectDao().setFavorite(project.id, !project.favorite) }
    }

    fun duplicateProject(project: ProjectEntity) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val copy = project.copy(
                id = "proj_${UUID.randomUUID().toString().take(10)}",
                projectTitle = "${project.projectTitle} (Copy)",
                createdAtMillis = now,
                updatedAtMillis = now
            )
            localDb.projectDao().upsertProject(copy)
            _toastMessage.value = "Duplicated project locally."
        }
    }

    fun deleteProject(project: ProjectEntity) {
        viewModelScope.launch {
            localDb.projectDao().deleteVersionsForProject(project.id)
            localDb.projectDao().deleteProjectById(project.id)
            _toastMessage.value = "Project deleted."
        }
    }

    // --- Tools: Cloud Metadata Sync, Script Intelligence & Brand Kit ---
    fun syncAllProjectsNow() {
        viewModelScope.launch {
            _isSyncingCloud.value = true
            try {
                val allLocal = localDb.projectDao().getProjectsOnce(currentUserId)
                for (proj in allLocal) {
                    uploadEntityToCloud(proj)
                }
                preferencesRepository.setLastBackupTimestamp(System.currentTimeMillis())
                _toastMessage.value = "Synced ${allLocal.size} SEO projects to private cloud backup."
            } catch (e: Exception) {
                _errorBanner.value = e.localizedMessage ?: "Cloud sync failed."
            } finally {
                _isSyncingCloud.value = false
            }
        }
    }

    fun restoreFromCloudBackup() {
        viewModelScope.launch {
            _isSyncingCloud.value = true
            try {
                firestoreRepository.fetchCloudProjectBackups(currentUserId)
                    .onSuccess { backups ->
                        val now = System.currentTimeMillis()
                        for (b in backups) {
                            val id = b.id.ifBlank { "proj_${UUID.randomUUID().toString().take(8)}" }
                            localDb.projectDao().upsertProject(
                                ProjectEntity(
                                    id = id,
                                    ownerUid = currentUserId,
                                    projectTitle = b.title.ifBlank { "Restored Project" },
                                    platform = b.platform,
                                    inputLanguage = b.inputLanguage,
                                    outputLanguage = b.outputLanguage,
                                    aiEngine = b.aiEngine,
                                    scriptText = b.scriptText,
                                    titlesJson = JSONArray(b.titles).toString(),
                                    descriptionText = b.description,
                                    hashtagsJson = JSONArray(b.hashtags).toString(),
                                    keywordsJson = JSONArray(b.keywords).toString(),
                                    thumbnailPath = null,
                                    aspectRatio = "SEO",
                                    qualityNote = b.qualityNote,
                                    favorite = b.favorite,
                                    versionNumber = b.versionNumber.toInt().coerceAtLeast(1),
                                    createdAtMillis = b.createdAt?.toDate()?.time ?: now,
                                    updatedAtMillis = b.updatedAt?.toDate()?.time ?: now
                                )
                            )
                        }
                        _toastMessage.value = "Restored ${backups.size} SEO projects from cloud backup."
                    }
                    .onFailure { err ->
                        _errorBanner.value = err.localizedMessage ?: "Restore failed."
                    }
            } finally {
                _isSyncingCloud.value = false
            }
        }
    }

    fun exportProjectsJsonBackup() {
        viewModelScope.launch {
            val projects = localDb.projectDao().getProjectsOnce(currentUserId)
            val root = JSONObject().apply {
                put("app", "Minesaf AI (com.minesaf.in)")
                put("exportedAt", System.currentTimeMillis())
                put("projects", JSONArray().apply {
                    projects.forEach { p ->
                        put(JSONObject().apply {
                            put("id", p.id)
                            put("title", p.projectTitle)
                            put("platform", p.platform)
                            put("outputLanguage", p.outputLanguage)
                            put("script", p.scriptText)
                            put("titles", JSONArray(p.titlesJson))
                            put("description", p.descriptionText)
                            put("hashtags", JSONArray(p.hashtagsJson))
                            put("keywords", JSONArray(p.keywordsJson))
                        })
                    }
                })
            }
            MediaExportUtils.shareBackupJsonFile(appContext, root.toString(2))
                .onSuccess { _toastMessage.value = "Prepared JSON backup: $it" }
                .onFailure { _errorBanner.value = it.localizedMessage ?: "Backup export failed." }
        }
    }

    fun analyzeCurrentScript(scriptOverride: String? = null) {
        val text = (scriptOverride ?: _studioState.value.scriptText).trim()
        if (text.length < 15) {
            _errorBanner.value = "Enter at least 15 characters of script in Studio or Tools to analyze."
            return
        }
        viewModelScope.launch {
            _isAnalyzingScript.value = true
            _errorBanner.value = null
            try {
                aiRepository.analyzeScriptIntelligence(
                    script = text,
                    apiProvidersConfig = apiProvidersConfig.value
                )
                    .onSuccess { _scriptAnalysis.value = it }
                    .onFailure { _errorBanner.value = it.localizedMessage ?: "Analysis failed." }
            } finally {
                _isAnalyzingScript.value = false
            }
        }
    }

    fun saveBrandKit(
        brandName: String,
        niche: String,
        primaryHex: String,
        accentHex: String,
        defaultPlatform: String,
        defaultOutputLanguage: String,
        toneStyle: String
    ) {
        viewModelScope.launch {
            localDb.brandKitDao().upsertBrandKit(
                BrandKitEntity(
                    ownerUid = currentUserId,
                    brandName = brandName.trim(),
                    niche = niche.trim(),
                    primaryHex = primaryHex.trim().ifBlank { "#1E3A5F" },
                    accentHex = accentHex.trim().ifBlank { "#0F766E" },
                    defaultPlatform = defaultPlatform,
                    defaultOutputLanguage = defaultOutputLanguage,
                    toneStyle = toneStyle.trim(),
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
            _toastMessage.value = "Creator Brand Kit saved locally."
        }
    }

    // --- Preferences & Profile ---
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
    }

    fun setCloudSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setCloudSyncEnabled(enabled)
            _userProfile.value?.let { p ->
                firestoreRepository.updateProfileDetails(
                    firstName = p.firstName,
                    lastName = p.lastName,
                    age = p.age.toInt(),
                    uniqueUserId = p.uniqueUserId,
                    youtubeHandle = p.youtubeHandle,
                    syncEnabled = enabled
                )
            }
        }
    }

    fun setLowDataMode(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setLowDataMode(enabled) }
    }

    fun setSmartRetryEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setSmartRetryEnabled(enabled) }
    }

    fun deleteCreditLogItem(log: CreditLog) {
        val logId = log.id.trim()
        if (logId.isBlank()) return
        _pendingDeletedCreditLogIds.update { it + logId }
        viewModelScope.launch {
            firestoreRepository.deleteCreditLog(currentUserId, logId)
                .onSuccess {
                    _toastMessage.value = "Activity entry removed."
                }
                .onFailure { err ->
                    _pendingDeletedCreditLogIds.update { it - logId }
                    _errorBanner.value = err.localizedMessage ?: "Failed to delete activity entry."
                }
        }
    }

    fun clearAllCreditLogs() {
        val idsToHide = creditLogs.value.mapNotNull { it.id.trim().takeIf(String::isNotBlank) }.toSet()
        if (idsToHide.isNotEmpty()) {
            _pendingDeletedCreditLogIds.update { it + idsToHide }
        }
        viewModelScope.launch {
            firestoreRepository.clearAllCreditLogs(currentUserId)
                .onSuccess {
                    _toastMessage.value = "30-day activity history cleared."
                }
                .onFailure { err ->
                    if (idsToHide.isNotEmpty()) {
                        _pendingDeletedCreditLogIds.update { it - idsToHide }
                    }
                    _errorBanner.value = err.localizedMessage ?: "Failed to clear activity history."
                }
        }
    }

    fun paymentRecordHistoryKey(record: PaymentRecord): String =
        record.id.trim().ifBlank { "${record.subscriptionId}_${record.paymentId}_${record.createdAt?.seconds ?: 0L}" }

    fun deletePaymentHistoryItem(record: PaymentRecord) {
        val key = paymentRecordHistoryKey(record)
        if (key.isBlank()) return
        viewModelScope.launch {
            preferencesRepository.hidePaymentRecordId(key)
            _toastMessage.value = "Payment record removed from history."
        }
    }

    fun clearPaymentHistory() {
        val keysToHide = visiblePaymentRecords.value
            .mapNotNull { paymentRecordHistoryKey(it).takeIf(String::isNotBlank) }
            .toSet()
        if (keysToHide.isEmpty()) return
        viewModelScope.launch {
            preferencesRepository.hidePaymentRecordIds(keysToHide)
            _toastMessage.value = "Payment & subscription history cleared."
        }
    }

    fun saveProfileEdits(
        firstName: String,
        lastName: String,
        age: Int,
        uniqueUserId: String,
        youtubeHandle: String,
        onComplete: () -> Unit
    ) {
        val current = _userProfile.value ?: return
        viewModelScope.launch {
            firestoreRepository.updateProfileDetails(
                firstName = firstName,
                lastName = lastName,
                age = age,
                uniqueUserId = uniqueUserId,
                youtubeHandle = youtubeHandle,
                syncEnabled = current.syncEnabled
            ).onSuccess {
                _toastMessage.value = "Profile updated everywhere!"
                onComplete()
            }.onFailure { err ->
                _errorBanner.value = err.localizedMessage ?: "Failed to update profile."
            }
        }
    }

    fun deleteAccountCompletely(onDeleted: () -> Unit) {
        viewModelScope.launch {
            firestoreRepository.deleteUserAccount(currentUserId)
                .onSuccess {
                    localDb.projectDao().deleteAllForUser(currentUserId)
                    onDeleted()
                }
                .onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Could not delete account."
                }
        }
    }

    // --- In-App Master Admin Console Operations ---
    fun refreshAdminDashboard() {
        if (!_adminState.value.isAdmin) return
        viewModelScope.launch {
            _adminState.update { it.copy(isLoading = true) }
            try {
                val users = firestoreRepository.adminFetchAllUsers().getOrDefault(emptyList())
                val aiSecrets = firestoreRepository.adminLoadAiProviderSecrets().getOrDefault(AiProviderAdminSecrets())
                val dbId = appContext.getString(R.string.firestore_database_id)
                val snapStats = firestoreRepository.adminBuildDatabaseSnapshot(dbId).getOrNull()
                _adminState.update {
                    it.copy(
                        allUsers = users,
                        aiProviderSecrets = aiSecrets,
                        totalUsageEvents30d = snapStats?.totalUsageEvents ?: it.totalUsageEvents30d,
                        totalCreditsConsumed30d = snapStats?.totalCreditsConsumed ?: it.totalCreditsConsumed30d,
                        totalCloudProjectBackups = snapStats?.totalCloudProjectBackups ?: it.totalCloudProjectBackups,
                        dailyTrend30d = snapStats?.dailyTrend30d ?: it.dailyTrend30d,
                        usageByModel = snapStats?.usageByModel ?: it.usageByModel,
                        isLoading = false
                    )
                }
            } finally {
                _adminState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun adminSaveApiProviders(
        config: ApiProvidersConfig,
        textApiKey: String,
        extractionApiKey: String,
        onValidationError: (String?) -> Unit = {}
    ) {
        val cleanBackend = config.backendBaseUrl.trim().trimEnd('/')
        val cleanExtractEndpoint = config.extractionEndpoint.trim()
        val anyServerRouting = config.useServerTextApi || config.useServerExtractionApi
        val validationError = when {
            cleanBackend.isNotBlank() && !cleanBackend.startsWith("https://") ->
                "Server API Backend URL must start with https://"
            anyServerRouting && !cleanBackend.startsWith("https://") ->
                "Enter an HTTPS Backend Server URL before enabling server-backed routing."
            cleanExtractEndpoint.isNotBlank() && !cleanExtractEndpoint.startsWith("https://") ->
                "Custom Extraction API Endpoint must start with https://"
            else -> null
        }
        if (validationError != null) {
            onValidationError(validationError)
            _errorBanner.value = validationError
            return
        }
        onValidationError(null)

        val normalizedConfig = config.copy(
            backendBaseUrl = cleanBackend,
            extractionEndpoint = cleanExtractEndpoint
        )
        viewModelScope.launch {
            firestoreRepository.adminSaveApiProvidersAndAudit(
                publicConfig = normalizedConfig,
                textApiKey = textApiKey,
                extractionApiKey = extractionApiKey
            ).onSuccess {
                _adminState.update {
                    it.copy(
                        aiProviderSecrets = AiProviderAdminSecrets(
                            secretType = "ai_providers",
                            textApiKey = textApiKey.trim(),
                            textProvider = normalizedConfig.textProvider,
                            extractionApiKey = extractionApiKey.trim(),
                            extractionProvider = normalizedConfig.extractionProvider,
                            extractionEndpoint = normalizedConfig.extractionEndpoint,
                            updatedBy = Firebase.auth.currentUser?.email.orEmpty()
                        )
                    )
                }
                _toastMessage.value = "API routing & vault settings saved live!"
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Failed to save API provider settings."
                onValidationError(msg)
                _errorBanner.value = msg
            }
        }
    }

    fun adminDownloadDatabaseSnapshot() {
        if (!_adminState.value.isAdmin) return
        viewModelScope.launch {
            _adminState.update { it.copy(isExportingSnapshot = true) }
            _errorBanner.value = null
            try {
                val dbId = appContext.getString(R.string.firestore_database_id)
                firestoreRepository.adminBuildDatabaseSnapshot(dbId).onSuccess { snap ->
                    val stamp = java.text.SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", java.util.Locale.US)
                        .format(java.util.Date())
                    val fileName = "minesaf-ai-db-snapshot-$stamp.json"
                    val exportRes = MediaExportUtils.exportJsonToDownloadsAndShare(
                        context = appContext,
                        fileName = fileName,
                        jsonContent = snap.snapshotJson
                    )
                    _adminState.update {
                        it.copy(
                            totalUsageEvents30d = snap.totalUsageEvents,
                            totalCreditsConsumed30d = snap.totalCreditsConsumed,
                            totalCloudProjectBackups = snap.totalCloudProjectBackups,
                            dailyTrend30d = snap.dailyTrend30d,
                            usageByModel = snap.usageByModel,
                            lastSnapshotFileName = exportRes.getOrNull() ?: fileName
                        )
                    }
                    exportRes.onSuccess { savedName ->
                        _toastMessage.value = "Database snapshot saved: $savedName"
                    }.onFailure { err ->
                        _errorBanner.value = err.localizedMessage ?: "Failed to export snapshot JSON."
                    }
                }.onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Failed to fetch database snapshot."
                }
            } finally {
                _adminState.update { it.copy(isExportingSnapshot = false) }
            }
        }
    }

    fun adminInspectUserHistory(user: UserProfile) {
        viewModelScope.launch {
            val logs = firestoreRepository.adminFetchUserCreditLogs(user.userId).getOrDefault(emptyList())
            _adminState.update { it.copy(selectedInspectUser = user, selectedUserLogs = logs) }
        }
    }

    fun adminCloseInspectUser() {
        _adminState.update { it.copy(selectedInspectUser = null, selectedUserLogs = emptyList()) }
    }

    fun adminToggleBlockUser(user: UserProfile) {
        viewModelScope.launch {
            firestoreRepository.adminSetUserBlocked(user.userId, !user.blocked)
                .onSuccess {
                    _toastMessage.value = if (!user.blocked) "User blocked." else "User unblocked."
                    refreshAdminDashboard()
                }
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun adminToggleReferralBlock(user: UserProfile) {
        viewModelScope.launch {
            firestoreRepository.adminSetUserReferralBlocked(user.userId, !user.referralBlocked)
                .onSuccess {
                    _toastMessage.value = if (!user.referralBlocked) "Referral section blocked for user." else "Referral section unblocked."
                    refreshAdminDashboard()
                }
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun adminDeleteUser(user: UserProfile) {
        viewModelScope.launch {
            firestoreRepository.adminDeleteUser(user)
                .onSuccess {
                    _toastMessage.value = "Deleted ${user.email}."
                    refreshAdminDashboard()
                }
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun adminSavePromoAndSupport(promo: PromoConfig, support: SupportConfig) {
        viewModelScope.launch {
            val promoMap = mapOf(
                "enabled" to promo.enabled,
                "title" to promo.title,
                "subtitle" to promo.subtitle,
                "imageUrl" to promo.imageUrl,
                "actionLabel" to promo.actionLabel,
                "redirectUrl" to promo.redirectUrl,
                "audience" to promo.audience
            )
            val supportMap = mapOf(
                "helpUrl" to support.helpUrl,
                "helpLabel" to support.helpLabel,
                "supportUrl" to support.supportUrl,
                "supportEmail" to support.supportEmail,
                "supportLabel" to support.supportLabel
            )
            val r1 = firestoreRepository.adminSaveAppConfig("promo", promoMap)
            val r2 = firestoreRepository.adminSaveAppConfig("support", supportMap)
            if (r1.isSuccess && r2.isSuccess) {
                _toastMessage.value = "Promo Popup & Help/Support links saved live!"
            } else {
                _errorBanner.value = "Failed to save Promo/Support config."
            }
        }
    }

    private fun serializeEnginesPayload(engines: List<AiEngineConfig>): List<Map<String, Any>> {
        return engines.map { e ->
            mapOf(
                "id" to e.id,
                "displayName" to e.displayName,
                "badge" to e.badge,
                "description" to e.description,
                "textModelId" to e.textModelId,
                "creditCost" to e.creditCost,
                "enabled" to e.enabled,
                "disabledReason" to e.disabledReason.trim().take(120)
            )
        }
    }

    fun adminToggleEngine(engineId: String, enabled: Boolean) {
        val previous = _engines.value.ifEmpty { defaultAiEngines() }
        val updated = normalizeAiEngines(
            previous.map { if (it.id == engineId) it.copy(enabled = enabled) else it }
        )
        val targetName = updated.firstOrNull { it.id == engineId }?.displayName ?: "Model"
        applyEnginesUpdate(updated)
        viewModelScope.launch {
            firestoreRepository.adminSaveAppConfig("models", mapOf("engines" to serializeEnginesPayload(updated)))
                .onSuccess { _toastMessage.value = "$targetName ${if (enabled) "enabled" else "disabled"} live." }
                .onFailure { err ->
                    applyEnginesUpdate(previous)
                    _errorBanner.value = err.localizedMessage ?: "Failed to update $targetName."
                }
        }
    }

    fun adminSetAllEnginesEnabled(enabled: Boolean) {
        val previous = _engines.value.ifEmpty { defaultAiEngines() }
        val updated = normalizeAiEngines(previous.map { it.copy(enabled = enabled) })
        applyEnginesUpdate(updated)
        viewModelScope.launch {
            firestoreRepository.adminSaveAppConfig("models", mapOf("engines" to serializeEnginesPayload(updated)))
                .onSuccess {
                    _toastMessage.value = if (enabled) "All 4 MSR models enabled live!" else "All 4 MSR models disabled live."
                }
                .onFailure { err ->
                    applyEnginesUpdate(previous)
                    _errorBanner.value = err.localizedMessage ?: "Failed to update model statuses."
                }
        }
    }

    fun adminSaveEngines(updatedEngines: List<AiEngineConfig>) {
        viewModelScope.launch {
            val normalized = normalizeAiEngines(updatedEngines)
            firestoreRepository.adminSaveAppConfig("models", mapOf("engines" to serializeEnginesPayload(normalized)))
                .onSuccess {
                    applyEnginesUpdate(normalized)
                    _toastMessage.value = "MSR model settings saved live across app!"
                }
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    fun adminSaveCms(cms: CmsConfig) {
        viewModelScope.launch {
            val payload = mapOf(
                "aboutUs" to cms.aboutUs,
                "terms" to cms.terms,
                "privacy" to cms.privacy,
                "refundPolicy" to cms.refundPolicy,
                "disclaimer" to cms.disclaimer,
                "contactUs" to cms.contactUs,
                "faq" to cms.faq
            )
            firestoreRepository.adminSaveAppConfig("cms", payload)
                .onSuccess { _toastMessage.value = "CMS legal & info pages updated live!" }
                .onFailure { _errorBanner.value = it.localizedMessage }
        }
    }

    private fun parseStringList(jsonStr: String): List<String> {
        return try {
            val arr = JSONArray(jsonStr)
            (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun adminSendBroadcast(
        title: String,
        message: String,
        targetPlan: String,
        category: String,
        actionUrl: String,
        onSuccess: () -> Unit = {}
    ) {
        if (!_adminState.value.isAdmin) return
        viewModelScope.launch {
            _adminState.update { it.copy(isLoading = true) }
            try {
                firestoreRepository.adminSendBroadcast(title, message, targetPlan, category, actionUrl)
                    .onSuccess {
                        _toastMessage.value = "Targeted broadcast sent to '$targetPlan' users!"
                        onSuccess()
                    }
                    .onFailure { err ->
                        _errorBanner.value = err.localizedMessage ?: "Failed to send broadcast."
                    }
            } finally {
                _adminState.update { it.copy(isLoading = false) }
            }
        }
    }
}
