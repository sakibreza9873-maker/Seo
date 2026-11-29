package com.example.ui.auth

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.DeviceUtils
import com.example.data.model.DeviceLockInfo
import com.example.data.model.SupportConfig
import com.example.ui.components.MinesafCard
import com.example.ui.components.MinesafGradientButton
import com.example.ui.components.MinesafIconBadge
import com.example.ui.components.minesafGlassTextFieldColors
import com.example.ui.theme.LocalMinesafDarkTheme
import com.example.ui.theme.minesafBrandGradient
import com.example.ui.theme.minesafGlassBorderBrush
import com.example.ui.theme.minesafSubtleHeaderGradient
import com.example.viewmodel.AuthGateState
import com.example.viewmodel.AuthViewModel

private enum class AuthSegment(val label: String) {
    CREATE_ACCOUNT("Create Account"),
    LOGIN("Login")
}

@Composable
fun AuthScreen(
    authViewModel: AuthViewModel,
    onSignOutRequested: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val gateState by authViewModel.gateState.collectAsStateWithLifecycle()
    val formState by authViewModel.formState.collectAsStateWithLifecycle()
    val errorMessage by authViewModel.errorMessage.collectAsStateWithLifecycle()
    val infoMessage by authViewModel.infoMessage.collectAsStateWithLifecycle()
    val isSubmitting by authViewModel.isSubmitting.collectAsStateWithLifecycle()

    var isGoogleLoading by remember { mutableStateOf(false) }
    var activeSegment by rememberSaveable { mutableStateOf(AuthSegment.CREATE_ACCOUNT) }

    val isDark = LocalMinesafDarkTheme.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        // Subtle Luminous Glass Top Wash bleeding edge-to-edge behind status bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp)
                .background(minesafSubtleHeaderGradient(isDark))
        )

                Column(
                    modifier = Modifier
                        .widthIn(max = 560.dp)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Frameless floating glass brand lockup
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.White,
                        shadowElevation = if (isDark) 4.dp else 6.dp,
                        modifier = Modifier.size(84.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_minesaf_logo_1795108928408),
                            contentDescription = "Minesaf AI Official Logo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(6.dp)
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Minesaf AI",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(999.dp)
                        ) {
                            Text(
                                text = "minesaf.in",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Create Smarter. Rank Faster.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(Modifier.height(10.dp))

                    // Lightweight borderless translucent creator value pill
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Bolt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Local SEO Engine  •  12:00 AM Sync  •  Ad-Free Plans",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                        ) {
                            Text(
                                text = errorMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }

                    if (!infoMessage.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                        ) {
                            Text(
                                text = infoMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }

                    when (val state = gateState) {
                        is AuthGateState.CheckingDeviceAndProfile -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = MaterialTheme.colorScheme.primary,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(30.dp)
                                )
                                Text(
                                    text = "Opening Minesaf AI Studio...",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        is AuthGateState.DeviceLocked -> {
                            // Device binding blocker removed; keep sign-in flow unblocked
                        }

                        is AuthGateState.AccountBlocked -> {
                            MinesafCard(
                                borderColor = MaterialTheme.colorScheme.error,
                                contentPadding = 20.dp
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    MinesafIconBadge(
                                        icon = Icons.Outlined.Shield,
                                        contentDescription = "Account Suspended",
                                        containerColor = MaterialTheme.colorScheme.errorContainer,
                                        iconTint = MaterialTheme.colorScheme.error,
                                        size = 52.dp,
                                        iconSize = 28.dp
                                    )
                                    Text(
                                        text = "Account Restricted",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Access for ${state.email} has been paused by an administrator. Contact Minesaf AI Support for assistance.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    MinesafGradientButton(
                                        text = "Visit Support Center",
                                        leadingIcon = Icons.AutoMirrored.Outlined.OpenInNew,
                                        onClick = {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(
                                                        Intent.ACTION_VIEW,
                                                        Uri.parse(state.supportConfig.supportUrl.ifBlank { "https://minesaf.in/support" })
                                                    )
                                                )
                                            }
                                        }
                                    )
                                    TextButton(onClick = onSignOutRequested) {
                                        Text("Sign Out")
                                    }
                                }
                            }
                        }

                        is AuthGateState.Unauthenticated,
                        is AuthGateState.NeedsProfileCompletion,
                        is AuthGateState.Ready -> {
                            val isFinishingSignedInProfile = state is AuthGateState.NeedsProfileCompletion
                            val currentSegment = if (isFinishingSignedInProfile) AuthSegment.CREATE_ACCOUNT else activeSegment
                            val glassInputColors = minesafGlassTextFieldColors()

                            // Open Edge-to-Edge Luminous Glass Auth Flow (no heavy outer box)
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                // Two-Way Segmented Switcher (hidden only when finishing signed-in profile)
                                if (!isFinishingSignedInProfile) {
                                    AuthSegmentedControl(
                                        selected = currentSegment,
                                        onSelect = {
                                            activeSegment = it
                                            authViewModel.clearMessages()
                                        }
                                    )
                                }

                                AnimatedContent(
                                    targetState = currentSegment,
                                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                                    label = "auth_segment_content"
                                ) { segment ->
                                    when (segment) {
                                        AuthSegment.CREATE_ACCOUNT -> {
                                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    Text(
                                                        text = if (isFinishingSignedInProfile) {
                                                            "Complete Your Creator Profile"
                                                        } else {
                                                            "Create Your Creator Account"
                                                        },
                                                        style = MaterialTheme.typography.headlineSmall,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = "On-device MSR Script-to-SEO engine — Title, Description, Keywords & Hashtags.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    OutlinedTextField(
                                                        value = formState.firstName,
                                                        onValueChange = { v -> authViewModel.updateForm { it.copy(firstName = v) } },
                                                        label = {
                                                            Text(
                                                                text = "First Name",
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        },
                                                        singleLine = true,
                                                        shape = RoundedCornerShape(14.dp),
                                                        colors = glassInputColors,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .testTag("first_name_input")
                                                    )
                                                    OutlinedTextField(
                                                        value = formState.lastName,
                                                        onValueChange = { v -> authViewModel.updateForm { it.copy(lastName = v) } },
                                                        label = {
                                                            Text(
                                                                text = "Last Name",
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        },
                                                        singleLine = true,
                                                        shape = RoundedCornerShape(14.dp),
                                                        colors = glassInputColors,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .testTag("last_name_input")
                                                    )
                                                }

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    OutlinedTextField(
                                                        value = formState.ageText,
                                                        onValueChange = { v ->
                                                            if (v.all { it.isDigit() } && v.length <= 3) {
                                                                authViewModel.updateForm { it.copy(ageText = v) }
                                                            }
                                                        },
                                                        label = {
                                                            Text(
                                                                text = "Age",
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        },
                                                        leadingIcon = {
                                                            Icon(Icons.Outlined.Cake, contentDescription = null, modifier = Modifier.size(18.dp))
                                                        },
                                                        singleLine = true,
                                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                        shape = RoundedCornerShape(14.dp),
                                                        colors = glassInputColors,
                                                        modifier = Modifier
                                                            .width(108.dp)
                                                            .testTag("age_input")
                                                    )
                                                    OutlinedTextField(
                                                        value = formState.uniqueUserId,
                                                        onValueChange = { v -> authViewModel.updateForm { it.copy(uniqueUserId = v) } },
                                                        label = {
                                                            Text(
                                                                text = "Unique User ID",
                                                                maxLines = 1,
                                                                softWrap = false,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        },
                                                        placeholder = { Text("@yourhandle", maxLines = 1) },
                                                        leadingIcon = {
                                                            Icon(Icons.Outlined.AlternateEmail, contentDescription = null, modifier = Modifier.size(18.dp))
                                                        },
                                                        singleLine = true,
                                                        shape = RoundedCornerShape(14.dp),
                                                        colors = glassInputColors,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .testTag("unique_user_id_input")
                                                    )
                                                }

                                                Text(
                                                    text = "Use your YouTube Channel Handle as your User ID if you want.",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )

                                                OutlinedTextField(
                                                    value = formState.youtubeHandle,
                                                    onValueChange = { v -> authViewModel.updateForm { it.copy(youtubeHandle = v) } },
                                                    label = {
                                                        Text(
                                                            "YouTube Channel Handle (Optional)",
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    },
                                                    placeholder = { Text("@MinesafCreator", maxLines = 1) },
                                                    leadingIcon = {
                                                        Icon(Icons.Outlined.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    },
                                                    singleLine = true,
                                                    shape = RoundedCornerShape(14.dp),
                                                    colors = glassInputColors,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("youtube_handle_input")
                                                )

                                                OutlinedTextField(
                                                    value = formState.referralCode,
                                                    onValueChange = { v ->
                                                        authViewModel.updateForm {
                                                            it.copy(referralCode = v.lowercase().filter { c -> c.isLetterOrDigit() }.take(10))
                                                        }
                                                    },
                                                    label = {
                                                        Text(
                                                            "Referral Code (Optional)",
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    },
                                                    placeholder = { Text("Optional friend referral code", maxLines = 1) },
                                                    leadingIcon = {
                                                        Icon(Icons.Outlined.CardGiftcard, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    },
                                                    singleLine = true,
                                                    shape = RoundedCornerShape(14.dp),
                                                    colors = glassInputColors,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("referral_code_input")
                                                )

                                                OutlinedTextField(
                                                    value = formState.emailPreview,
                                                    onValueChange = { v -> authViewModel.updateForm { it.copy(emailPreview = v) } },
                                                    label = {
                                                        Text(
                                                            "Email Address",
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    },
                                                    placeholder = { Text("Verified via Google Email picker", maxLines = 1) },
                                                    leadingIcon = {
                                                        Icon(Icons.Outlined.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    },
                                                    enabled = !isFinishingSignedInProfile,
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                                    shape = RoundedCornerShape(14.dp),
                                                    colors = glassInputColors,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("email_input")
                                                )

                                                Spacer(Modifier.height(2.dp))

                                                MinesafGradientButton(
                                                    text = if (isFinishingSignedInProfile) {
                                                        "Activate Creator Studio"
                                                    } else {
                                                        "Create Account"
                                                    },
                                                    leadingIcon = Icons.Outlined.PersonAdd,
                                                    isLoading = isGoogleLoading || isSubmitting,
                                                    loadingText = "Setting up your Studio...",
                                                    height = 52.dp,
                                                    onClick = {
                                                        if (isFinishingSignedInProfile) {
                                                            authViewModel.completeAccountCreation()
                                                        } else {
                                                            isGoogleLoading = true
                                                            authViewModel.clearMessages()
                                                            onGoogleSignInClicked(
                                                                context = context,
                                                                credentialManager = credentialManager,
                                                                onAuthSuccess = { user ->
                                                                    isGoogleLoading = false
                                                                    authViewModel.evaluateAuthenticatedSession(
                                                                        user = user,
                                                                        autoCreateIfFormFilled = true
                                                                    )
                                                                },
                                                                onAuthError = { msg ->
                                                                    isGoogleLoading = false
                                                                    authViewModel.setError(msg)
                                                                },
                                                                scope = scope,
                                                                onAuthCancelled = {
                                                                    isGoogleLoading = false
                                                                }
                                                            )
                                                        }
                                                    },
                                                    modifier = Modifier.testTag("create_account_button")
                                                )
                                            }
                                        }

                                        AuthSegment.LOGIN -> {
                                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    Text(
                                                        text = "Welcome Back, Creator",
                                                        style = MaterialTheme.typography.headlineSmall,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = "Sign in to manage your SEO assets, ad-free membership, and synced projects.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }

                                                OutlinedTextField(
                                                    value = formState.emailPreview,
                                                    onValueChange = { v -> authViewModel.updateForm { it.copy(emailPreview = v) } },
                                                    label = { Text("Email Address", maxLines = 1) },
                                                    placeholder = { Text("you@gmail.com (verified via Google)", maxLines = 1) },
                                                    leadingIcon = {
                                                        Icon(Icons.Outlined.Email, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    },
                                                    singleLine = true,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                                    shape = RoundedCornerShape(14.dp),
                                                    colors = glassInputColors,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("login_email_input")
                                                )

                                                MinesafGradientButton(
                                                    text = "Continue with Google",
                                                    leadingIcon = Icons.AutoMirrored.Outlined.Login,
                                                    isLoading = isGoogleLoading || isSubmitting,
                                                    loadingText = "Signing in with Google...",
                                                    height = 54.dp,
                                                    onClick = {
                                                        isGoogleLoading = true
                                                        authViewModel.clearMessages()
                                                        onGoogleSignInClicked(
                                                            context = context,
                                                            credentialManager = credentialManager,
                                                            onAuthSuccess = { user ->
                                                                isGoogleLoading = false
                                                                authViewModel.evaluateAuthenticatedSession(
                                                                    user = user,
                                                                    autoCreateIfFormFilled = false
                                                                )
                                                            },
                                                            onAuthError = { msg ->
                                                                isGoogleLoading = false
                                                                authViewModel.setError(msg)
                                                            },
                                                            scope = scope,
                                                            onAuthCancelled = {
                                                                isGoogleLoading = false
                                                            }
                                                        )
                                                    },
                                                    modifier = Modifier.testTag("google_sign_in_button")
                                                )

                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Surface(
                                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                                        shape = RoundedCornerShape(999.dp)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Outlined.Shield,
                                                                contentDescription = null,
                                                                tint = MaterialTheme.colorScheme.secondary,
                                                                modifier = Modifier.size(14.dp)
                                                            )
                                                            Spacer(Modifier.width(4.dp))
                                                            Text(
                                                                text = "Instant Cloud Sync",
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                                            )
                                                        }
                                                    }
                                                    TextButton(
                                                        onClick = {
                                                            runCatching {
                                                                context.startActivity(
                                                                    Intent(
                                                                        Intent.ACTION_VIEW,
                                                                        Uri.parse("https://accounts.google.com/signin/recovery")
                                                                    )
                                                                )
                                                            }
                                                        },
                                                        modifier = Modifier.testTag("forgot_password_link")
                                                    ) {
                                                        Text(
                                                            text = "Account Recovery?",
                                                            style = MaterialTheme.typography.labelMedium,
                                                            color = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (isFinishingSignedInProfile) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))
                                    TextButton(
                                        onClick = onSignOutRequested,
                                        modifier = Modifier.align(Alignment.CenterHorizontally)
                                    ) {
                                        Text("Use a different Google account")
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "Video SEO Studio • Midnight 12:00 AM Daily Sync • minesaf.in",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(32.dp))
                }
            }
        }

@Composable
private fun AuthSegmentedControl(
    selected: AuthSegment,
    onSelect: (AuthSegment) -> Unit
) {
    val isDark = LocalMinesafDarkTheme.current
    val brandGradient = minesafBrandGradient()
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.72f else 0.85f),
        border = BorderStroke(0.65.dp, minesafGlassBorderBrush(isDark)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            AuthSegment.entries.forEach { segment ->
                val isSelected = selected == segment
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isSelected) {
                                brandGradient
                            } else {
                                Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                            }
                        )
                        .clickable { onSelect(segment) }
                        .testTag("auth_segment_${segment.name.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = segment.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceAccessRestrictedView(
    lockInfo: DeviceLockInfo,
    supportConfig: SupportConfig,
    isSubmitting: Boolean,
    onSubmitUnbind: (String) -> Unit,
    onSwitchToBoundAccount: () -> Unit
) {
    val context = LocalContext.current
    var showUnbindModal by remember { mutableStateOf(false) }
    var problemText by remember { mutableStateOf("") }
    val maskedEmail = lockInfo.maskedBoundEmail.ifBlank { "your bound email" }

    // Clean, Modern Device Lock Modal Card
    MinesafCard(
        cornerRadius = 24.dp,
        borderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.55f),
        borderWidth = 1.5.dp,
        contentPadding = 22.dp,
        contentSpacing = 14.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.errorContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = "Device Access Restricted",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(28.dp)
                )
            }

            Text(
                text = "Device Access Restricted",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            Text(
                text = "This device is already associated with the email $maskedEmail. Please log in with that email to continue creating.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DeviceDetailRow(icon = Icons.Outlined.PhoneAndroid, label = "Device", value = lockInfo.deviceName)
                DeviceDetailRow(icon = Icons.Outlined.Email, label = "Bound Email", value = maskedEmail)
                DeviceDetailRow(icon = Icons.Outlined.Badge, label = "Attempted", value = lockInfo.attemptedEmail.ifBlank { "Another account" })
            }
        }

        // Primary Full-Width Gradient Button: Log in with [Masked Bound Email]
        MinesafGradientButton(
            text = "Log in with $maskedEmail",
            leadingIcon = Icons.AutoMirrored.Outlined.Login,
            height = 54.dp,
            onClick = onSwitchToBoundAccount,
            modifier = Modifier.testTag("login_bound_email_button")
        )

        // Secondary Button: Request Device Unbind / Support
        OutlinedButton(
            onClick = { showUnbindModal = true },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("open_unbind_modal_button")
        ) {
            Icon(
                imageVector = Icons.Outlined.SupportAgent,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Request Device Unbind / Support",
                style = MaterialTheme.typography.labelLarge
            )
        }
    }

    // Dedicated Request Device Unbind Modal BottomSheet
    if (showUnbindModal) {
        val capturedNow = remember { DeviceUtils.formatTimestamp(System.currentTimeMillis()) }
        ModalBottomSheet(
            onDismissRequest = { showUnbindModal = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MinesafIconBadge(
                        icon = Icons.Outlined.SupportAgent,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        iconTint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Request Device Unbind",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Sent directly to Minesaf AI Master Admin Panel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Auto-Captured Metadata Summary
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "AUTO-CAPTURED DEVICE DETAILS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        DeviceDetailRow(icon = Icons.Outlined.PhoneAndroid, label = "Device Name", value = lockInfo.deviceName)
                        DeviceDetailRow(icon = Icons.Outlined.Badge, label = "Device ID", value = lockInfo.deviceId.take(24))
                        DeviceDetailRow(icon = Icons.Outlined.Email, label = "Attempted Email", value = lockInfo.attemptedEmail)
                        DeviceDetailRow(icon = Icons.Outlined.Schedule, label = "Date & Time", value = capturedNow)
                    }
                }

                OutlinedTextField(
                    value = problemText,
                    onValueChange = { problemText = it },
                    label = { Text("Enter Reason / Problem") },
                    placeholder = { Text("e.g., Lost old email, Bought/Sold Device, Switching creator account...") },
                    minLines = 3,
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("unbind_problem_input")
                )

                MinesafGradientButton(
                    text = "Submit Request",
                    isLoading = isSubmitting,
                    loadingText = "Submitting Request...",
                    height = 52.dp,
                    onClick = {
                        onSubmitUnbind(problemText)
                        if (problemText.trim().length >= 5) {
                            showUnbindModal = false
                        }
                    },
                    modifier = Modifier.testTag("submit_unbind_button")
                )

                // Support Info Block with Admin-Controlled Support Page Link
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "For immediate assistance, you can also visit our Support Page. Please allow 1–2 business days for unbind requests to be processed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        OutlinedButton(
                            onClick = {
                                val url = supportConfig.supportUrl.ifBlank { "https://minesaf.in/support" }
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("device_lock_support_button")
                        ) {
                            Text(supportConfig.supportLabel.ifBlank { "Visit Support Page" })
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceDetailRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium
        )
    }
}
