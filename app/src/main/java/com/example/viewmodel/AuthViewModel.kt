package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.DeviceUtils
import com.example.data.local.CachedSessionStore
import com.example.data.model.SupportConfig
import com.example.data.model.UserProfile
import com.example.data.remote.MinesafFirestoreRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class OnboardingFormState(
    val firstName: String = "",
    val lastName: String = "",
    val ageText: String = "20",
    val uniqueUserId: String = "",
    val youtubeHandle: String = "",
    val referralCode: String = "",
    val emailPreview: String = ""
)

sealed interface AuthGateState {
    data object Unauthenticated : AuthGateState
    data object CheckingProfile : AuthGateState
    data class NeedsProfileCompletion(val user: FirebaseUser) : AuthGateState
    data class AccountBlocked(
        val email: String,
        val supportConfig: SupportConfig,
        val reason: String = ""
    ) : AuthGateState
    data class Ready(val uid: String, val profile: UserProfile) : AuthGateState
}

class AuthViewModel(
    private val firestoreRepository: MinesafFirestoreRepository,
    private val sessionStore: CachedSessionStore,
    private val deviceId: String,
    private val deviceName: String
) : ViewModel() {

    companion object {
        private const val TAG = "AuthViewModel"

        fun provideFactory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                val db = runCatching {
                    FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
                }.getOrElse {
                    FirebaseFirestore.getInstance()
                }
                AuthViewModel(
                    firestoreRepository = MinesafFirestoreRepository(db),
                    sessionStore = CachedSessionStore(appContext),
                    deviceId = DeviceUtils.getConsistentDeviceId(appContext),
                    deviceName = DeviceUtils.getDeviceDisplayName()
                )
            }
        }
    }

    private val _gateState: MutableStateFlow<AuthGateState>
    val gateState: StateFlow<AuthGateState>

    private val _formState = MutableStateFlow(OnboardingFormState())
    val formState: StateFlow<OnboardingFormState> = _formState.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _infoMessage = MutableStateFlow<String?>(null)
    val infoMessage: StateFlow<String?> = _infoMessage.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private var inFlightUid: String? = null
    private var verifiedUidThisProcess: String? = null

    init {
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        val cachedProfile = if (currentUser != null) {
            sessionStore.loadVerifiedProfile(currentUser.uid, deviceId)
        } else {
            null
        }

        // Instant Launch: open directly into Studio when Firebase session & cached profile exist
        val initialState: AuthGateState = when {
            currentUser != null && cachedProfile != null -> {
                AuthGateState.Ready(currentUser.uid, cachedProfile)
            }
            currentUser != null -> {
                // Returning logged-in Firebase user without local cache yet: instant Studio entry
                // while silent background sync refreshes profile & membership.
                AuthGateState.Ready(
                    uid = currentUser.uid,
                    profile = UserProfile(
                        id = currentUser.uid,
                        userId = currentUser.uid,
                        firstName = currentUser.displayName.orEmpty().substringBefore(" "),
                        lastName = currentUser.displayName.orEmpty().substringAfter(" ", ""),
                        email = currentUser.email.orEmpty(),
                        activeDeviceId = deviceId,
                        boundDeviceName = deviceName
                    )
                )
            }
            else -> AuthGateState.Unauthenticated
        }

        _gateState = MutableStateFlow(initialState)
        gateState = _gateState.asStateFlow()

        // Silently sync Firestore membership & account config in the background without blocking launch
        if (currentUser != null) {
            evaluateAuthenticatedSession(
                user = currentUser,
                autoCreateIfFormFilled = false,
                silentBackground = true
            )
        }
    }

    fun updateForm(transform: (OnboardingFormState) -> OnboardingFormState) {
        _formState.update(transform)
    }

    fun clearMessages() {
        _errorMessage.value = null
        _infoMessage.value = null
    }

    fun setError(message: String) {
        _errorMessage.value = message
    }

    /**
     * Syncs the creator's Firestore account profile, membership plan, referral code, and
     * midnight daily reset without blocking launch or rejecting users via Device Binding.
     */
    fun evaluateAuthenticatedSession(
        user: FirebaseUser?,
        autoCreateIfFormFilled: Boolean = false,
        silentBackground: Boolean = false
    ) {
        if (user == null) {
            inFlightUid = null
            verifiedUidThisProcess = null
            sessionStore.clear()
            _gateState.value = AuthGateState.Unauthenticated
            return
        }

        // Deduplicate: do not re-trigger sync if already verified or in flight for this UID
        if (inFlightUid == user.uid) return
        if (verifiedUidThisProcess == user.uid && _gateState.value is AuthGateState.Ready) return

        val cachedForUser = sessionStore.loadVerifiedProfile(user.uid, deviceId)
        val alreadyInStudio = (_gateState.value is AuthGateState.Ready &&
            (_gateState.value as AuthGateState.Ready).uid == user.uid) || cachedForUser != null

        if (cachedForUser != null && _gateState.value !is AuthGateState.Ready) {
            _gateState.value = AuthGateState.Ready(user.uid, cachedForUser)
        }

        inFlightUid = user.uid

        viewModelScope.launch {
            if (!silentBackground && !alreadyInStudio) {
                _gateState.value = AuthGateState.CheckingProfile
            }
            _errorMessage.value = null

            try {
                val supportConfig = runCatching {
                    withContext(Dispatchers.IO) {
                        firestoreRepository.observeSupportConfig().first()
                    }
                }.getOrDefault(SupportConfig())

                // Check permanent/active blocked_users registry (covers hard-deleted + email-blocked users)
                val (isRegistryBlocked, registryReason) = withContext(Dispatchers.IO) {
                    firestoreRepository.checkAccountBlockedByUidOrEmail(user.uid, user.email.orEmpty())
                }
                if (isRegistryBlocked) {
                    sessionStore.clear()
                    verifiedUidThisProcess = null
                    _gateState.value = AuthGateState.AccountBlocked(
                        email = user.email.orEmpty(),
                        supportConfig = supportConfig,
                        reason = registryReason
                    )
                    return@launch
                }

                // Check existing user profile in Firestore (no blocking Device Binding scan)
                val profileResult = withContext(Dispatchers.IO) {
                    firestoreRepository.getUserProfileOnce(user.uid)
                }
                val existingProfile = profileResult.getOrNull()

                if (existingProfile != null) {
                    if (existingProfile.isAccountBlocked()) {
                        sessionStore.clear()
                        verifiedUidThisProcess = null
                        _gateState.value = AuthGateState.AccountBlocked(
                            email = existingProfile.email.ifBlank { user.email.orEmpty() },
                            supportConfig = supportConfig,
                            reason = existingProfile.blockReason
                        )
                        return@launch
                    }

                    val syncedProfile = withContext(Dispatchers.IO) {
                        val withRefCode = firestoreRepository.ensureReferralCodeAssigned(existingProfile)
                        firestoreRepository.ensureMidnightCreditReset(withRefCode)
                            .getOrElse { withRefCode }
                    }

                    sessionStore.saveVerifiedSession(user.uid, deviceId, syncedProfile)
                    verifiedUidThisProcess = user.uid
                    _gateState.value = AuthGateState.Ready(user.uid, syncedProfile)
                } else if (profileResult.isFailure && (silentBackground || alreadyInStudio)) {
                    // Offline / transient network error on cached session: stay smoothly in Studio
                    Log.w(TAG, "Background session verification skipped due to network error; keeping cached Studio session.")
                } else {
                    val displayParts = user.displayName.orEmpty().trim().split(" ", limit = 2)
                    val currentForm = _formState.value
                    val emailLocalPart = user.email.orEmpty()
                        .substringBefore("@")
                        .replace(Regex("[^a-zA-Z0-9 ]"), " ")
                        .trim()
                        .split(" ")
                        .firstOrNull()
                        .orEmpty()
                    val resolvedFirst = currentForm.firstName.trim()
                        .ifBlank { displayParts.getOrElse(0) { "" }.trim() }
                        .ifBlank { emailLocalPart.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() } }
                        .ifBlank { "Creator" }
                    val resolvedLast = currentForm.lastName.trim()
                        .ifBlank { displayParts.getOrElse(1) { "" }.trim() }
                    val suggestedHandle = currentForm.uniqueUserId.trim().ifBlank {
                        val base = user.email.orEmpty().substringBefore("@").replace(Regex("[^a-zA-Z0-9._]"), "")
                        if (base.length >= 2) "@$base" else "@creator_${user.uid.take(6).lowercase()}"
                    }

                    _formState.value = currentForm.copy(
                        firstName = resolvedFirst,
                        lastName = resolvedLast,
                        uniqueUserId = suggestedHandle,
                        emailPreview = user.email.orEmpty()
                    )

                    completeAccountCreation(user)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to verify session", e)
                if (!silentBackground && !alreadyInStudio) {
                    _errorMessage.value = e.localizedMessage ?: "Failed to verify creator session."
                    _gateState.value = AuthGateState.Unauthenticated
                }
            } finally {
                if (inFlightUid == user.uid) {
                    inFlightUid = null
                }
            }
        }
    }

    fun completeAccountCreation(user: FirebaseUser? = Firebase.auth.currentUser) {
        if (user == null) {
            _errorMessage.value = "Please sign in with your Google email first."
            return
        }
        val displayParts = user.displayName.orEmpty().trim().split(" ", limit = 2)
        val form = _formState.value
        val first = form.firstName.trim()
            .ifBlank { displayParts.getOrElse(0) { "" }.trim() }
            .ifBlank {
                user.email.orEmpty()
                    .substringBefore("@")
                    .replace(Regex("[^a-zA-Z0-9]"), "")
                    .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }
            .ifBlank { "Creator" }
        val last = form.lastName.trim()
            .ifBlank { displayParts.getOrElse(1) { "" }.trim() }
        val age = (form.ageText.trim().toIntOrNull() ?: 20).coerceIn(16, 120)
        val uniqueId = form.uniqueUserId.trim().let { raw ->
            if (raw.length >= 2) {
                raw
            } else {
                val base = user.email.orEmpty().substringBefore("@").replace(Regex("[^a-zA-Z0-9._]"), "")
                if (base.length >= 2) "@$base" else "@creator_${user.uid.take(6).lowercase()}"
            }
        }
        val ytHandle = form.youtubeHandle.trim()
        val refCode = DeviceUtils.normalizeReferralCode(form.referralCode)

        if (refCode.isNotBlank() && !DeviceUtils.isValidReferralCodeFormat(refCode)) {
            _errorMessage.value = "Referral code should look like SKR9A4B2C (or leave blank)."
            return
        }

        viewModelScope.launch {
            _isSubmitting.value = true
            _errorMessage.value = null
            try {
                val (isRegBlocked, regReason) = firestoreRepository.checkAccountBlockedByUidOrEmail(
                    user.uid,
                    user.email.orEmpty().ifBlank { form.emailPreview }
                )
                if (isRegBlocked) {
                    sessionStore.clear()
                    _gateState.value = AuthGateState.AccountBlocked(
                        email = user.email.orEmpty().ifBlank { form.emailPreview },
                        supportConfig = SupportConfig(),
                        reason = regReason
                    )
                    return@launch
                }
                val existing = firestoreRepository.getUserProfileOnce(user.uid).getOrNull()
                if (existing != null && existing.isAccountBlocked()) {
                    sessionStore.clear()
                    _gateState.value = AuthGateState.AccountBlocked(
                        email = existing.email.ifBlank { user.email.orEmpty() },
                        supportConfig = SupportConfig(),
                        reason = existing.blockReason
                    )
                    return@launch
                }
                val isBrandNewAccount = (existing == null)
                val createResult = if (existing != null) {
                    Result.success(existing)
                } else {
                    firestoreRepository.createUserProfile(
                        firstName = first,
                        lastName = last,
                        age = age,
                        uniqueUserId = uniqueId,
                        youtubeHandle = ytHandle,
                        email = user.email.orEmpty().ifBlank { form.emailPreview },
                        deviceId = deviceId,
                        deviceName = deviceName,
                        optionalReferralCode = refCode
                    )
                }
                createResult.onSuccess { profile ->
                    if (isBrandNewAccount) {
                        val createdMs = profile.createdAt?.toDate()?.time ?: System.currentTimeMillis()
                        sessionStore.markBrandNewUserCreated(user.uid, createdMs)
                        if (profile.referredByCode.isNotBlank()) {
                            sessionStore.dismissNewUserReferralPopupPermanently(user.uid)
                        }
                    }
                    sessionStore.saveVerifiedSession(user.uid, deviceId, profile)
                    verifiedUidThisProcess = user.uid
                    _gateState.value = AuthGateState.Ready(user.uid, profile)
                }.onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Could not create creator profile."
                    _gateState.value = AuthGateState.NeedsProfileCompletion(user)
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun submitHelpSupportTicket(
        email: String,
        mobileNumber: String,
        problem: String,
        onResult: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val result = try {
                withContext(Dispatchers.IO) {
                    firestoreRepository.submitHelpSupportTicket(
                        email = email,
                        mobileNumber = mobileNumber,
                        problem = problem,
                        deviceId = deviceId,
                        deviceName = deviceName
                    )
                }.map { }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to submit help support ticket", e)
                Result.failure(e)
            }
            onResult(result)
        }
    }

    fun forceAccountBlocked(email: String, reason: String = "") {
        inFlightUid = null
        verifiedUidThisProcess = null
        sessionStore.clear()
        _gateState.value = AuthGateState.AccountBlocked(
            email = email,
            supportConfig = SupportConfig(),
            reason = reason
        )
    }

    fun onSignedOut() {
        inFlightUid = null
        verifiedUidThisProcess = null
        sessionStore.clear()
        _gateState.value = AuthGateState.Unauthenticated
        _errorMessage.value = null
        _infoMessage.value = null
    }
}
