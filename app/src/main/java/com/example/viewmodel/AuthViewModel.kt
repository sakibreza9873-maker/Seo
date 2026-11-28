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
import com.example.data.model.DeviceLockInfo
import com.example.data.model.SupportConfig
import com.example.data.model.UserProfile
import com.example.data.remote.MinesafFirestoreRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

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
    data object CheckingDeviceAndProfile : AuthGateState
    data class NeedsProfileCompletion(val user: FirebaseUser) : AuthGateState
    data class DeviceLocked(val lockInfo: DeviceLockInfo, val supportConfig: SupportConfig) : AuthGateState
    data class AccountBlocked(val email: String, val supportConfig: SupportConfig) : AuthGateState
    data class Ready(val uid: String, val profile: UserProfile) : AuthGateState
}

class AuthViewModel(
    private val firestoreRepository: MinesafFirestoreRepository,
    private val deviceId: String,
    private val deviceName: String
) : ViewModel() {

    companion object {
        private const val TAG = "AuthViewModel"

        fun provideFactory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                val db = FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
                AuthViewModel(
                    firestoreRepository = MinesafFirestoreRepository(db),
                    deviceId = DeviceUtils.getConsistentDeviceId(appContext),
                    deviceName = DeviceUtils.getDeviceDisplayName()
                )
            }
        }
    }

    private val _gateState = MutableStateFlow<AuthGateState>(AuthGateState.Unauthenticated)
    val gateState: StateFlow<AuthGateState> = _gateState.asStateFlow()

    private val _formState = MutableStateFlow(OnboardingFormState())
    val formState: StateFlow<OnboardingFormState> = _formState.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _infoMessage = MutableStateFlow<String?>(null)
    val infoMessage: StateFlow<String?> = _infoMessage.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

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
     * Enforces 1 Physical Device = 1 Bound Email and checks whether the creator already has a profile.
     */
    fun evaluateAuthenticatedSession(user: FirebaseUser?, autoCreateIfFormFilled: Boolean = false) {
        if (user == null) {
            _gateState.value = AuthGateState.Unauthenticated
            return
        }

        viewModelScope.launch {
            _gateState.value = AuthGateState.CheckingDeviceAndProfile
            _errorMessage.value = null

            try {
                val supportConfig = runCatching {
                    firestoreRepository.observeSupportConfig().first()
                }.getOrDefault(SupportConfig())

                // 1. Check 1 Device = 1 Bound Email
                val bindingResult = firestoreRepository.getDeviceBinding(deviceId)
                val existingBinding = bindingResult.getOrNull()
                if (existingBinding != null &&
                    existingBinding.boundUid.isNotBlank() &&
                    existingBinding.boundUid != user.uid
                ) {
                    _gateState.value = AuthGateState.DeviceLocked(
                        lockInfo = DeviceLockInfo(
                            deviceId = deviceId,
                            deviceName = deviceName,
                            maskedBoundEmail = existingBinding.maskedEmail,
                            attemptedEmail = user.email.orEmpty()
                        ),
                        supportConfig = supportConfig
                    )
                    return@launch
                }

                // 2. Check existing user profile in Firestore
                val profileResult = firestoreRepository.getUserProfileOnce(user.uid)
                val existingProfile = profileResult.getOrNull()

                if (existingProfile != null) {
                    if (existingProfile.blocked) {
                        _gateState.value = AuthGateState.AccountBlocked(
                            email = existingProfile.email.ifBlank { user.email.orEmpty() },
                            supportConfig = supportConfig
                        )
                        return@launch
                    }

                    firestoreRepository.bindDeviceToCurrentUser(
                        deviceId = deviceId,
                        deviceName = deviceName,
                        email = existingProfile.email.ifBlank { user.email.orEmpty() }
                    )
                    firestoreRepository.updateActiveDeviceSession(deviceId, deviceName)
                    val withRefCode = firestoreRepository.ensureReferralCodeAssigned(
                        existingProfile.copy(activeDeviceId = deviceId, boundDeviceName = deviceName)
                    )
                    val syncedProfile = firestoreRepository.ensureMidnightCreditReset(withRefCode)
                        .getOrElse { withRefCode }

                    _gateState.value = AuthGateState.Ready(user.uid, syncedProfile)
                } else {
                    val displayParts = user.displayName.orEmpty().trim().split(" ", limit = 2)
                    val currentForm = _formState.value
                    val resolvedFirst = currentForm.firstName.ifBlank { displayParts.getOrElse(0) { "" } }
                    val resolvedLast = currentForm.lastName.ifBlank { displayParts.getOrElse(1) { "" } }
                    val suggestedHandle = currentForm.uniqueUserId.ifBlank {
                        val base = user.email.orEmpty().substringBefore("@").replace(Regex("[^a-zA-Z0-9._]"), "")
                        if (base.isNotBlank()) "@$base" else ""
                    }

                    _formState.value = currentForm.copy(
                        firstName = resolvedFirst,
                        lastName = resolvedLast,
                        uniqueUserId = suggestedHandle,
                        emailPreview = user.email.orEmpty()
                    )

                    if (autoCreateIfFormFilled && resolvedFirst.isNotBlank() && suggestedHandle.length >= 2) {
                        completeAccountCreation(user)
                    } else {
                        _gateState.value = AuthGateState.NeedsProfileCompletion(user)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to verify session", e)
                _errorMessage.value = e.localizedMessage ?: "Failed to verify creator session."
                _gateState.value = AuthGateState.Unauthenticated
            }
        }
    }

    fun completeAccountCreation(user: FirebaseUser? = Firebase.auth.currentUser) {
        if (user == null) {
            _errorMessage.value = "Please sign in with your Google email first."
            return
        }
        val form = _formState.value
        val first = form.firstName.trim()
        val last = form.lastName.trim()
        val age = form.ageText.trim().toIntOrNull() ?: 18
        val uniqueId = form.uniqueUserId.trim()
        val ytHandle = form.youtubeHandle.trim()
        val refCode = DeviceUtils.normalizeReferralCode(form.referralCode)

        if (first.isBlank()) {
            _errorMessage.value = "Please enter your First Name."
            return
        }
        if (age < 13 || age > 120) {
            _errorMessage.value = "Please enter a valid Age (13–120)."
            return
        }
        if (uniqueId.length < 2) {
            _errorMessage.value = "Unique User ID must be at least 2 characters."
            return
        }
        if (refCode.isNotBlank() && !DeviceUtils.isValidReferralCodeFormat(refCode)) {
            _errorMessage.value = "Referral code should look like msr9826 (or leave blank)."
            return
        }

        viewModelScope.launch {
            _isSubmitting.value = true
            _errorMessage.value = null
            try {
                val existing = firestoreRepository.getUserProfileOnce(user.uid).getOrNull()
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

    fun submitDeviceUnbindRequest(problemDescription: String) {
        val currentLock = (_gateState.value as? AuthGateState.DeviceLocked)?.lockInfo ?: return
        if (problemDescription.trim().length < 5) {
            _errorMessage.value = "Please briefly describe why you need this device unbound."
            return
        }
        viewModelScope.launch {
            _isSubmitting.value = true
            _errorMessage.value = null
            try {
                val res = firestoreRepository.submitUnbindRequest(
                    deviceId = currentLock.deviceId,
                    deviceName = currentLock.deviceName,
                    attemptedEmail = currentLock.attemptedEmail,
                    problemDescription = problemDescription.trim()
                )
                res.onSuccess {
                    _infoMessage.value = "Unbind request sent to Minesaf AI Admin Panel. You can also tap Visit Support."
                }.onFailure { err ->
                    _errorMessage.value = err.localizedMessage ?: "Failed to submit unbind request."
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isSubmitting.value = false
            }
        }
    }

    fun onSignedOut() {
        _gateState.value = AuthGateState.Unauthenticated
        _errorMessage.value = null
        _infoMessage.value = null
    }
}
