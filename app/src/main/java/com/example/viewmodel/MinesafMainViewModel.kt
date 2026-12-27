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
import com.example.data.ai.CooldownActiveException
import com.example.data.ai.CoreEngine
import com.example.data.ai.MinesafAiRepository
import com.example.data.ai.ScanIqEngine
import com.example.core.NoteAudioAndDictationManager
import com.example.data.local.BrandKitEntity
import com.example.data.local.CachedSessionStore
import com.example.data.local.MinesafDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.local.ProjectEntity
import com.example.data.local.ProjectVersionEntity
import com.example.data.local.ScriptNoteEntity
import com.example.data.local.ScriptNoteTag
import com.example.data.local.TasteCacheStore
import com.example.teleprompter.TeleprompterDocument
import com.example.data.local.UserAppPreferences
import com.example.data.model.AdsConfig
import com.example.data.model.AiEngineConfig
import com.example.data.model.AiProviderAdminSecrets
import com.example.data.model.ApiProvidersConfig
import com.example.data.model.ChatEditMessage
import com.example.data.model.CmsConfig
import com.example.data.model.CommunityPollDraft
import com.example.data.model.CoreEngineConstants
import com.example.data.model.CreditLog
import com.example.data.model.EditTarget
import com.example.data.model.PaymentCheckoutReceipt
import com.example.data.model.PaymentRecord
import com.example.data.model.PendingSubscriptionReport
import com.example.data.model.PlansConfig
import com.example.data.model.PlatformPreset
import com.example.data.model.PreferenceAction
import com.example.data.model.ProjectBackup
import com.example.data.model.PromoConfig
import com.example.data.model.ReferralConfig
import com.example.data.model.ReferralReward
import com.example.data.model.ScanIqAuditEntry
import com.example.data.model.ScanIqPopupAction
import com.example.data.model.ScanIqVerificationResult
import com.example.data.model.ScriptAnalysisResult
import com.example.data.model.StudioControlsConfig
import com.example.data.model.StudioGenerationResult
import com.example.data.model.StyleAngle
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
import kotlinx.coroutines.delay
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
    SCRIPT(0, "1", "Script", "Media upload (up to 1 GB), Mic, or Write Script"),
    PLATFORM_ENGINE(1, "2", "Setup", "Platform, languages & AI engine"),
    OUTPUTS(2, "3", "Outputs", "Select SEO pack & hashtag count"),
    RESULTS(3, "4", "Results", "Generated SEO assets & Local Editor")
}

data class StudioUiState(
    val currentStep: StudioWizardStep = StudioWizardStep.SCRIPT,
    val highestUnlockedStep: StudioWizardStep = StudioWizardStep.SCRIPT,
    val generationStageLabel: String = "",
    val generationStepIndex: Int = 1,
    val generationProgress: Float = 0f,
    val isExtractingVideo: Boolean = false,
    val videoExtractProgress: Float = 0f,
    val videoExtractStage: String = "",
    val videosExtractedThisSession: Int = 0,
    val selectedVideoFile: com.example.core.AudioFileMetadata? = null,
    val videoExtractStatusNote: String? = null,
    val selectedAudioFile: com.example.core.AudioFileMetadata? = null,
    val audioFlowStep: Int = 1,
    val isExtractingAudio: Boolean = false,
    val audioExtractProgress: Float = 0f,
    val audioExtractStage: String = "",
    val audioExtractStatusNote: String? = null,
    val audioUsedFallbackEditor: Boolean = false,
    val mediaExtractFailed: Boolean = false,
    val mediaExtractError: String? = null,
    val mediaNeedsSpeechPermission: Boolean = false,
    val isMicListening: Boolean = false,
    val micStatusLabel: String = "",
    val micPartialTranscript: String = "",
    val scriptText: String = "",
    val scriptSourceType: String = "Media/Manual",
    val selectedPlatform: PlatformPreset = PlatformPreset.ALL_PLATFORMS,
    val inputLanguage: String = "Auto-Detect",
    val outputLanguage: String = "English",
    val selectedEngineId: String = "msr_seo",
    val toggleTitle: Boolean = true,
    val toggleDescription: Boolean = true,
    val toggleHashtags: Boolean = true,
    val hashtagCount: Int = 5,
    val titleCount: Int = 3,
    val keywordCount: Int = 25,
    val toggleKeywords: Boolean = true,
    val togglePinnedComment: Boolean = true,
    val togglePoll: Boolean = true,
    val isGenerating: Boolean = false,
    val isTranslating: Boolean = false,
    val result: StudioGenerationResult? = null,
    val activeResultTab: EditTarget = EditTarget.TITLE,
    val chatTarget: EditTarget = EditTarget.TITLE,
    val chatPrompt: String = "",
    val chatExpanded: Boolean = false,
    val isChatProcessing: Boolean = false,
    val chatMessages: List<ChatEditMessage> = emptyList(),
    val languageLocked: Boolean = true,
    val regionalLockIN: Boolean = true,
    val agencyPackRewardUnlocked: Boolean = false,
    val editedTitleIndices: Set<Int> = emptySet(),
    val activeScanIqPopupResult: ScanIqVerificationResult? = null,
    val scanIqAuditLogs: List<ScanIqAuditEntry> = emptyList(),
    val selectedChannelId: String = "",
    val youtubeUrlInput: String = "",
    val isFetchingYouTube: Boolean = false,
    val youtubeFetchProgress: Float = 0f,
    val youtubeFetchStep: Int = 1,
    val youtubeFetchStage: String = "",
    val youtubeSourceLabel: String = ""
)

data class ReferralWalletSummary(
    val pendingHoldInr: Int = 0,
    val totalUnlockedInr: Int = 0,
    val reservedOrPaidInr: Int = 0,
    val availableToWithdrawInr: Int = 0,
    val totalReferrals: Int = 0,
    val inProgressCount: Int = 0,
    val creditedRewardsCount: Int = 0,
    val isChainVerified: Boolean = true,
    val chainEntryCount: Int = 0,
    val headTxHash: String = DeviceUtils.GENESIS_LEDGER_HASH,
    val chainMismatchNote: String = ""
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

    val creatorChannels: StateFlow<List<com.example.data.local.CreatorChannelEntity>> =
        localDb.creatorChannelDao().observeChannels(currentUserId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private var activeMediaJob: Job? = null
    private var activeGenerationJob: Job? = null

    val scriptNotes: StateFlow<List<ScriptNoteEntity>> = localDb.scriptNoteDao().observeNotes(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _activeTeleprompterDoc = MutableStateFlow(TeleprompterDocument())
    val activeTeleprompterDoc: StateFlow<TeleprompterDocument> = _activeTeleprompterDoc.asStateFlow()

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

    val walletLedgerChain: StateFlow<List<com.example.data.model.WalletLedgerEntry>> = commerceRepository.observeMyWalletLedgerChain(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _optimisticWithdrawnInr = MutableStateFlow(0)
    private var lastWithdrawalClickMillis = 0L

    val referralWalletSummary: StateFlow<ReferralWalletSummary> = combine(
        referralRewards,
        withdrawalRequests,
        _optimisticWithdrawnInr,
        walletLedgerChain
    ) { rewards, withdrawals, optimisticReserve, chainEntries ->
        val now = System.currentTimeMillis()
        var pendingHold = 0
        var totalUnlocked = 0
        var inProgressCount = 0
        var creditedCount = 0
        val distinctReferees = mutableSetOf<String>()
        for (r in rewards) {
            if (r.status == "cancelled") continue
            if (r.referrerUid.isNotBlank() && r.referrerUid == r.refereeUid) continue
            if (r.refereeUid.isNotBlank()) distinctReferees.add(r.refereeUid)
            when {
                r.status == "in_progress" -> {
                    inProgressCount++
                    pendingHold += r.bonusInr.toInt()
                }
                r.isUnlockedNow(now) -> {
                    creditedCount++
                    totalUnlocked += r.bonusInr.toInt()
                }
                else -> {
                    pendingHold += r.bonusInr.toInt()
                }
            }
        }
        val reservedOrPaid = withdrawals
            .filter { it.status == "pending" || it.status == "processing" || it.status == "successful" }
            .sumOf { it.amountInr.toInt() } + optimisticReserve

        // Verify SHA-256 append-only ledger chain integrity
        var chainIntact = true
        var mismatchNote = ""
        var expectedPrev = DeviceUtils.GENESIS_LEDGER_HASH
        var lastSeq = 0L
        val sortedChain = chainEntries.sortedBy { it.seqNumber }
        for (entry in sortedChain) {
            val expectedHash = DeviceUtils.computeWalletLedgerHash(
                prevTxHash = entry.prevTxHash.ifBlank { expectedPrev },
                userId = currentUserId,
                seqNumber = entry.seqNumber,
                txType = entry.txType,
                deltaInr = entry.deltaInr,
                balanceAfterInr = entry.balanceAfterInr,
                refId = entry.refId
            )
            if (entry.txHash.isNotBlank() && entry.txHash != expectedHash) {
                chainIntact = false
                mismatchNote = "Hash mismatch at seq #${entry.seqNumber}"
                break
            }
            if (entry.seqNumber > 1L && lastSeq > 0L && entry.prevTxHash != expectedPrev) {
                chainIntact = false
                mismatchNote = "Broken chain link at seq #${entry.seqNumber}"
                break
            }
            expectedPrev = entry.txHash.ifBlank { expectedHash }
            lastSeq = entry.seqNumber
        }

        ReferralWalletSummary(
            pendingHoldInr = pendingHold,
            totalUnlockedInr = totalUnlocked,
            reservedOrPaidInr = reservedOrPaid,
            availableToWithdrawInr = (totalUnlocked - reservedOrPaid).coerceAtLeast(0),
            totalReferrals = maxOf(distinctReferees.size, rewards.count { it.status != "cancelled" }),
            inProgressCount = inProgressCount,
            creditedRewardsCount = creditedCount,
            isChainVerified = chainIntact,
            chainEntryCount = sortedChain.size,
            headTxHash = expectedPrev,
            chainMismatchNote = mismatchNote
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ReferralWalletSummary())

    private val sessionStore = CachedSessionStore(appContext)
    private val tasteCacheStore = TasteCacheStore(appContext)
    private var lastGenerationTriggerAtMs: Long = 0L
    private val isSavingProjectGuard = java.util.concurrent.atomic.AtomicBoolean(false)

    private val _showNewUserReferralPopup = MutableStateFlow(
        sessionStore.shouldShowNewUserReferralPopup(currentUserId)
    )
    val showNewUserReferralPopup: StateFlow<Boolean> = _showNewUserReferralPopup.asStateFlow()

    private val _showPromoPopup = MutableStateFlow(false)
    val showPromoPopup: StateFlow<Boolean> = _showPromoPopup.asStateFlow()

    private val _studioState = MutableStateFlow(
        StudioUiState(scanIqAuditLogs = tasteCacheStore.readScanIqAuditLogs())
    )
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

    private val _adminState = MutableStateFlow(
        AdminDashboardState(isAdmin = firestoreRepository.isBootstrappedAdminSession())
    )
    val adminState: StateFlow<AdminDashboardState> = _adminState.asStateFlow()

    val userActivityTrends30d: StateFlow<List<com.example.data.model.UserActivityTrendPoint>> = combine(
        creditLogs,
        userProfile,
        adminState
    ) { logs, profile, admin ->
        val shortFmt = java.text.SimpleDateFormat("MMM d", java.util.Locale.US)
        val todayKey = DeviceUtils.formatDateKey()
        val logsByDay = logs.groupBy { log ->
            val date = log.createdAt?.toDate() ?: java.util.Date()
            DeviceUtils.formatDateKey(date)
        }
        val adminTrendByDay = admin.dailyTrend30d.associateBy { it.dateKey }
        val profileCreatedKey = profile?.createdAt?.toDate()?.let { DeviceUtils.formatDateKey(it) }.orEmpty()
        val profileUpdatedKey = profile?.updatedAt?.toDate()?.let { DeviceUtils.formatDateKey(it) }.orEmpty()
        val profileResetKey = profile?.lastResetDate.orEmpty()

        (29 downTo 0).map { offset ->
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -offset)
            }
            val dKey = DeviceUtils.formatDateKey(cal.time)
            val sLabel = shortFmt.format(cal.time)
            val dayLogs = logsByDay[dKey].orEmpty()
            val adminPoint = adminTrendByDay[dKey]

            val distinctUsers = mutableSetOf<String>()
            dayLogs.forEach { log ->
                distinctUsers.add(log.userId.ifBlank { currentUserId })
            }
            if (dKey == todayKey && currentUserId.isNotBlank()) {
                distinctUsers.add(currentUserId)
            }
            if (dKey == profileCreatedKey || dKey == profileUpdatedKey || dKey == profileResetKey) {
                if (currentUserId.isNotBlank()) distinctUsers.add(currentUserId)
            }
            admin.allUsers.forEach { u ->
                val uCreated = u.createdAt?.toDate()?.let { DeviceUtils.formatDateKey(it) }
                val uUpdated = u.updatedAt?.toDate()?.let { DeviceUtils.formatDateKey(it) }
                val uReset = u.lastResetDate
                if (dKey == uCreated || dKey == uUpdated || dKey == uReset) {
                    distinctUsers.add(u.userId.ifBlank { u.id })
                }
            }

            val genEvents = dayLogs.count { it.type == "usage" || it.type == "team_usage" }
            val authAndTotalEvents = maxOf(
                dayLogs.size + (if (dKey == todayKey && dayLogs.isEmpty() && currentUserId.isNotBlank()) 1 else 0),
                adminPoint?.usageEvents ?: 0
            )
            val activeUsersCount = maxOf(
                distinctUsers.size,
                if (adminPoint != null && adminPoint.usageEvents > 0) maxOf(1, distinctUsers.size) else 0,
                if (authAndTotalEvents > 0) 1 else 0
            )

            com.example.data.model.UserActivityTrendPoint(
                dateKey = dKey,
                shortLabel = sLabel,
                dailyActiveCount = activeUsersCount,
                authSessionsCount = authAndTotalEvents,
                generationEventsCount = genEvents
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val dailyRevenueTrends90d: StateFlow<List<com.example.data.model.DailyRevenueTrendPoint>> = combine(
        myPaymentRecords,
        referralRewards,
        userProfile
    ) { records, rewards, profile ->
        val shortFmt = java.text.SimpleDateFormat("MMM d", java.util.Locale.US)
        val todayKey = DeviceUtils.formatDateKey()

        val successfulPayments = records.filter { it.status.equals("successful", ignoreCase = true) }
        val paymentsByDay = successfulPayments.groupBy { rec ->
            val date = rec.createdAt?.toDate() ?: rec.updatedAt?.toDate() ?: java.util.Date()
            DeviceUtils.formatDateKey(date)
        }

        val creditedRewards = rewards.filter { it.status == "credited" || it.status == "unlocked" }
        val rewardsByDay = creditedRewards.groupBy { rew ->
            val date = rew.createdAt?.toDate() ?: java.util.Date()
            DeviceUtils.formatDateKey(date)
        }

        val profileFallbackDayKey = profile?.updatedAt?.toDate()?.let { DeviceUtils.formatDateKey(it) }
            ?: profile?.createdAt?.toDate()?.let { DeviceUtils.formatDateKey(it) }
            ?: todayKey
        val profilePaidFallbackInr = if (successfulPayments.isEmpty() && (profile?.totalPaidInr ?: 0L) > 0L) {
            profile?.totalPaidInr ?: 0L
        } else {
            0L
        }

        (89 downTo 0).map { offset ->
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -offset)
            }
            val dKey = DeviceUtils.formatDateKey(cal.time)
            val sLabel = shortFmt.format(cal.time)
            val dayPayments = paymentsByDay[dKey].orEmpty()
            val dayRewards = rewardsByDay[dKey].orEmpty()

            var revenue = dayPayments.sumOf { it.amountInr } + dayRewards.sumOf { it.bonusInr }
            var txCount = dayPayments.size + dayRewards.size
            if (dKey == profileFallbackDayKey && profilePaidFallbackInr > 0L && dayPayments.isEmpty()) {
                revenue += profilePaidFallbackInr
                txCount += 1
            }

            com.example.data.model.DailyRevenueTrendPoint(
                dateKey = dKey,
                shortLabel = sLabel,
                revenueInr = revenue,
                transactionCount = txCount
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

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
                        if (profile.referredByCode.isNotBlank() || !isWithinSevenDaysOfAccountCreation(profile)) {
                            dismissNewUserReferralPopup()
                        } else {
                            _showNewUserReferralPopup.value =
                                sessionStore.shouldShowNewUserReferralPopup(currentUserId)
                        }
                        applyEnginesUpdate(_engines.value)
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
                kotlinx.coroutines.flow.combine(
                    firestoreRepository.observeAiEngines(),
                    com.example.core.AiModelManagerSync.visibleModels
                ) { legacyEngines, dynamicPublic ->
                    if (dynamicPublic.isEmpty()) {
                        legacyEngines
                    } else {
                        val dynamicConfigs = dynamicPublic.map { it.toAiEngineConfig() }
                        val dynamicById = dynamicConfigs.associateBy { it.id }
                        val mergedLegacy = legacyEngines.map { base ->
                            dynamicById[base.id] ?: base
                        }
                        val baseIds = mergedLegacy.map { it.id }.toSet()
                        mergedLegacy + dynamicConfigs.filter { it.id !in baseIds }
                    }
                }.collect { liveEngines ->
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
                            ctrl.safeCoreDefaultHashtags
                        } else {
                            st.hashtagCount.coerceIn(ctrl.safeCoreMinHashtags, ctrl.safeCoreMaxHashtags)
                        }
                        st.copy(hashtagCount = nextHashtags)
                    }
                }
            }
        }
    }

    private var pendingSubscriptionPromoCode: String = ""
    private var pendingSubscriptionPromoDiscount: Int = 0

    private fun observeRazorpayResults() {
        viewModelScope.launch {
            RazorpayCheckoutBridge.events.collect { event ->
                val kind = when (event) {
                    is RazorpayCheckoutEvent.Success -> event.checkoutKind
                    is RazorpayCheckoutEvent.Failure -> event.checkoutKind
                }
                if (kind != "subscription") return@collect
                when (event) {
                    is RazorpayCheckoutEvent.Success -> {
                        val appliedPromo = pendingSubscriptionPromoCode
                        val appliedPromoDiscount = pendingSubscriptionPromoDiscount
                        pendingSubscriptionPromoCode = ""
                        pendingSubscriptionPromoDiscount = 0
                        if (appliedPromo.isNotBlank() && currentUserId.isNotBlank()) {
                            viewModelScope.launch {
                                com.example.core.PromoCodeManager(appContext)
                                    .recordRedemption(appliedPromo, currentUserId)
                            }
                        }
                        val profile = _userProfile.value
                            ?: firestoreRepository.getUserProfileOnce(currentUserId).getOrNull()
                            ?: if (currentUserId.isNotBlank()) {
                                UserProfile(
                                    id = currentUserId,
                                    userId = currentUserId,
                                    email = Firebase.auth.currentUser?.email.orEmpty()
                                )
                            } else {
                                return@collect
                            }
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
                            // Only run optional server HMAC check when both orderId and signature were issued by the order endpoint;
                            // if the backend is an AI/extraction host without /api/payments/verify, fall back cleanly to razorpay_sdk.
                            if (providersCfg.hasValidHttpsBackend && event.orderId.isNotBlank() && event.signature.isNotBlank()) {
                                val idToken = runCatching {
                                    Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
                                }.getOrNull().orEmpty()
                                if (idToken.isNotBlank()) {
                                    val serverVerify = runCatching {
                                        serverAiApiService.verifyRazorpayPayment(
                                            backendBaseUrl = providersCfg.backendBaseUrl,
                                            firebaseIdToken = idToken,
                                            paymentId = event.paymentId,
                                            orderId = event.orderId,
                                            signature = event.signature,
                                            subscriptionId = event.subscriptionId,
                                            planId = event.planId,
                                            amountInr = event.totalAmountInr
                                        )
                                    }.getOrNull()
                                    if (serverVerify != null && serverVerify.isSuccess && serverVerify.getOrNull() == true) {
                                        verificationMethod = "server_hmac"
                                    }
                                }
                            }

                            val cfgSnap = plansConfig.value
                            commerceRepository.finalizePaymentRecordSuccess(
                                paymentRecordDocId = event.paymentRecordDocId,
                                paymentId = event.paymentId,
                                orderId = event.orderId,
                                signature = event.signature,
                                queued = event.isQueuedPurchase,
                                verificationMethod = verificationMethod,
                                fallbackProfile = profile,
                                fallbackPlan = matchedPlan,
                                fallbackSubscriptionId = event.subscriptionId,
                                fallbackBaseAmountInr = event.baseAmountInr,
                                fallbackGstAmountInr = event.gstAmountInr,
                                fallbackTotalInr = event.totalAmountInr,
                                fallbackMode = resolvedMode,
                                promoCode = appliedPromo,
                                discountAmountInr = appliedPromoDiscount,
                                gstEnabled = cfgSnap.gstEnabled && cfgSnap.effectiveGstPercent > 0,
                                gstPercent = cfgSnap.effectiveGstPercent,
                                gstOffLabel = cfgSnap.effectiveGstOffLabel
                            )

                            val res = commerceRepository.activateOrQueueSubscriptionPlan(
                                profile = profile,
                                plan = matchedPlan,
                                paymentId = event.paymentId,
                                subscriptionId = event.subscriptionId,
                                totalPaidInr = event.totalAmountInr,
                                referralConfig = referralConfig.value,
                                paymentRecordDocId = event.paymentRecordDocId,
                                baseAmountInr = event.baseAmountInr.coerceAtLeast(1)
                            )
                            res.onSuccess { (updatedProfile, wasQueued) ->
                                _userProfile.value = updatedProfile
                                runCatching {
                                    CachedSessionStore(appContext).saveVerifiedSession(
                                        uid = currentUserId,
                                        deviceId = updatedProfile.activeDeviceId.ifBlank { DeviceUtils.getConsistentDeviceId(appContext) },
                                        profile = updatedProfile
                                    )
                                }
                                // Commission preview strictly on Base Plan Price excluding GST
                                val paidBase = if (event.baseAmountInr > 0) event.baseAmountInr else matchedPlan.priceInr
                                val refBonus = referralConfig.value.calculateCommissionInr(paidBase, matchedPlan.priceInr)
                                val commPercent = referralConfig.value.effectiveCommissionPercent
                                val msg = if (wasQueued) {
                                    "Backup plan queued and ready."
                                } else {
                                    "Your Ad-Free Studio is now active."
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
                                    message = msg,
                                    promoCode = appliedPromo,
                                    discountAmountInr = appliedPromoDiscount,
                                    gstEnabled = cfgSnap.gstEnabled && cfgSnap.effectiveGstPercent > 0,
                                    gstPercent = cfgSnap.effectiveGstPercent,
                                    gstOffLabel = cfgSnap.effectiveGstOffLabel,
                                    aiCreditsGranted = matchedPlan.effectiveAiCredits,
                                    durationDays = matchedPlan.durationDays
                                )
                            }.onFailure { err ->
                                val errMsg = err.localizedMessage.orEmpty()
                                val failMsg = if (errMsg.contains("Only 2 plans are allowed", ignoreCase = true)) {
                                    UserProfile.MAX_PLANS_LIMIT_MESSAGE
                                } else {
                                    "Your payment was received, but activation is still syncing. Retry now or report it for quick verification."
                                }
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
                        pendingSubscriptionPromoCode = ""
                        pendingSubscriptionPromoDiscount = 0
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

    fun retryPendingActivation(receipt: PaymentCheckoutReceipt) {
        val currentProfile = _userProfile.value ?: return
        val cleanPayId = receipt.paymentId.trim()
        if (cleanPayId.isBlank()) {
            _toastMessage.value = "No completed payment found to retry. Please try again."
            return
        }
        val matchedPlan = plansConfig.value.plans.firstOrNull { it.id == receipt.planId }
            ?: com.example.data.model.defaultSubscriptionPlans(0).firstOrNull { it.id == receipt.planId }
            ?: return
        viewModelScope.launch {
            _isProcessingCommerce.value = true
            try {
                val res = commerceRepository.activateOrQueueSubscriptionPlan(
                    profile = currentProfile,
                    plan = matchedPlan,
                    paymentId = cleanPayId,
                    subscriptionId = receipt.subscriptionId,
                    totalPaidInr = receipt.totalAmountInr.coerceAtLeast(matchedPlan.priceInr),
                    referralConfig = referralConfig.value,
                    baseAmountInr = receipt.baseAmountInr.coerceAtLeast(matchedPlan.priceInr)
                )
                res.onSuccess { (updatedProfile, wasQueued) ->
                    _userProfile.value = updatedProfile
                    val okMsg = if (wasQueued) "Backup plan queued and ready." else "Your Ad-Free Studio is now active."
                    _toastMessage.value = okMsg
                    _errorBanner.value = null
                    _lastPaymentReceipt.value = receipt.copy(
                        success = true,
                        queued = wasQueued,
                        message = okMsg
                    )
                }.onFailure { err ->
                    val clean = err.localizedMessage.orEmpty()
                    val friendly = if (clean.contains("Only 2 plans are allowed", ignoreCase = true)) {
                        UserProfile.MAX_PLANS_LIMIT_MESSAGE
                    } else {
                        "Your payment is still syncing. Please wait a moment or tap Report Pending Issue."
                    }
                    _toastMessage.value = friendly
                }
            } finally {
                _isProcessingCommerce.value = false
            }
        }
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
    fun launchPlanCheckout(
        activity: Activity?,
        plan: SubscriptionPlanConfig,
        promoCode: String = "",
        promoDiscountInr: Int = 0
    ) {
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
        // STRICT 2-PLAN LIMIT GUARD (1 Active Plan + 1 Backup Plan max per account)
        if (profile.hasReachedMaxPlanLimit()) {
            _errorBanner.value = UserProfile.MAX_PLANS_LIMIT_MESSAGE
            _toastMessage.value = UserProfile.MAX_PLANS_LIMIT_MESSAGE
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
        val safeDiscount = promoDiscountInr.coerceIn(0, (plan.priceInr - 1).coerceAtLeast(0))
        val discountedBase = (plan.priceInr - safeDiscount).coerceAtLeast(1)
        var resolvedBase = discountedBase
        var resolvedGst = kotlin.math.round((discountedBase * effectiveGst) / 100.0).toInt()
        var resolvedTotal = (resolvedBase + resolvedGst).coerceAtLeast(1)
        pendingSubscriptionPromoCode = if (safeDiscount > 0) promoCode.trim().uppercase() else ""
        pendingSubscriptionPromoDiscount = safeDiscount
        val providersCfg = apiProvidersConfig.value

        viewModelScope.launch {
            _isProcessingCommerce.value = true
            _errorBanner.value = null
            _checkoutStatusLabel.value = "Checking plan limit & preparing Razorpay checkout..."
            try {
                // Verify live server profile before launching payment so a user with 1 Active + 1 Backup plan is never charged for a 3rd plan
                val liveProfile = firestoreRepository.getUserProfileOnce(currentUserId).getOrNull() ?: profile
                _userProfile.value = liveProfile
                if (liveProfile.hasReachedMaxPlanLimit()) {
                    _errorBanner.value = UserProfile.MAX_PLANS_LIMIT_MESSAGE
                    _toastMessage.value = UserProfile.MAX_PLANS_LIMIT_MESSAGE
                    return@launch
                }
                val isQueued = liveProfile.hasActivePaidPlan()
                val subId = DeviceUtils.generateSubscriptionId()
                var effectiveKeyId = RazorpayCheckoutBridge.sanitizeKeyId(cfg.razorpayKeyId)
                var effectiveMode = RazorpayCheckoutBridge.resolveModeForKey(effectiveKeyId, cfg.effectiveMode)
                var razorpayOrderId = ""
                var preCreatedDocId = ""

                // 1. If Server Backend URL is configured, try creating an official Razorpay Order; fall back cleanly to direct SDK if unavailable
                if (providersCfg.hasValidHttpsBackend) {
                    _checkoutStatusLabel.value = "Creating secure Razorpay Order..."
                    val idToken = runCatching {
                        Firebase.auth.currentUser?.getIdToken(false)?.await()?.token
                    }.getOrNull().orEmpty()
                    if (idToken.isNotBlank()) {
                        val orderRes = runCatching {
                            serverAiApiService.createRazorpayOrder(
                                backendBaseUrl = providersCfg.backendBaseUrl,
                                firebaseIdToken = idToken,
                                planId = plan.id,
                                subscriptionId = subId,
                                amountInr = resolvedTotal
                            )
                        }.getOrNull()
                        if (orderRes != null && orderRes.isSuccess) {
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
                    }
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
                        orderId = razorpayOrderId,
                        promoCode = pendingSubscriptionPromoCode,
                        discountAmountInr = pendingSubscriptionPromoDiscount,
                        gstEnabled = cfg.gstEnabled && effectiveGst > 0,
                        gstPercent = effectiveGst,
                        gstOffLabel = cfg.effectiveGstOffLabel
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

    private val _lastSubmittedSubscriptionReport = MutableStateFlow<PendingSubscriptionReport?>(null)
    val lastSubmittedSubscriptionReport: StateFlow<PendingSubscriptionReport?> = _lastSubmittedSubscriptionReport.asStateFlow()

    private val _pendingReportSubmitError = MutableStateFlow<String?>(null)
    val pendingReportSubmitError: StateFlow<String?> = _pendingReportSubmitError.asStateFlow()

    fun clearPendingSubscriptionReportDialogState() {
        _lastSubmittedSubscriptionReport.value = null
        _pendingReportSubmitError.value = null
    }

    fun submitPendingSubscriptionReport(
        plan: SubscriptionPlanConfig,
        amountPaidInr: Int,
        paymentReference: String,
        whatsappNumber: String,
        issueNote: String,
        subscriptionId: String = "",
        paymentStatus: String = "pending",
        onSuccess: (PendingSubscriptionReport) -> Unit = {}
    ) {
        val currentProfile = _userProfile.value ?: UserProfile(
            userId = currentUserId,
            email = Firebase.auth.currentUser?.email.orEmpty(),
            firstName = Firebase.auth.currentUser?.displayName.orEmpty().ifBlank { "Creator" }
        )
        val whatsappError = com.example.data.model.validateReportWhatsappNumber(whatsappNumber)
        if (whatsappError != null) {
            _pendingReportSubmitError.value = whatsappError
            return
        }
        val cleanWhatsapp = com.example.data.model.normalizeReportWhatsappNumber(whatsappNumber)
        viewModelScope.launch {
            _isProcessingCommerce.value = true
            _pendingReportSubmitError.value = null
            _errorBanner.value = null
            try {
                commerceRepository.submitPendingSubscriptionReport(
                    profile = currentProfile,
                    plan = plan,
                    amountPaidInr = amountPaidInr,
                    paymentReference = paymentReference,
                    whatsappNumber = cleanWhatsapp,
                    issueNote = issueNote,
                    subscriptionId = subscriptionId,
                    paymentStatus = paymentStatus
                ).onSuccess { savedReport ->
                    _lastSubmittedSubscriptionReport.value = savedReport
                    _pendingReportSubmitError.value = null
                    _toastMessage.value = "Report Submitted (#${savedReport.id.take(8).uppercase()}) • WhatsApp: $cleanWhatsapp"
                    onSuccess(savedReport)
                }.onFailure { err ->
                    val errMsg = err.localizedMessage ?: "Could not submit report. Please check your connection and tap Retry."
                    _pendingReportSubmitError.value = errMsg
                }
            } finally {
                _isProcessingCommerce.value = false
            }
        }
    }

    fun dismissNewUserReferralPopup() {
        sessionStore.dismissNewUserReferralPopupPermanently(currentUserId)
        _showNewUserReferralPopup.value = false
    }

    fun isWithinSevenDaysOfAccountCreation(profile: UserProfile? = _userProfile.value): Boolean {
        val sevenDaysMs = 7L * 24L * 60L * 60L * 1000L
        val createdMs = profile?.createdAt?.toDate()?.time?.takeIf { it > 0L }
            ?: sessionStore.getAccountCreatedAtMillis(currentUserId).takeIf { it > 0L }
            ?: Firebase.auth.currentUser?.metadata?.creationTimestamp?.takeIf { it > 0L }
            ?: 0L
        return createdMs <= 0L || (System.currentTimeMillis() - createdMs) <= sevenDaysMs
    }

    // --- Referrals, 30-Day Hold & Withdrawals ---
    fun claimReferralCodeManually(rawCode: String, onSuccess: () -> Unit = {}) {
        val profile = _userProfile.value ?: return
        viewModelScope.launch {
            _isProcessingCommerce.value = true
            _errorBanner.value = null
            try {
                commerceRepository.claimReferralCodeManually(profile, rawCode)
                    .onSuccess { updatedProfile ->
                        _userProfile.value = updatedProfile
                        dismissNewUserReferralPopup()
                        runCatching {
                            sessionStore.saveVerifiedSession(
                                uid = currentUserId,
                                deviceId = updatedProfile.activeDeviceId.ifBlank { DeviceUtils.getConsistentDeviceId(appContext) },
                                profile = updatedProfile
                            )
                        }
                        val ownerLabel = updatedProfile.referredByName.ifBlank { "Creator" }
                        _toastMessage.value = "Referral linked: ${updatedProfile.referredByCode} ($ownerLabel)."
                        onSuccess()
                    }
                    .onFailure { err ->
                        val raw = err.localizedMessage.orEmpty()
                        val msg = when {
                            raw.contains("PERMISSION_DENIED", ignoreCase = true) ->
                                "Could not link referral code right now. Please check the code and try again."
                            raw.isNotBlank() -> raw
                            else -> "Invalid referral code."
                        }
                        _errorBanner.value = msg
                        _toastMessage.value = msg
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
        val now = System.currentTimeMillis()
        // Prevent double-click duplicate withdrawal submissions
        if (_isProcessingCommerce.value || (now - lastWithdrawalClickMillis) < 2500L) {
            return
        }
        val cfg = referralConfig.value
        if (!cfg.isWithdrawalOpenToday(now)) {
            _errorBanner.value = "Withdrawals are locked from the ${cfg.lockedWindowBeforeStartLabel()}. Monthly withdrawal window: ${cfg.withdrawalWindowLabel()}."
            return
        }
        val available = referralWalletSummary.value.availableToWithdrawInr
        if (amountInr <= 0 || amountInr > available) {
            _errorBanner.value = "Insufficient available balance (₹$available available)."
            return
        }
        lastWithdrawalClickMillis = now
        _isProcessingCommerce.value = true
        // Immediately deduct requested amount from available balance while submitting
        _optimisticWithdrawnInr.value += amountInr
        viewModelScope.launch {
            _errorBanner.value = null
            try {
                commerceRepository.submitWithdrawalRequest(
                    profile = profile,
                    type = type,
                    amountInr = amountInr,
                    availableUnlockedInr = available,
                    referralConfig = cfg,
                    voucherBrand = voucherBrand,
                    upiId = upiId,
                    bankAccountNumber = bankAccountNumber,
                    ifscCode = ifscCode,
                    accountHolderName = accountHolderName
                ).onSuccess {
                    _toastMessage.value = "₹$amountInr deducted immediately & withdrawal request submitted to Admin!"
                    onSuccess()
                }.onFailure { err ->
                    _errorBanner.value = err.localizedMessage ?: "Withdrawal request failed."
                }
            } finally {
                // Once Firestore snapshot emits the new withdrawal document (or on failure), release optimistic hold
                _optimisticWithdrawnInr.value = (_optimisticWithdrawnInr.value - amountInr).coerceAtLeast(0)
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
                    _errorBanner.value = "Enter at least 10 characters of script, upload media, or tap Mic first."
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
            _errorBanner.value = "Add at least 10 characters of script or extract from an audio/video file first."
        }
    }

    fun startNewStudioSession(showToast: Boolean = true) {
        _errorBanner.value = null
        _studioState.update { current ->
            StudioUiState(
                selectedPlatform = current.selectedPlatform,
                inputLanguage = current.inputLanguage,
                outputLanguage = current.outputLanguage,
                selectedEngineId = current.selectedEngineId,
                hashtagCount = current.hashtagCount,
                titleCount = current.titleCount,
                keywordCount = current.keywordCount,
                togglePinnedComment = current.togglePinnedComment
            )
        }
        if (showToast) {
            _toastMessage.value = "Started a fresh SEO Studio project."
        }
    }

    fun selectPlatform(preset: PlatformPreset) {
        _studioState.update { it.copy(selectedPlatform = preset) }
    }

    private fun hasActiveSubscriptionForModules(): Boolean {
        return _userProfile.value?.hasActivePaidPlan() == true || isAdFreeUser.value
    }

    private fun applyEnginesUpdate(loadedEngines: List<AiEngineConfig>) {
        val previous = _engines.value
        val normalized = normalizeAiEngines(loadedEngines)
        _engines.value = normalized
        val hasPaidSub = hasActiveSubscriptionForModules()
        val currentId = _studioState.value.selectedEngineId
        val currentMatch = normalized.firstOrNull { it.id == currentId }
        val isCurrentUsable = currentMatch != null && currentMatch.enabled && !currentMatch.isLockedForUser(hasPaidSub)
        if (!isCurrentUsable) {
            val fallback = normalized.firstOrNull { it.enabled && !it.isLockedForUser(hasPaidSub) }
                ?: normalized.firstOrNull { it.enabled }
                ?: normalized.first()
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
        val hasPaidSub = hasActiveSubscriptionForModules()
        if (target.isLockedForUser(hasPaidSub)) {
            _toastMessage.value = "${target.displayName} is a Paid Pro module. Subscribe to any plan to unlock all 4 modules."
            return
        }
        _errorBanner.value = null
        _studioState.update { it.copy(selectedEngineId = target.id) }
    }

    fun currentSelectedEngine(): AiEngineConfig {
        val id = _studioState.value.selectedEngineId
        val all = _engines.value.ifEmpty { defaultAiEngines() }
        val hasPaidSub = hasActiveSubscriptionForModules()
        val exact = all.firstOrNull { it.id == id }
        if (exact != null && exact.enabled && !exact.isLockedForUser(hasPaidSub)) return exact
        return all.firstOrNull { it.enabled && !it.isLockedForUser(hasPaidSub) }
            ?: all.firstOrNull { it.enabled }
            ?: exact
            ?: all.first()
    }

    fun setHashtagCount(count: Int) {
        userModifiedHashtags = true
        val clamped = count.coerceIn(3, 15)
        _studioState.update { it.copy(hashtagCount = clamped) }
    }

    fun setTitleCount(count: Int) {
        _studioState.update { it.copy(titleCount = count.coerceIn(1, 6)) }
    }

    fun setKeywordCount(count: Int) {
        _studioState.update { it.copy(keywordCount = count.coerceIn(1, 50)) }
    }

    fun togglePinnedCommentOutput() {
        _studioState.update { it.copy(togglePinnedComment = !it.togglePinnedComment) }
    }

    fun extractSpokenScriptFromVideo(uri: Uri) {
        if (!studioControls.value.uploadVideoEnabled) {
            _errorBanner.value = "Media upload script extraction is currently disabled by Admin."
            return
        }
        activeMediaJob?.cancel()
        activeMediaJob = viewModelScope.launch {
            _errorBanner.value = null
            val meta = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.example.core.OnDeviceVideoTranscriber.inspectVideoFile(appContext, uri)
            }
            if (!meta.isValid) {
                _studioState.update {
                    it.copy(
                        selectedVideoFile = meta,
                        selectedAudioFile = null,
                        isExtractingVideo = false,
                        videoExtractProgress = 0f,
                        videoExtractStage = "",
                        videoExtractStatusNote = null,
                        audioExtractStatusNote = null,
                        mediaExtractFailed = true,
                        mediaExtractError = meta.validationMessage,
                        mediaNeedsSpeechPermission = false
                    )
                }
                return@launch
            }

            _studioState.update {
                it.copy(
                    selectedVideoFile = meta,
                    selectedAudioFile = null,
                    audioExtractStatusNote = null,
                    isExtractingVideo = true,
                    videoExtractProgress = 0.06f,
                    videoExtractStage = "Preparing ${meta.fileName} (${meta.sizeLabel})...",
                    videoExtractStatusNote = null,
                    mediaExtractFailed = false,
                    mediaExtractError = null,
                    mediaNeedsSpeechPermission = false
                )
            }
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
                    val cleanText = transcript.take(com.example.core.OnDeviceVideoTranscriber.MAX_SCRIPT_CHARS)
                    val wc = cleanText.trim().split(Regex("\\s+")).count { it.isNotBlank() }
                    val lines = cleanText.lines().count { it.isNotBlank() }
                    _studioState.update {
                        it.copy(
                            scriptText = cleanText,
                            scriptSourceType = "Media Video",
                            videosExtractedThisSession = it.videosExtractedThisSession + 1,
                            videoExtractStatusNote = "Extracted $wc words ($lines timestamped lines) from ${meta.fileName}.",
                            mediaExtractFailed = false,
                            mediaExtractError = null,
                            mediaNeedsSpeechPermission = false
                        )
                    }
                    _toastMessage.value = "Video script extracted into editor!"
                }.onFailure { err ->
                    val needsPerm = err is com.example.core.SpeechPermissionRequiredException
                    val reason = err.localizedMessage?.trim().orEmpty()
                        .ifBlank { "Could not extract speech or captions from ${meta.fileName}." }
                    _studioState.update {
                        it.copy(
                            videoExtractStatusNote = null,
                            mediaExtractFailed = true,
                            mediaExtractError = reason,
                            mediaNeedsSpeechPermission = needsPerm
                        )
                    }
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

    fun onAudioFileSelected(uri: Uri) {
        if (!studioControls.value.uploadVideoEnabled) {
            _errorBanner.value = "Media upload script extraction is currently disabled by Admin."
            return
        }
        activeMediaJob?.cancel()
        activeMediaJob = viewModelScope.launch {
            _errorBanner.value = null
            val meta = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                com.example.core.OnDeviceVideoTranscriber.inspectAudioFile(appContext, uri)
            }
            if (!meta.isValid) {
                _studioState.update {
                    it.copy(
                        selectedAudioFile = meta,
                        selectedVideoFile = null,
                        videoExtractStatusNote = null,
                        audioFlowStep = 1,
                        isExtractingAudio = false,
                        audioExtractProgress = 0f,
                        audioExtractStage = "",
                        audioExtractStatusNote = null,
                        audioUsedFallbackEditor = false,
                        mediaExtractFailed = true,
                        mediaExtractError = meta.validationMessage,
                        mediaNeedsSpeechPermission = false
                    )
                }
                return@launch
            }

            _studioState.update {
                it.copy(
                    selectedAudioFile = meta,
                    selectedVideoFile = null,
                    videoExtractStatusNote = null,
                    audioFlowStep = 2,
                    isExtractingAudio = true,
                    audioExtractProgress = 0.06f,
                    audioExtractStage = "Preparing ${meta.fileName} (${meta.sizeLabel})...",
                    audioExtractStatusNote = null,
                    audioUsedFallbackEditor = false,
                    mediaExtractFailed = false,
                    mediaExtractError = null,
                    mediaNeedsSpeechPermission = false
                )
            }

            try {
                val outcome = com.example.core.OnDeviceVideoTranscriber.extractScriptFromAudioOnDevice(
                    context = appContext,
                    audioUri = uri,
                    metadata = meta,
                    inputLanguage = _studioState.value.inputLanguage,
                    existingScriptText = _studioState.value.scriptText,
                    onProgress = { progress ->
                        _studioState.update { it.copy(audioExtractProgress = progress) }
                    },
                    onStage = { stage ->
                        _studioState.update { it.copy(audioExtractStage = stage) }
                    }
                )
                if (outcome.isSuccess && outcome.transcript.isNotBlank()) {
                    _studioState.update {
                        it.copy(
                            scriptText = outcome.transcript.take(com.example.core.OnDeviceVideoTranscriber.MAX_SCRIPT_CHARS),
                            scriptSourceType = "Media Audio",
                            audioFlowStep = 3,
                            audioExtractStatusNote = outcome.statusNote,
                            audioUsedFallbackEditor = false,
                            mediaExtractFailed = false,
                            mediaExtractError = null,
                            mediaNeedsSpeechPermission = false,
                            videosExtractedThisSession = it.videosExtractedThisSession + 1
                        )
                    }
                    _toastMessage.value = "Audio script extracted into editor!"
                } else {
                    _studioState.update {
                        it.copy(
                            audioFlowStep = 1,
                            audioExtractStatusNote = null,
                            audioUsedFallbackEditor = false,
                            mediaExtractFailed = true,
                            mediaExtractError = outcome.statusNote.ifBlank {
                                "Could not extract speech or captions from ${meta.fileName}."
                            },
                            mediaNeedsSpeechPermission = outcome.needsSpeechPermission
                        )
                    }
                }
            } catch (e: Exception) {
                _studioState.update {
                    it.copy(
                        audioFlowStep = 1,
                        audioExtractStatusNote = null,
                        audioUsedFallbackEditor = false,
                        mediaExtractFailed = true,
                        mediaExtractError = e.localizedMessage?.takeIf { msg -> msg.isNotBlank() }
                            ?: "Could not extract script from ${meta.fileName}. Tap Retry or use Mic / Write Script.",
                        mediaNeedsSpeechPermission = e is com.example.core.SpeechPermissionRequiredException
                    )
                }
            } finally {
                _studioState.update {
                    it.copy(
                        isExtractingAudio = false,
                        audioExtractProgress = 0f,
                        audioExtractStage = ""
                    )
                }
            }
        }
    }

    fun extractSpokenScriptFromSelectedAudio() {
        val meta = _studioState.value.selectedAudioFile ?: return
        val audioUri = runCatching { Uri.parse(meta.uriString) }.getOrNull() ?: return
        onAudioFileSelected(audioUri)
    }

    fun retrySelectedMediaExtraction() {
        val current = _studioState.value
        val audioMeta = current.selectedAudioFile
        val videoMeta = current.selectedVideoFile
        when {
            audioMeta != null -> {
                val uri = runCatching { Uri.parse(audioMeta.uriString) }.getOrNull() ?: return
                onAudioFileSelected(uri)
            }
            videoMeta != null -> {
                val uri = runCatching { Uri.parse(videoMeta.uriString) }.getOrNull() ?: return
                extractSpokenScriptFromVideo(uri)
            }
        }
    }

    fun openAudioTranscriptFallbackEditor() {
        // Honest fallback: never write fabricated outlines — clear error banner so user can type or dictate via Mic
        _studioState.update {
            it.copy(
                mediaExtractFailed = false,
                mediaExtractError = null,
                mediaNeedsSpeechPermission = false,
                audioExtractStatusNote = "Ready to type, paste, or use Mic dictation below."
            )
        }
    }

    fun clearSelectedAudioFile() {
        cancelMediaProcessing()
        _studioState.update {
            it.copy(
                selectedAudioFile = null,
                selectedVideoFile = null,
                videoExtractStatusNote = null,
                audioFlowStep = 1,
                isExtractingAudio = false,
                audioExtractProgress = 0f,
                audioExtractStage = "",
                audioExtractStatusNote = null,
                audioUsedFallbackEditor = false,
                isFetchingYouTube = false,
                youtubeFetchProgress = 0f,
                youtubeFetchStep = 1,
                youtubeFetchStage = "",
                youtubeSourceLabel = "",
                mediaExtractFailed = false,
                mediaExtractError = null,
                mediaNeedsSpeechPermission = false
            )
        }
    }

    fun cancelMediaProcessing() {
        activeMediaJob?.cancel()
        activeMediaJob = null
        _studioState.update {
            it.copy(
                isExtractingAudio = false,
                audioExtractProgress = 0f,
                audioExtractStage = "",
                isExtractingVideo = false,
                videoExtractProgress = 0f,
                videoExtractStage = "",
                isFetchingYouTube = false,
                youtubeFetchProgress = 0f,
                youtubeFetchStep = 1,
                youtubeFetchStage = "",
                youtubeSourceLabel = ""
            )
        }
    }

    fun fetchYouTubeLink(rawUrl: String) {
        val cleanUrl = rawUrl.trim()
        if (!com.example.core.YouTubeLinkFetcher.isValidYouTubeUrl(cleanUrl)) {
            _toastMessage.value = "Please paste a valid YouTube video link."
            return
        }
        activeMediaJob?.cancel()
        _errorBanner.value = null
        activeMediaJob = viewModelScope.launch {
            _studioState.update {
                it.copy(
                    youtubeUrlInput = cleanUrl,
                    isFetchingYouTube = true,
                    youtubeFetchStep = 1,
                    youtubeFetchProgress = 0.14f,
                    youtubeFetchStage = "Verifying YouTube link...",
                    youtubeSourceLabel = "YouTube Link",
                    mediaExtractFailed = false,
                    mediaExtractError = null,
                    mediaNeedsSpeechPermission = false
                )
            }
            try {
                val res = com.example.core.YouTubeLinkFetcher.fetchVideoContext(
                    rawUrl = cleanUrl,
                    onStep = { step, progress, subtitle ->
                        _studioState.update {
                            it.copy(
                                youtubeFetchStep = step,
                                youtubeFetchProgress = progress,
                                youtubeFetchStage = subtitle
                            )
                        }
                    }
                )
                res.onSuccess { outcome ->
                    _studioState.update {
                        it.copy(
                            scriptText = outcome.transcriptOrContext.take(com.example.core.OnDeviceVideoTranscriber.MAX_SCRIPT_CHARS),
                            scriptSourceType = outcome.sourceLabel,
                            youtubeFetchStep = 3,
                            youtubeFetchProgress = 1f,
                            youtubeFetchStage = "Ready to edit!",
                            mediaExtractFailed = false,
                            mediaExtractError = null
                        )
                    }
                    delay(280)
                    _toastMessage.value = "${outcome.sourceLabel} loaded into script editor!"
                }.onFailure { err ->
                    val reason = err.localizedMessage?.trim().orEmpty()
                        .ifBlank { "Could not fetch YouTube link. Paste your script directly." }
                    _studioState.update {
                        it.copy(
                            mediaExtractFailed = true,
                            mediaExtractError = reason
                        )
                    }
                    _toastMessage.value = reason
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _studioState.update {
                    it.copy(
                        isFetchingYouTube = false,
                        youtubeFetchProgress = 0f,
                        youtubeFetchStep = 1,
                        youtubeFetchStage = ""
                    )
                }
            }
        }
    }

    fun selectChannel(channelId: String) {
        _studioState.update { current ->
            current.copy(selectedChannelId = if (current.selectedChannelId == channelId) "" else channelId)
        }
    }

    fun saveCreatorChannel(
        existingId: String?,
        name: String,
        youtubeUrl: String = "",
        facebookUrl: String,
        instagramUrl: String,
        xUrl: String,
        telegramUrl: String,
        customLinks: List<com.example.data.local.CustomChannelLink>,
        nicheKeywords: String,
        commonHashtags: String,
        defaultDescriptionSnippet: String,
        onSaved: (com.example.data.local.CreatorChannelEntity) -> Unit = {}
    ) {
        val cleanName = name.trim()
        if (cleanName.isBlank()) {
            _toastMessage.value = "Channel name is required."
            return
        }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val id = existingId?.takeIf { it.isNotBlank() } ?: "ch_${UUID.randomUUID().toString().take(10)}"
            val existingCreated = creatorChannels.value.firstOrNull { it.id == id }?.createdAtMillis ?: now
            val entity = com.example.data.local.CreatorChannelEntity(
                id = id,
                ownerUid = currentUserId,
                name = cleanName,
                youtubeUrl = youtubeUrl.trim(),
                facebookUrl = facebookUrl.trim(),
                instagramUrl = instagramUrl.trim(),
                xUrl = xUrl.trim(),
                telegramUrl = telegramUrl.trim(),
                customLinksJson = com.example.data.local.CreatorChannelEntity.encodeCustomLinks(customLinks),
                nicheKeywords = nicheKeywords.trim(),
                commonHashtags = commonHashtags.trim(),
                defaultDescriptionSnippet = defaultDescriptionSnippet.trim(),
                createdAtMillis = existingCreated,
                updatedAtMillis = now
            )
            localDb.creatorChannelDao().upsertChannel(entity)
            _studioState.update { it.copy(selectedChannelId = entity.id) }
            _toastMessage.value = if (existingId.isNullOrBlank()) {
                "Channel \"${entity.name}\" added!"
            } else {
                "Channel \"${entity.name}\" updated!"
            }
            onSaved(entity)
        }
    }

    fun deleteCreatorChannel(channelId: String) {
        viewModelScope.launch {
            localDb.creatorChannelDao().deleteChannelById(channelId)
            _studioState.update { current ->
                if (current.selectedChannelId == channelId) current.copy(selectedChannelId = "") else current
            }
            _toastMessage.value = "Channel deleted."
        }
    }

    fun updateMicListeningState(
        isListening: Boolean,
        statusLabel: String = "",
        partialTranscript: String = ""
    ) {
        _studioState.update {
            it.copy(
                isMicListening = isListening,
                micStatusLabel = statusLabel,
                micPartialTranscript = partialTranscript
            )
        }
    }

    fun appendDictatedTextToScript(spokenText: String) {
        val clean = spokenText.trim()
        if (clean.isBlank()) return
        _studioState.update { current ->
            val existing = current.scriptText.trimEnd()
            val separator = when {
                existing.isEmpty() -> ""
                existing.endsWith("\n") -> ""
                existing.endsWith(".") || existing.endsWith("!") || existing.endsWith("?") -> " "
                else -> ". "
            }
            val formattedSpoken = clean.replaceFirstChar { ch ->
                if (ch.isLowerCase()) ch.titlecase() else ch.toString()
            }
            val combined = (existing + separator + formattedSpoken).take(com.example.core.OnDeviceVideoTranscriber.MAX_SCRIPT_CHARS)
            current.copy(
                scriptText = combined,
                scriptSourceType = "Mic/Speech",
                micPartialTranscript = ""
            )
        }
    }

    // --- 100% Local On-Device Script-to-SEO Pipeline (Core Engine Update 1.0) ---
    fun generateAssets(
        overrideTitle: Boolean? = null,
        overrideDescription: Boolean? = null,
        overrideHashtags: Boolean? = null,
        overrideKeywords: Boolean? = null,
        actionLabel: String = "Local SEO Pack Generation",
        bypassCooldownAndCache: Boolean = false,
        overridePoll: Boolean? = null
    ) {
        val state = _studioState.value
        if (state.isGenerating && !bypassCooldownAndCache) {
            return
        }
        if (!bypassCooldownAndCache && !com.example.ui.components.SkripzoActionThrottle.tryAcquire("generate_assets", 1200L)) {
            return
        }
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
        if (!bypassCooldownAndCache) {
            val rateResult = com.example.core.AiRateLimiter.checkAndAcquire(
                userId = profile.userId.ifBlank { profile.id },
                maxPerMinute = ctrl.aiRequestsPerMinute
            )
            if (!rateResult.allowed) {
                _errorBanner.value = "Please wait a few seconds before your next AI run (${rateResult.retryAfterSeconds}s)."
                return
            }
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

        val isPartialRegen = overrideTitle != null || overrideDescription != null ||
            overrideHashtags != null || overrideKeywords != null || overridePoll != null
        if (isPartialRegen) {
            recordPreferenceAction(PreferenceAction.SKIP_REGEN)
        }

        val platformSkipsDescription = state.selectedPlatform.skipsDescription
        val wantTitle = (overrideTitle ?: state.toggleTitle) && ctrl.allowTitleOutput
        val wantDesc = !platformSkipsDescription && (overrideDescription ?: state.toggleDescription) && ctrl.allowDescriptionOutput
        val wantHashtags = (overrideHashtags ?: state.toggleHashtags) && ctrl.allowHashtagsOutput
        val wantKeywords = (overrideKeywords ?: state.toggleKeywords) && ctrl.allowKeywordsOutput
        val wantPoll = (overridePoll ?: state.togglePoll) && ctrl.allowPollOutput
        val wantPinnedComment = state.togglePinnedComment

        if (!wantTitle && !wantDesc && !wantHashtags && !wantKeywords && !wantPoll && !wantPinnedComment) {
            _errorBanner.value = "Select at least one enabled SEO output to continue."
            return
        }

        val engine = currentSelectedEngine()
        if (!engine.enabled) {
            _errorBanner.value = "${engine.displayName} is currently disabled by Admin. Please select an active model."
            return
        }
        val hasPaidSub = hasActiveSubscriptionForModules()
        if (engine.isLockedForUser(hasPaidSub)) {
            _errorBanner.value = "${engine.displayName} requires an active subscription. Subscribe to any SKRIPZO plan to automatically unlock RankIQ & ScanIQ."
            return
        }
        val targetTitles = state.titleCount.coerceIn(1, 6)
        val targetKeywords = state.keywordCount.coerceIn(1, 50)
        val clampedHashtags = state.hashtagCount.coerceIn(3, 15)
        val agencyUnlocked = hasPaidSub || state.agencyPackRewardUnlocked
        val activeFileName = state.selectedVideoFile?.fileName ?: state.selectedAudioFile?.fileName
        val headerLabels = listOfNotNull(
            state.scriptSourceType.takeIf { it.isNotBlank() && it != "Media/Manual" }
        )

        activeGenerationJob?.cancel()
        val hadExistingResult = state.result != null
        activeGenerationJob = viewModelScope.launch {
            _studioState.update {
                it.copy(
                    currentStep = StudioWizardStep.RESULTS,
                    highestUnlockedStep = StudioWizardStep.RESULTS,
                    isGenerating = true,
                    generationStepIndex = 1,
                    generationProgress = 0.28f,
                    generationStageLabel = "Analyzing script & channel profile..."
                )
            }
            _errorBanner.value = null

            try {
                firestoreRepository.logGenerationActivity(
                    profile = profile,
                    actionTitle = "$actionLabel (${state.selectedPlatform.label})",
                    engineName = engine.displayName
                )

                val activeChannel = creatorChannels.value.firstOrNull { it.id == state.selectedChannelId }
                val kit = brandKit.value
                val brandContext = when {
                    activeChannel != null -> com.example.data.ai.ChannelSeoApplier.buildBrandContext(activeChannel)
                    kit != null && kit.brandName.isNotBlank() ->
                        "Channel: ${kit.brandName}, Niche: ${kit.niche}, Tone: ${kit.toneStyle}"
                    else -> ""
                }

                _studioState.update {
                    it.copy(
                        generationStepIndex = 2,
                        generationProgress = 0.72f,
                        generationStageLabel = "Synthesizing Outputs..."
                    )
                }

                val seoResult = kotlinx.coroutines.withTimeoutOrNull(15_000L) {
                    aiRepository.generateSeoAssets(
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
                        includePoll = wantPoll,
                        brandContext = brandContext,
                        fileName = activeFileName,
                        headerLabels = headerLabels,
                        languageLocked = state.languageLocked,
                        regionalLockIN = state.regionalLockIN,
                        agencyPackUnlocked = agencyUnlocked,
                        tasteCacheStore = tasteCacheStore,
                        bypassCache = bypassCooldownAndCache || isPartialRegen || activeChannel != null,
                        lastTriggerAtMillis = if (bypassCooldownAndCache) 0L else lastGenerationTriggerAtMs,
                        apiProvidersConfig = apiProvidersConfig.value
                    )
                } ?: Result.failure(java.util.concurrent.TimeoutException("Network timed out (15s). Please check your connection and tap Retry."))
                val seoBundle = seoResult.getOrElse { err ->
                    val errMsg = err.localizedMessage ?: "SEO generation failed."
                    _errorBanner.value = errMsg
                    if (err is CooldownActiveException) {
                        _toastMessage.value = errMsg
                    }
                    if (!hadExistingResult) {
                        _studioState.update { it.copy(currentStep = StudioWizardStep.PLATFORM_ENGINE) }
                    }
                    return@launch
                }

                lastGenerationTriggerAtMs = System.currentTimeMillis()
                val existing = state.result
                val projectId = existing?.projectId?.ifBlank { null } ?: "proj_${UUID.randomUUID().toString().take(10)}"
                val nextVersion = (existing?.versionNumber ?: 0) + 1

                val rawEnrichedTitles = if (wantTitle && seoBundle.titles.isNotEmpty()) {
                    com.example.data.ai.ChannelSeoApplier.enrichTitles(seoBundle.titles, activeChannel)
                } else {
                    existing?.titles.orEmpty()
                }
                val finalTitles = if (wantTitle) {
                    val expanded = rawEnrichedTitles.toMutableList()
                    val baseTopic = seoBundle.contextV1.topic.trim().ifBlank {
                        rawEnrichedTitles.firstOrNull().orEmpty().take(36)
                    }
                    val extras = listOf(
                        "$baseTopic — Quick Creator Guide",
                        "How to Nail $baseTopic (Step-by-Step)",
                        "$baseTopic Tips You Shouldn't Miss",
                        "$baseTopic Breakdown for Better Results"
                    ).filter { it.length <= 70 && expanded.none { ex -> ex.equals(it, ignoreCase = true) } }
                    for (ex in extras) {
                        if (expanded.size >= targetTitles) break
                        expanded.add(ex)
                    }
                    expanded.take(targetTitles)
                } else {
                    emptyList()
                }
                val finalHashtags = if (wantHashtags && seoBundle.hashtags.isNotEmpty()) {
                    com.example.data.ai.ChannelSeoApplier.mergeHashtags(seoBundle.hashtags, activeChannel)
                        .take(clampedHashtags)
                } else if (!wantHashtags) {
                    emptyList()
                } else {
                    existing?.hashtags.orEmpty()
                }
                val finalKeywords = if (wantKeywords && seoBundle.keywords.isNotEmpty()) {
                    com.example.data.ai.ChannelSeoApplier.mergeKeywords(seoBundle.keywords, activeChannel)
                        .take(targetKeywords)
                } else if (!wantKeywords) {
                    emptyList()
                } else {
                    existing?.keywords.orEmpty()
                }
                val finalDescription = when {
                    platformSkipsDescription -> ""
                    wantDesc && seoBundle.description.isNotBlank() ->
                        com.example.data.ai.ChannelSeoApplier.appendChannelFooterToDescription(seoBundle.description, activeChannel)
                    !wantDesc -> ""
                    else -> existing?.description.orEmpty()
                }
                val finalPairedTitles = if (wantTitle && finalTitles.isNotEmpty()) {
                    val tagsForPairing = finalHashtags.ifEmpty { seoBundle.hashtags }
                    if (tagsForPairing.isNotEmpty()) {
                        finalTitles.mapIndexed { idx, t -> "$t ${tagsForPairing[idx % tagsForPairing.size]}" }
                    } else {
                        finalTitles
                    }
                } else {
                    emptyList()
                }
                val generatedPinnedComment = if (wantPinnedComment) {
                    val topicHint = seoBundle.contextV1.topic.trim().ifBlank { "this topic" }
                    val ctaTail = activeChannel?.name?.trim()?.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()
                    "Which tip on $topicHint are you trying first? Drop your thoughts below$ctaTail!"
                } else {
                    ""
                }
                val platformSyncNote = when {
                    state.selectedPlatform == PlatformPreset.ALL_PLATFORMS ->
                        "All Platforms pack • ${seoBundle.syncBadgeNote}"
                    platformSkipsDescription ->
                        "Description skipped for ${state.selectedPlatform.shortSkipLabel} • ${seoBundle.syncBadgeNote}"
                    else -> seoBundle.syncBadgeNote
                }

                val mergedResult = StudioGenerationResult(
                    projectId = projectId,
                    titles = finalTitles,
                    pairedTitlesWithHashtag = finalPairedTitles,
                    bestRecommendedTitleIndex = seoBundle.bestRecommendedTitleIndex.coerceIn(0, (finalTitles.size - 1).coerceAtLeast(0)),
                    favoriteTitleIndex = existing?.favoriteTitleIndex ?: -1,
                    description = finalDescription,
                    hashtags = finalHashtags,
                    keywords = finalKeywords,
                    keywordCategoryGroups = if (wantKeywords && seoBundle.keywordCategoryGroups.isNotEmpty()) {
                        seoBundle.keywordCategoryGroups
                    } else {
                        existing?.keywordCategoryGroups.orEmpty()
                    },
                    policyAlerts = seoBundle.policyAlerts,
                    qualityAlignmentScore = seoBundle.qualityScore,
                    seoSyncNote = platformSyncNote,
                    outputLanguage = seoBundle.contextV1.language.ifBlank { state.outputLanguage },
                    aiEngineName = engine.displayName,
                    versionNumber = nextVersion,
                    contextV1 = seoBundle.contextV1,
                    titleScores = seoBundle.titleScores.take(finalTitles.size.coerceAtLeast(1)),
                    trendsUrl = seoBundle.trendsUrl,
                    trendsWorldwideUrl = seoBundle.trendsWorldwideUrl,
                    estimateLabel = seoBundle.estimateLabel,
                    agencyPackAngles = seoBundle.agencyPackAngles,
                    agencyPackBundle = seoBundle.agencyPackBundle,
                    agencyPackUnlocked = seoBundle.agencyPackUnlocked,
                    hookIqOpeningHooks = seoBundle.hookIqOpeningHooks,
                    cutIqShortsBeats = seoBundle.cutIqShortsBeats,
                    communityPoll = if (wantPoll && seoBundle.communityPoll != null) {
                        seoBundle.communityPoll
                    } else {
                        existing?.communityPoll
                    },
                    scanIqResult = seoBundle.scanIqResult,
                    exportBundleJson = seoBundle.exportBundleJson,
                    fromTasteCache = seoBundle.fromTasteCache,
                    chunkCount = seoBundle.chunkCount,
                    timestampsPreserved = seoBundle.timestampsPreserved,
                    pinnedComment = generatedPinnedComment
                )

                val defaultTarget = when {
                    mergedResult.titles.isNotEmpty() -> EditTarget.TITLE
                    !platformSkipsDescription && mergedResult.description.isNotBlank() -> EditTarget.DESCRIPTION
                    mergedResult.hashtags.isNotEmpty() -> EditTarget.HASHTAGS
                    mergedResult.keywords.isNotEmpty() -> EditTarget.KEYWORDS
                    mergedResult.communityPoll != null -> EditTarget.POLL
                    mergedResult.pinnedComment.isNotBlank() -> EditTarget.COMMENT
                    else -> EditTarget.TITLE
                }

                val welcomeBotMsg = ChatEditMessage(
                    id = UUID.randomUUID().toString(),
                    fromUser = false,
                    target = defaultTarget,
                    text = if (nextVersion == 1) {
                        "Your ${state.selectedPlatform.label} SEO pack is ready via ${engine.displayName}! Pick a scope pill above or tap a quick action below to refine your Title, Description, Hashtags, Keywords, Poll, or Comment."
                    } else {
                        "Updated to v$nextVersion via $actionLabel. Pick a scope pill above to refine any section."
                    }
                )

                val shouldOpenScanIqPopup = seoBundle.scanIqResult?.let {
                    it.findings.isNotEmpty() && !it.selfVerified
                } == true

                _studioState.update {
                    it.copy(
                        generationStepIndex = 3,
                        generationProgress = 1f,
                        generationStageLabel = "Ready to Review"
                    )
                }

                _studioState.update { current ->
                    current.copy(
                        currentStep = StudioWizardStep.RESULTS,
                        highestUnlockedStep = StudioWizardStep.RESULTS,
                        result = mergedResult,
                        activeResultTab = defaultTarget,
                        chatTarget = defaultTarget,
                        chatExpanded = false,
                        editedTitleIndices = emptySet(),
                        activeScanIqPopupResult = if (shouldOpenScanIqPopup) seoBundle.scanIqResult else null,
                        scanIqAuditLogs = tasteCacheStore.readScanIqAuditLogs(),
                        chatMessages = current.chatMessages + welcomeBotMsg
                    )
                }
                saveResultToLocalAndCloud(mergedResult, state, actionLabel)
                _toastMessage.value = if (seoBundle.fromTasteCache) {
                    "Instant Taste Cache hit via Core Engine 1.0!"
                } else {
                    "Core Engine SEO pack ready with ${engine.displayName}!"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "SEO generation failed", e)
                _errorBanner.value = e.localizedMessage ?: "Generation failed."
                if (!hadExistingResult) {
                    _studioState.update { it.copy(currentStep = StudioWizardStep.PLATFORM_ENGINE) }
                }
            } finally {
                activeGenerationJob = null
                _studioState.update {
                    it.copy(
                        isGenerating = false,
                        generationStageLabel = "",
                        generationStepIndex = 1,
                        generationProgress = 0f
                    )
                }
            }
        }
    }

    fun cancelGeneration() {
        activeGenerationJob?.cancel()
        activeGenerationJob = null
        val hadResult = _studioState.value.result != null
        _studioState.update {
            it.copy(
                isGenerating = false,
                generationStageLabel = "",
                generationStepIndex = 1,
                generationProgress = 0f,
                currentStep = if (hadResult) StudioWizardStep.RESULTS else StudioWizardStep.PLATFORM_ENGINE
            )
        }
        _toastMessage.value = "Generation cancelled."
    }

    fun toggleLanguageLocked() {
        _studioState.update { it.copy(languageLocked = !it.languageLocked) }
    }

    fun unlockAgencyPackViaRewardedAd() {
        _studioState.update { state ->
            val current = state.result
            val updatedResult = if (current != null) {
                val resolvedTrends = current.trendsUrl.ifBlank {
                    CoreEngine.buildGoogleTrendsUrl(current.contextV1.topic, state.regionalLockIN)
                }
                val angles = CoreEngine.buildAgencyMultiAngles(
                    contextV1 = current.contextV1,
                    trendsUrl = resolvedTrends
                )
                val agencyBundle = CoreEngine.buildAgencyPackBundle(
                    contextV1 = current.contextV1,
                    keywords = current.keywords,
                    exportBundleJson = current.exportBundleJson
                )
                current.copy(
                    agencyPackUnlocked = true,
                    agencyPackAngles = angles,
                    agencyPackBundle = agencyBundle
                )
            } else {
                null
            }
            state.copy(
                agencyPackRewardUnlocked = true,
                result = updatedResult ?: state.result
            )
        }
        _toastMessage.value = "AgencyPack multi-angle suite unlocked!"
    }

    fun resetStyleMemory() {
        tasteCacheStore.resetPreferenceMemory()
        _toastMessage.value = "Style preference memory reset to neutral."
    }

    fun exportCurrentStudioBundleJson() {
        val res = _studioState.value.result ?: return
        if (res.scanIqResult?.canDirectCopyExport == false) {
            openScanIqPopup()
            _toastMessage.value = "Review or Fix/Self-Verify ScanIQ flags before exporting."
            return
        }
        val jsonPayload = res.exportBundleJson.ifBlank {
            val scan = res.scanIqResult ?: ScanIqEngine.verify(
                rawScript = _studioState.value.scriptText,
                draftTitles = res.titles,
                draftDescription = res.description,
                draftHashtags = res.hashtags,
                draftKeywords = res.keywords,
                contextV1 = res.contextV1,
                draftHooks = res.hookIqOpeningHooks,
                draftShortsScript = res.cutIqShortsBeats,
                draftPoll = res.communityPoll,
                tasteCacheStore = null,
                actionTaken = "EXPORT_BUNDLE"
            )
            CoreEngine.buildExportBundleJson(
                contextV1 = res.contextV1,
                titles = res.titles,
                description = res.description,
                hashtags = res.hashtags,
                keywords = res.keywords,
                keywordGroups = res.keywordCategoryGroups,
                hooks = res.hookIqOpeningHooks,
                cuts = res.cutIqShortsBeats,
                communityPoll = res.communityPoll,
                scanIq = scan,
                trendsUrl = res.trendsUrl,
                trendsWorldwideUrl = res.trendsWorldwideUrl
            )
        }
        viewModelScope.launch {
            val stamp = java.text.SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", java.util.Locale.US)
                .format(java.util.Date())
            MediaExportUtils.exportJsonToDownloadsAndShare(
                context = appContext,
                fileName = "skripzo-bundle-$stamp.json",
                jsonContent = jsonPayload,
                shareTitle = "Export SKRIPZO Core Engine JSON Bundle"
            ).onSuccess { saved ->
                _toastMessage.value = "Exported JSON bundle: $saved"
            }.onFailure { err ->
                _errorBanner.value = err.localizedMessage ?: "Failed to export JSON bundle."
            }
        }
    }

    fun recordPreferenceAction(
        action: PreferenceAction,
        angle: StyleAngle? = null
    ) {
        val current = _studioState.value.result ?: return
        val resolvedAngle = angle ?: when (action) {
            PreferenceAction.EDIT_COPY_TITLE,
            PreferenceAction.COPY_TITLE -> StyleAngle.SEARCH_FOCUSED
            PreferenceAction.OPEN_TRENDS -> StyleAngle.CURIOSITY_GAP
            PreferenceAction.SKIP_REGEN -> StyleAngle.MISTAKE_CONTRAST
            PreferenceAction.COPY_DESC,
            PreferenceAction.SAVE_DRAFT -> StyleAngle.BENEFIT_HOWTO
        }
        val topic = current.contextV1.topic.ifBlank { current.titles.firstOrNull().orEmpty() }
        tasteCacheStore.recordPreferenceSignal(
            action = action,
            angle = resolvedAngle,
            topic = topic
        )
    }

    fun dismissScanIqPopup() {
        _studioState.update { it.copy(activeScanIqPopupResult = null) }
    }

    fun openScanIqPopup() {
        val scanResult = _studioState.value.result?.scanIqResult ?: return
        _studioState.update { it.copy(activeScanIqPopupResult = scanResult) }
    }

    fun handleScanIqPopupAction(action: ScanIqPopupAction) {
        val state = _studioState.value
        val res = state.result ?: run {
            dismissScanIqPopup()
            return
        }
        when (action) {
            ScanIqPopupAction.FIX_NOW,
            ScanIqPopupAction.APPLY_ALL_FIXES -> {
                val isApplyAll = action == ScanIqPopupAction.APPLY_ALL_FIXES
                val (fixedScript, fixedScan) = ScanIqEngine.applyFixNow(
                    rawScript = state.scriptText,
                    draftTitles = res.titles,
                    draftDescription = res.description,
                    draftHashtags = res.hashtags,
                    draftKeywords = res.keywords,
                    contextV1 = res.contextV1,
                    draftHooks = res.hookIqOpeningHooks,
                    draftShortsScript = res.cutIqShortsBeats,
                    draftPoll = res.communityPoll,
                    tasteCacheStore = tasteCacheStore,
                    applyAll = isApplyAll
                )
                _studioState.update {
                    it.copy(
                        scriptText = fixedScript,
                        activeScanIqPopupResult = null,
                        scanIqAuditLogs = tasteCacheStore.readScanIqAuditLogs()
                    )
                }
                _toastMessage.value = if (isApplyAll) {
                    "Applied all ScanIQ fixes. Regenerating safe SEO pack..."
                } else {
                    "ScanIQ cleaned risky terms. Regenerating safe SEO pack..."
                }
                if (fixedScript.trim().length >= 10) {
                    generateAssets(
                        actionLabel = if (isApplyAll) "ScanIQ Apply All Fixes" else "ScanIQ Fix Now",
                        bypassCooldownAndCache = true
                    )
                } else {
                    val safe = fixedScan.publicSeoSafeBundle
                    val cleanHooks = res.hookIqOpeningHooks.map { ScanIqEngine.sanitizeAllRiskyTokens(it) }
                    val cleanBeats = res.cutIqShortsBeats.map { ScanIqEngine.sanitizeAllRiskyTokens(it) }
                    val refreshedJson = CoreEngine.buildExportBundleJson(
                        contextV1 = res.contextV1,
                        titles = safe.titles,
                        description = safe.description,
                        hashtags = safe.hashtags,
                        keywords = safe.keywords,
                        keywordGroups = res.keywordCategoryGroups,
                        hooks = cleanHooks,
                        cuts = cleanBeats,
                        communityPoll = safe.communityPoll,
                        scanIq = fixedScan,
                        trendsUrl = res.trendsUrl,
                        trendsWorldwideUrl = res.trendsWorldwideUrl
                    )
                    _studioState.update { cur ->
                        cur.copy(
                            result = res.copy(
                                titles = safe.titles,
                                description = safe.description,
                                hashtags = safe.hashtags,
                                keywords = safe.keywords,
                                hookIqOpeningHooks = cleanHooks,
                                cutIqShortsBeats = cleanBeats,
                                communityPoll = safe.communityPoll,
                                policyAlerts = ScanIqEngine.toPolicyAlerts(fixedScan.findings),
                                scanIqResult = fixedScan,
                                exportBundleJson = refreshedJson
                            )
                        )
                    }
                }
            }
            ScanIqPopupAction.SKIP -> {
                val skipped = ScanIqEngine.applySkipSelfVerify(
                    rawScript = state.scriptText,
                    draftTitles = res.titles,
                    draftDescription = res.description,
                    draftHashtags = res.hashtags,
                    draftKeywords = res.keywords,
                    contextV1 = res.contextV1,
                    draftHooks = res.hookIqOpeningHooks,
                    draftShortsScript = res.cutIqShortsBeats,
                    draftPoll = res.communityPoll,
                    tasteCacheStore = tasteCacheStore
                )
                val safe = skipped.publicSeoSafeBundle
                val nextTitles = if (skipped.hardBlocked) safe.titles else res.titles
                val nextDesc = if (skipped.hardBlocked) safe.description else res.description
                val nextTags = if (skipped.hardBlocked) safe.hashtags else res.hashtags
                val nextKeys = if (skipped.hardBlocked) safe.keywords else res.keywords
                val nextPoll = if (skipped.hardBlocked) safe.communityPoll else res.communityPoll
                val refreshedJson = CoreEngine.buildExportBundleJson(
                    contextV1 = res.contextV1,
                    titles = nextTitles,
                    description = nextDesc,
                    hashtags = nextTags,
                    keywords = nextKeys,
                    keywordGroups = res.keywordCategoryGroups,
                    hooks = res.hookIqOpeningHooks,
                    cuts = res.cutIqShortsBeats,
                    communityPoll = nextPoll,
                    scanIq = skipped,
                    trendsUrl = res.trendsUrl,
                    trendsWorldwideUrl = res.trendsWorldwideUrl
                )
                val updated = res.copy(
                    titles = nextTitles,
                    description = nextDesc,
                    hashtags = nextTags,
                    keywords = nextKeys,
                    communityPoll = nextPoll,
                    policyAlerts = ScanIqEngine.toPolicyAlerts(skipped.findings),
                    scanIqResult = skipped,
                    exportBundleJson = refreshedJson
                )
                _studioState.update {
                    it.copy(
                        result = updated,
                        activeScanIqPopupResult = null,
                        scanIqAuditLogs = tasteCacheStore.readScanIqAuditLogs()
                    )
                }
                _toastMessage.value = if (skipped.hardBlocked) {
                    "Self-verified (hard-blocked terms remain excluded from public SEO)."
                } else {
                    "Self-verified and recorded in ScanIQ audit log."
                }
            }
            ScanIqPopupAction.EDIT_MANUALLY -> {
                ScanIqEngine.recordEditManuallyAudit(
                    currentResult = res.scanIqResult,
                    topic = res.contextV1.topic,
                    tasteCacheStore = tasteCacheStore
                )
                _studioState.update {
                    it.copy(
                        currentStep = StudioWizardStep.SCRIPT,
                        activeScanIqPopupResult = null,
                        scanIqAuditLogs = tasteCacheStore.readScanIqAuditLogs()
                    )
                }
                _toastMessage.value = "Edit your script manually, then re-run SEO generation."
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
        _studioState.update {
            it.copy(
                result = updated,
                editedTitleIndices = it.editedTitleIndices + index
            )
        }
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

    fun addHashtag(rawTag: String) {
        val cleaned = rawTag.trim().replace(Regex("""\s+"""), "").replace(Regex("""[^#a-zA-Z0-9_\u0900-\u097F]"""), "")
        if (cleaned.isBlank() || cleaned == "#") return
        val normalized = if (cleaned.startsWith("#")) cleaned else "#$cleaned"
        val current = _studioState.value.result ?: return
        if (current.hashtags.any { it.equals(normalized, ignoreCase = true) }) {
            _toastMessage.value = "$normalized is already added."
            return
        }
        val updated = current.copy(hashtags = current.hashtags + normalized)
        _studioState.update { it.copy(result = updated) }
        viewModelScope.launch { saveResultToLocalAndCloud(updated, _studioState.value, "Added Hashtag") }
    }

    fun updatePinnedComment(newComment: String) {
        val current = _studioState.value.result ?: return
        val updated = current.copy(pinnedComment = newComment.trim())
        _studioState.update { it.copy(result = updated) }
        viewModelScope.launch { saveResultToLocalAndCloud(updated, _studioState.value, "Edited Pinned Comment") }
    }

    fun regeneratePinnedComment() {
        if (!com.example.ui.components.SkripzoActionThrottle.tryAcquire("regen_pinned_comment", 700L)) return
        val state = _studioState.value
        val current = state.result ?: return
        val topicHint = current.contextV1.topic.trim().ifBlank {
            current.titles.firstOrNull()?.take(36)?.ifBlank { "this video" } ?: "this video"
        }
        val activeChannel = creatorChannels.value.firstOrNull { it.id == state.selectedChannelId }
        val ctaTail = activeChannel?.name?.trim()?.takeIf { it.isNotBlank() }?.let { " — $it" }.orEmpty()
        val variants = listOf(
            "Which tip on $topicHint are you trying first? Drop your thoughts below$ctaTail!",
            "Have you faced this with $topicHint too? Share your experience in the comments — I reply to everyone$ctaTail!",
            "Quick poll in the comments: what is your #1 takeaway from this $topicHint guide$ctaTail?",
            "Want a Part 2 covering advanced $topicHint hacks? Comment 'PART 2' below$ctaTail!"
        )
        val next = variants[(current.versionNumber + current.pinnedComment.length) % variants.size]
        val updated = current.copy(
            pinnedComment = next,
            versionNumber = current.versionNumber + 1
        )
        _studioState.update { it.copy(result = updated) }
        viewModelScope.launch { saveResultToLocalAndCloud(updated, state, "Regenerated Pinned Comment") }
        _toastMessage.value = "Fresh pinned comment ready."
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

    fun updateCommunityPoll(
        updatedPoll: CommunityPollDraft,
        changeSummary: String = "Updated Community Poll"
    ) {
        val state = _studioState.value
        val current = state.result ?: return
        val sanitized = updatedPoll.copy(
            question = updatedPoll.question.trim(),
            options = updatedPoll.options.map { it.trim() }.filter { it.isNotBlank() }.take(4)
        )
        val scan = ScanIqEngine.verify(
            rawScript = state.scriptText,
            draftTitles = current.titles,
            draftDescription = current.description,
            draftHashtags = current.hashtags,
            draftKeywords = current.keywords,
            contextV1 = current.contextV1,
            draftHooks = current.hookIqOpeningHooks,
            draftShortsScript = current.cutIqShortsBeats,
            draftPoll = sanitized,
            tasteCacheStore = tasteCacheStore,
            actionTaken = "POLL_EDIT_VERIFY"
        )
        val safePoll = scan.publicSeoSafeBundle.communityPoll ?: sanitized
        val refreshedJson = CoreEngine.buildExportBundleJson(
            contextV1 = current.contextV1,
            titles = current.titles,
            description = current.description,
            hashtags = current.hashtags,
            keywords = current.keywords,
            keywordGroups = current.keywordCategoryGroups,
            hooks = current.hookIqOpeningHooks,
            cuts = current.cutIqShortsBeats,
            communityPoll = safePoll,
            scanIq = scan,
            trendsUrl = current.trendsUrl,
            trendsWorldwideUrl = current.trendsWorldwideUrl
        )
        val updatedResult = current.copy(
            communityPoll = safePoll,
            scanIqResult = scan,
            policyAlerts = ScanIqEngine.toPolicyAlerts(scan.findings),
            exportBundleJson = refreshedJson,
            versionNumber = current.versionNumber + 1
        )
        _studioState.update {
            it.copy(
                result = updatedResult,
                activeScanIqPopupResult = if (scan.findings.isNotEmpty()) scan else null,
                scanIqAuditLogs = tasteCacheStore.readScanIqAuditLogs()
            )
        }
        viewModelScope.launch { saveResultToLocalAndCloud(updatedResult, _studioState.value, changeSummary) }
    }

    fun regenerateCommunityPoll(preferYesNo: Boolean? = null) {
        if (!com.example.ui.components.SkripzoActionThrottle.tryAcquire("regen_community_poll", 700L)) return
        val state = _studioState.value
        val current = state.result ?: return
        val existing = current.communityPoll
        val seed = (current.versionNumber + (existing?.question?.hashCode() ?: 0) + 1)
        val baseContext = if (current.contextV1.cleanScript.isNotBlank()) {
            current.contextV1
        } else {
            val quarantine = CoreEngine.noiseQuarantine(state.scriptText)
            val analysis = CoreEngine.fourStageAnalyzer(
                chunks = listOf(quarantine.cleanScript.ifBlank { state.scriptText }),
                regionalLockIN = state.regionalLockIN,
                outputLanguage = state.outputLanguage
            )
            current.contextV1.copy(
                sourceMeta = quarantine.sourceMeta,
                cleanScript = quarantine.cleanScript.ifBlank { state.scriptText },
                language = state.outputLanguage,
                languageLocked = state.languageLocked,
                topic = analysis.topic,
                problem = analysis.problem,
                benefit = analysis.benefit,
                hiddenCatch = analysis.hiddenCatch,
                toneSegments = analysis.toneSegments,
                feelingArc = analysis.feelingArc,
                psychologyScores = analysis.psychologyScores,
                regionalContextTerms = analysis.regionalContextTerms
            )
        }
        val freshPoll = CoreEngine.generateCommunityPoll(
            contextV1 = baseContext,
            platform = state.selectedPlatform,
            preferYesNo = preferYesNo,
            includeOtherSlot = existing?.includeOtherReplySlot ?: true,
            variantSeed = seed
        )
        updateCommunityPoll(freshPoll, changeSummary = "Regenerated Community Poll")
        _toastMessage.value = if (freshPoll.pollType == "yes_no") {
            "Switched to Yes / No Community Poll."
        } else {
            "Generated ${freshPoll.options.size}-option Community Poll."
        }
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
        if (state.isChatProcessing) return
        val prompt = (customPrompt ?: state.chatPrompt).trim()
        if (prompt.isBlank()) return
        if (!com.example.ui.components.SkripzoActionThrottle.tryAcquire("refine_chat_send", 700L)) return

        val profile = _userProfile.value ?: return
        val engine = currentSelectedEngine()
        if (!engine.enabled) {
            _errorBanner.value = "${engine.displayName} is currently disabled by Admin."
            return
        }
        val (allowedToday, limitMsg) = com.example.core.SkripzoDailyModelUsageTracker.checkAllowed(
            context = appContext,
            uid = profile.userId.ifBlank { profile.id },
            engineId = engine.id,
            displayName = engine.displayName,
            isSubscribed = isAdFreeUser.value
        )
        if (!allowedToday && limitMsg != null) {
            _errorBanner.value = limitMsg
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
                    EditTarget.POLL -> currentResult.communityPoll?.toFormattedCopyText().orEmpty()
                    EditTarget.COMMENT -> currentResult.pinnedComment
                    EditTarget.SCRIPT -> state.scriptText
                }

                val historyPairs = state.chatMessages.takeLast(6).map { m ->
                    (if (m.fromUser) "Creator" else engine.displayName) to m.text
                }

                val editRes = kotlinx.coroutines.withTimeoutOrNull(15_000L) {
                    aiRepository.editTextAssetWithChat(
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
                        conversationHistory = historyPairs,
                        apiProvidersConfig = apiProvidersConfig.value
                    )
                } ?: Result.failure(java.util.concurrent.TimeoutException("Request timed out (15s). Please check your connection and tap Retry."))

                editRes.onSuccess { resp ->
                    if (resp.applyKind != "none") {
                        com.example.core.SkripzoDailyModelUsageTracker.incrementUsedToday(
                            context = appContext,
                            uid = profile.userId.ifBlank { profile.id },
                            engineId = engine.id
                        )
                    }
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
                    updatedScript = revised.take(com.example.core.OnDeviceVideoTranscriber.MAX_SCRIPT_CHARS)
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
            msg.applyKind == "replace_poll" -> {
                val pollType = msg.proposedItems.getOrNull(0)?.takeIf { it == "yes_no" || it == "choice" } ?: "choice"
                val question = msg.proposedItems.getOrNull(1).orEmpty().trim()
                val includeOther = msg.proposedItems.getOrNull(2)?.toBooleanStrictOrNull() ?: true
                val otherLabel = msg.proposedItems.getOrNull(3).orEmpty().ifBlank { "Other (Reply below in comments)" }
                val options = msg.proposedItems.drop(4).filter { it.isNotBlank() }.take(4)
                val poll = CommunityPollDraft(
                    question = question.ifBlank { currentResult.communityPoll?.question.orEmpty() },
                    pollType = pollType,
                    options = options.ifEmpty { currentResult.communityPoll?.options.orEmpty() },
                    includeOtherReplySlot = includeOther,
                    otherReplySlotLabel = otherLabel,
                    language = currentResult.outputLanguage
                )
                updatedResult = currentResult.copy(
                    communityPoll = poll,
                    versionNumber = currentResult.versionNumber + 1
                )
                resultChanged = true
                appliedLabel = "Community Poll"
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
                    EditTarget.POLL -> {
                        val existingPoll = currentResult.communityPoll ?: CommunityPollDraft()
                        currentResult.copy(
                            communityPoll = existingPoll.copy(
                                question = msg.proposedItems.firstOrNull()?.takeIf { it.isNotBlank() } ?: existingPoll.question
                            ),
                            versionNumber = currentResult.versionNumber + 1
                        )
                    }
                    EditTarget.COMMENT -> currentResult.copy(
                        pinnedComment = msg.proposedItems.firstOrNull()?.takeIf { it.isNotBlank() } ?: currentResult.pinnedComment,
                        versionNumber = currentResult.versionNumber + 1
                    )
                    EditTarget.SCRIPT -> {
                        val revised = msg.proposedItems.firstOrNull().orEmpty().trim()
                        if (revised.isNotBlank()) {
                            updatedScript = revised.take(com.example.core.OnDeviceVideoTranscriber.MAX_SCRIPT_CHARS)
                        }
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
    fun saveCurrentStudioToProjects(
        customTitle: String? = null,
        onSaved: (() -> Unit)? = null
    ) {
        val current = _studioState.value.result ?: return
        if (!isSavingProjectGuard.compareAndSet(false, true)) return
        if (!com.example.ui.components.SkripzoActionThrottle.tryAcquire("save_project_vm", 1200L)) {
            isSavingProjectGuard.set(false)
            return
        }
        val snapshot = _studioState.value
        recordPreferenceAction(PreferenceAction.SAVE_DRAFT)
        viewModelScope.launch {
            try {
                saveResultToLocalAndCloud(current, snapshot, "Saved manually from Studio", customTitle = customTitle)
                _toastMessage.value = if (onSaved != null) {
                    "Project saved!"
                } else if (!customTitle.isNullOrBlank()) {
                    "Saved \"$customTitle\" to Projects."
                } else {
                    "SEO pack saved to Projects Workspace."
                }
                onSaved?.invoke()
            } catch (e: Exception) {
                _errorBanner.value = e.localizedMessage ?: "Could not save project. Please retry."
            } finally {
                isSavingProjectGuard.set(false)
            }
        }
    }

    fun exportProjectPack(project: ProjectEntity) {
        val titles = parseStringList(project.titlesJson)
        val hashtags = parseStringList(project.hashtagsJson)
        val keywords = parseStringList(project.keywordsJson)
        val formattedPack = buildString {
            appendLine("=== SKRIPZO Video SEO Pack (A minesaf.in Studio) ===")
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
                putExtra(android.content.Intent.EXTRA_SUBJECT, "SKRIPZO SEO Pack: ${project.projectTitle}")
                putExtra(android.content.Intent.EXTRA_TEXT, formattedPack)
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = android.content.Intent.createChooser(shareIntent, "Export SKRIPZO SEO Pack").apply {
                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(chooser)
        }
        _toastMessage.value = "Exporting SEO pack for \"${project.projectTitle.take(28)}\""
    }

    private suspend fun saveResultToLocalAndCloud(
        result: StudioGenerationResult,
        studio: StudioUiState,
        changeSummary: String,
        customTitle: String? = null
    ) {
        val now = System.currentTimeMillis()
        val existing = localDb.projectDao().getById(result.projectId)
        val projectTitle = customTitle?.trim()?.takeIf { it.isNotBlank() }?.take(120)
            ?: result.titles.firstOrNull()?.take(120)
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
        val platform = PlatformPreset.fromLabel(project.platform)
        val loadedTitles = parseStringList(project.titlesJson)
        val loadedDesc = project.descriptionText
        val loadedHashtags = parseStringList(project.hashtagsJson)
        val loadedKeywords = parseStringList(project.keywordsJson)
        val restoredPoll = if (project.scriptText.isNotBlank()) {
            val quarantine = CoreEngine.noiseQuarantine(project.scriptText)
            val clean = quarantine.cleanScript.ifBlank { project.scriptText }
            val analysis = CoreEngine.fourStageAnalyzer(
                chunks = listOf(clean),
                regionalLockIN = _studioState.value.regionalLockIN,
                outputLanguage = project.outputLanguage
            )
            val ctx = com.example.data.model.CoreContextV1(
                sourceMeta = quarantine.sourceMeta,
                cleanScript = clean,
                language = project.outputLanguage,
                languageLocked = true,
                topic = analysis.topic,
                problem = analysis.problem,
                benefit = analysis.benefit,
                hiddenCatch = analysis.hiddenCatch,
                toneSegments = analysis.toneSegments,
                feelingArc = analysis.feelingArc,
                psychologyScores = analysis.psychologyScores,
                regionalContextTerms = analysis.regionalContextTerms
            )
            CoreEngine.generateCommunityPoll(ctx, platform, quarantine = quarantine)
        } else null
        val defaultTarget = when {
            loadedTitles.isNotEmpty() -> EditTarget.TITLE
            loadedDesc.isNotBlank() -> EditTarget.DESCRIPTION
            loadedHashtags.isNotEmpty() -> EditTarget.HASHTAGS
            loadedKeywords.isNotEmpty() -> EditTarget.KEYWORDS
            restoredPoll != null -> EditTarget.POLL
            else -> EditTarget.TITLE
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
                        text = "Loaded '${project.projectTitle}'. Switch tabs above or tap a quick action below to refine Title, Desc, # Tags, Keys, Poll, or Script."
                    )
                ),
                result = StudioGenerationResult(
                    projectId = project.id,
                    titles = loadedTitles,
                    favoriteTitleIndex = project.favoriteTitleIndex,
                    description = loadedDesc,
                    hashtags = loadedHashtags,
                    keywords = loadedKeywords,
                    communityPoll = restoredPoll,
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

    fun rollbackProjectToVersion(
        project: ProjectEntity,
        version: ProjectVersionEntity
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val nextVersionNum = maxOf(project.versionNumber + 1, version.versionNumber + 1)
            val restoredProject = project.copy(
                titlesJson = version.titlesJson.ifBlank { project.titlesJson },
                descriptionText = version.descriptionText,
                hashtagsJson = version.hashtagsJson.ifBlank { project.hashtagsJson },
                keywordsJson = version.keywordsJson.ifBlank { project.keywordsJson },
                thumbnailPath = version.thumbnailPath ?: project.thumbnailPath,
                versionNumber = nextVersionNum,
                updatedAtMillis = now
            )
            localDb.projectDao().upsertProject(restoredProject)
            localDb.projectDao().insertVersion(
                ProjectVersionEntity(
                    projectId = project.id,
                    ownerUid = currentUserId,
                    versionNumber = nextVersionNum,
                    changeSummary = "Rolled back to v${version.versionNumber}",
                    titlesJson = restoredProject.titlesJson,
                    descriptionText = restoredProject.descriptionText,
                    hashtagsJson = restoredProject.hashtagsJson,
                    keywordsJson = restoredProject.keywordsJson,
                    thumbnailPath = restoredProject.thumbnailPath,
                    createdAtMillis = now
                )
            )
            if (userPreferences.value.cloudSyncEnabled) {
                uploadEntityToCloud(restoredProject)
            }
            if (_studioState.value.result?.projectId == project.id) {
                openProjectInStudio(restoredProject)
            }
            _toastMessage.value = "Rolled back '${project.projectTitle.take(26)}' to v${version.versionNumber} (now v$nextVersionNum)."
        }
    }

    fun hasSavedDraft(): Boolean {
        val st = _studioState.value
        return st.scriptText.trim().length >= 5 || st.result != null
    }

    fun getLastDraftSummary(): String {
        val st = _studioState.value
        val activeTitle = st.result?.titles?.firstOrNull()?.take(42)
        if (!activeTitle.isNullOrBlank()) return activeTitle
        val scriptPreview = st.scriptText.trim().replace("\n", " ").take(42)
        return if (scriptPreview.isNotBlank()) scriptPreview else "No active draft yet"
    }

    fun prepareCreateForModule(engineId: String? = null, openSetupIfReady: Boolean = false) {
        if (!engineId.isNullOrBlank()) {
            selectEngine(engineId)
        }
        val current = _studioState.value
        val targetStep = if (openSetupIfReady && current.scriptText.trim().length >= 10) {
            StudioWizardStep.PLATFORM_ENGINE
        } else {
            StudioWizardStep.SCRIPT
        }
        _studioState.update {
            it.copy(
                currentStep = targetStep,
                highestUnlockedStep = maxOfStep(it.highestUnlockedStep, targetStep)
            )
        }
    }

    private fun maxOfStep(a: StudioWizardStep, b: StudioWizardStep): StudioWizardStep {
        return if (a.stepIndex >= b.stepIndex) a else b
    }

    // --- Offline-First Script Notes CRUD & Teleprompter / Create Handoffs ---
    fun upsertScriptNote(note: ScriptNoteEntity) {
        viewModelScope.launch {
            localDb.scriptNoteDao().upsertNote(
                note.copy(
                    ownerUid = currentUserId,
                    updatedAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun togglePinScriptNote(noteId: String, pinned: Boolean) {
        viewModelScope.launch {
            localDb.scriptNoteDao().togglePin(noteId, pinned)
        }
    }

    fun setScriptNoteArchived(noteId: String, archived: Boolean) {
        viewModelScope.launch {
            localDb.scriptNoteDao().setArchived(noteId, archived)
            _toastMessage.value = if (archived) "Moved note to Archive." else "Restored note to Active."
        }
    }

    fun duplicateScriptNote(noteId: String) {
        viewModelScope.launch {
            val copy = localDb.scriptNoteDao().duplicateNote(
                id = noteId,
                newId = "note_${UUID.randomUUID().toString().take(8)}"
            )
            if (copy != null) {
                _toastMessage.value = "Duplicated note."
            }
        }
    }

    fun deleteScriptNotePermanently(note: ScriptNoteEntity) {
        viewModelScope.launch {
            NoteAudioAndDictationManager.deleteAudioFileQuietly(note.audioMemoPath)
            localDb.scriptNoteDao().deleteNotePermanently(note.id)
            _toastMessage.value = "Note deleted permanently."
        }
    }

    fun openInTeleprompter(
        title: String,
        body: String,
        sourceId: String = "studio_draft",
        language: String = _studioState.value.outputLanguage
    ) {
        val resolvedBody = body.ifBlank { _studioState.value.scriptText }
        val resolvedTitle = title.ifBlank {
            resolvedBody.lineSequence().firstOrNull { it.isNotBlank() }?.take(44) ?: "Creator Script"
        }
        _activeTeleprompterDoc.value = TeleprompterDocument(
            id = sourceId.ifBlank { "studio_draft" },
            title = resolvedTitle,
            body = resolvedBody,
            language = language
        )
    }

    fun updateTeleprompterDocument(doc: TeleprompterDocument) {
        _activeTeleprompterDoc.value = doc
    }

    fun sendNoteTextToCreate(body: String) {
        _studioState.update {
            it.copy(
                scriptText = body.take(com.example.core.OnDeviceVideoTranscriber.MAX_SCRIPT_CHARS),
                scriptSourceType = "Script Notes",
                currentStep = StudioWizardStep.SCRIPT
            )
        }
        _toastMessage.value = "Script loaded into Create (+)."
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
                put("app", "SKRIPZO — A minesaf.in Studio (com.minesaf.in)")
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

    fun setDefaultLanguageLock(language: String) {
        viewModelScope.launch {
            preferencesRepository.setDefaultLanguageLock(language)
            _toastMessage.value = "Default language set to $language."
        }
    }

    fun setTtsSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.75f, 1.5f)
        com.example.core.SkripzoTtsManager.setSpeechRate(clamped)
        viewModelScope.launch { preferencesRepository.setTtsSpeed(clamped) }
    }

    fun setTtsMuted(muted: Boolean) {
        com.example.core.SkripzoTtsManager.setMuted(muted)
        viewModelScope.launch { preferencesRepository.setTtsMuted(muted) }
    }

    fun setReducedMotion(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setReducedMotion(enabled) }
    }

    fun submitHelpSupportTicket(
        email: String,
        mobileNumber: String,
        problem: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val result: Result<Unit> = try {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    firestoreRepository.submitHelpSupportTicket(
                        email = email,
                        mobileNumber = mobileNumber,
                        problem = problem,
                        deviceId = DeviceUtils.getConsistentDeviceId(appContext),
                        deviceName = DeviceUtils.getDeviceDisplayName()
                    )
                }.map { Unit }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
            onResult(result)
        }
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

    fun setAutoRetryExtractionsEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoRetryExtractionsEnabled(enabled) }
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
                "requiresSubscription" to e.requiresSubscription,
                "isPaid" to e.requiresSubscription,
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

    fun adminToggleEnginePaidStatus(engineId: String, requiresSubscription: Boolean) {
        val previous = _engines.value.ifEmpty { defaultAiEngines() }
        val updated = normalizeAiEngines(
            previous.map { if (it.id == engineId) it.copy(requiresSubscription = requiresSubscription, enabled = true) else it }
        )
        val targetName = updated.firstOrNull { it.id == engineId }?.displayName ?: "Module"
        applyEnginesUpdate(updated)
        viewModelScope.launch {
            firestoreRepository.adminSaveAppConfig("models", mapOf("engines" to serializeEnginesPayload(updated)))
                .onSuccess {
                    _toastMessage.value = "$targetName set to ${if (requiresSubscription) "Paid (Subscription Required)" else "Free for All Users"} live!"
                }
                .onFailure { err ->
                    applyEnginesUpdate(previous)
                    _errorBanner.value = err.localizedMessage ?: "Failed to update $targetName access."
                }
        }
    }

    fun adminApplyEngineAccessPreset(preset: String) {
        val previous = _engines.value.ifEmpty { defaultAiEngines() }
        val updated = normalizeAiEngines(
            previous.map { engine ->
                val requiresSub = when (preset.lowercase()) {
                    "all_free" -> false
                    "all_paid" -> true
                    "1_free_3_paid" -> engine.id != "msr_hook"
                    else -> engine.id == "msr_seo" || engine.id == "msr_verify" // default_2_free_2_paid
                }
                engine.copy(enabled = true, requiresSubscription = requiresSub)
            }
        )
        val presetLabel = when (preset.lowercase()) {
            "all_free" -> "All 4 Modules Set to Free"
            "all_paid" -> "All 4 Modules Set to Paid (Subscription Required)"
            "1_free_3_paid" -> "1 Free (HookIQ) + 3 Paid Applied"
            else -> "Default 2 Free (HookIQ & CutIQ) + 2 Paid (RankIQ & ScanIQ) Applied"
        }
        applyEnginesUpdate(updated)
        viewModelScope.launch {
            firestoreRepository.adminSaveAppConfig("models", mapOf("engines" to serializeEnginesPayload(updated)))
                .onSuccess {
                    _toastMessage.value = "$presetLabel live across Studio!"
                }
                .onFailure { err ->
                    applyEnginesUpdate(previous)
                    _errorBanner.value = err.localizedMessage ?: "Failed to apply module preset."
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
                    _toastMessage.value = if (enabled) "All 4 AI modules enabled live!" else "All 4 AI modules disabled live."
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
                    _toastMessage.value = "AI module settings saved live across app!"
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
