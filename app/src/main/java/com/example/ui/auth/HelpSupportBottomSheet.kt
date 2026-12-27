package com.example.ui.auth

import android.util.Patterns
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.rememberSkripzoReducedMotion

private val MintCanvas = Color(0xFFF3FBF8)
private val MintCardSurface = Color(0xFFFFFFFF)
private val MintInputSurface = Color(0xFFF7FCFA)
private val MintInkPrimary = Color(0xFF0F241D)
private val MintInkSecondary = Color(0xFF4D665D)
private val MintAccent = Color(0xFF0F9D6E)
private val MintAccentDark = Color(0xFF0B7E58)
private val MintOutline = Color(0xFFD5E6DF)
private val MintErrorBg = Color(0xFFFEECEC)
private val MintErrorInk = Color(0xFFDC2626)
private val MintShadowDark = Color(0xFFB3CCC3)

private fun isValidSupportEmail(email: String): Boolean {
    val trimmed = email.trim()
    if (trimmed.length !in 5..120) return false
    return runCatching {
        Patterns.EMAIL_ADDRESS?.matcher(trimmed)?.matches()
    }.getOrNull() ?: Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$").matches(trimmed)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpSupportBottomSheet(
    onDismiss: () -> Unit,
    onSubmitTicket: (
        email: String,
        mobileNumber: String,
        problem: String,
        onComplete: (Result<Unit>) -> Unit
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val reducedMotion = rememberSkripzoReducedMotion()

    var email by rememberSaveable { mutableStateOf("") }
    var mobileNumber by rememberSaveable { mutableStateOf("") }
    var problem by rememberSaveable { mutableStateOf("") }

    var emailError by remember { mutableStateOf<String?>(null) }
    var mobileError by remember { mutableStateOf<String?>(null) }
    var problemError by remember { mutableStateOf<String?>(null) }
    var submitError by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }

    val submitInteraction = remember { MutableInteractionSource() }
    val isSubmitPressed by submitInteraction.collectIsPressedAsState()
    val submitScale by animateFloatAsState(
        targetValue = if (isSubmitPressed && !isSubmitting) 0.975f else 1f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 120),
        label = "support_submit_scale"
    )

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = MintInputSurface,
        unfocusedContainerColor = MintInputSurface,
        disabledContainerColor = MintCardSurface,
        focusedTextColor = MintInkPrimary,
        unfocusedTextColor = MintInkPrimary,
        focusedBorderColor = MintAccent,
        unfocusedBorderColor = MintOutline,
        errorBorderColor = MintErrorInk,
        focusedLabelColor = MintAccentDark,
        unfocusedLabelColor = MintInkSecondary,
        focusedLeadingIconColor = MintAccent,
        unfocusedLeadingIconColor = MintInkSecondary,
        cursorColor = MintAccent
    )

    com.example.ui.components.SkripzoFloatingModalBottomSheet(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(Color(0xFFE3F7F0)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.SupportAgent,
                            contentDescription = "Help and Support",
                            tint = MintAccentDark,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Help & Support",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 21.sp
                            ),
                            color = MintInkPrimary
                        )
                        Text(
                            text = "We typically reply within a few hours.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MintInkSecondary
                        )
                    }
                }
                IconButton(
                    onClick = { if (!isSubmitting) onDismiss() },
                    modifier = Modifier.testTag("help_support_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close Help & Support",
                        tint = MintInkSecondary
                    )
                }
            }

            // Form surface
            Surface(
                color = MintCardSurface,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider),
                shadowElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it.take(120)
                            if (emailError != null) emailError = null
                            if (submitError != null) submitError = null
                        },
                        label = { Text("Email Address") },
                        placeholder = { Text("you@example.com", color = MintInkSecondary.copy(alpha = 0.55f)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Email,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        singleLine = true,
                        isError = emailError != null,
                        supportingText = emailError?.let { msg -> { Text(msg, color = MintErrorInk) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        enabled = !isSubmitting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("support_email_input")
                    )

                    OutlinedTextField(
                        value = mobileNumber,
                        onValueChange = { raw ->
                            val digitsOnly = raw.filter { it.isDigit() }.take(10)
                            mobileNumber = digitsOnly
                            if (mobileError != null) mobileError = null
                            if (submitError != null) submitError = null
                        },
                        label = { Text("Mobile Number") },
                        placeholder = { Text("10-digit mobile number", color = MintInkSecondary.copy(alpha = 0.55f)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Phone,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        singleLine = true,
                        isError = mobileError != null,
                        supportingText = mobileError?.let { msg -> { Text(msg, color = MintErrorInk) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        enabled = !isSubmitting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("support_mobile_input")
                    )

                    OutlinedTextField(
                        value = problem,
                        onValueChange = {
                            problem = it.take(1000)
                            if (problemError != null) problemError = null
                            if (submitError != null) submitError = null
                        },
                        label = { Text("Describe Your Problem") },
                        placeholder = {
                            Text(
                                "Share what issue you're facing with sign-in or your account...",
                                color = MintInkSecondary.copy(alpha = 0.55f)
                            )
                        },
                        minLines = 3,
                        maxLines = 6,
                        isError = problemError != null,
                        supportingText = {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = problemError ?: "Minimum 5 characters",
                                    color = if (problemError != null) MintErrorInk else MintInkSecondary
                                )
                                Text(
                                    text = "${problem.length}/1000",
                                    color = MintInkSecondary
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            keyboardType = KeyboardType.Text
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = fieldColors,
                        enabled = !isSubmitting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp)
                            .testTag("support_problem_input")
                    )
                }
            }

            if (!submitError.isNullOrBlank()) {
                Surface(
                    color = MintErrorBg,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MintErrorInk.copy(alpha = 0.25f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = submitError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MintErrorInk,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }

            // Soft Neumorphic raised emerald submit button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = submitScale
                        scaleY = submitScale
                    }
                    .drawBehind {
                        drawIntoCanvas { canvas ->
                            val paint = Paint().apply {
                                isAntiAlias = true
                                asFrameworkPaint().apply {
                                    color = android.graphics.Color.TRANSPARENT
                                    setShadowLayer(
                                        26f,
                                        0f,
                                        10f,
                                        MintAccent.copy(alpha = 0.30f).toArgb()
                                    )
                                }
                            }
                            canvas.drawRoundRect(
                                2f,
                                2f,
                                size.width - 2f,
                                size.height - 2f,
                                16.dp.toPx(),
                                16.dp.toPx(),
                                paint
                            )
                        }
                    }
                    .height(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(Color(0xFF059669), Color(0xFF10B981))
                        )
                    )
                    .semantics {
                        contentDescription = "Submit Help and Support Request"
                    }
                    .clickable(
                        enabled = !isSubmitting,
                        role = Role.Button,
                        interactionSource = submitInteraction,
                        indication = null
                    ) {
                        val trimmedEmail = email.trim()
                        val trimmedMobile = mobileNumber.trim()
                        val trimmedProblem = problem.trim()

                        var hasError = false
                        if (!isValidSupportEmail(trimmedEmail)) {
                            emailError = "Enter a valid email address."
                            hasError = true
                        }
                        if (!Regex("^[0-9]{10}$").matches(trimmedMobile)) {
                            mobileError = "Enter a valid 10-digit mobile number."
                            hasError = true
                        }
                        if (trimmedProblem.length < 5) {
                            problemError = "Please describe your problem (at least 5 characters)."
                            hasError = true
                        }
                        if (hasError) return@clickable

                        isSubmitting = true
                        submitError = null
                        onSubmitTicket(trimmedEmail, trimmedMobile, trimmedProblem) { result ->
                            isSubmitting = false
                            result.onFailure { err ->
                                submitError = err.localizedMessage
                                    ?: "Could not send request right now. Please try again."
                            }
                        }
                    }
                    .testTag("support_submit_button"),
                contentAlignment = Alignment.Center
            ) {
                if (isSubmitting) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Sending Request...",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = Color.White
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Submit Request",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.5.sp
                            ),
                            color = Color.White
                        )
                    }
                }
            }

            com.example.ui.components.SkripzoBrandingMicroFooter(
                text = com.example.ui.components.SKRIPZO_FOOTER_BRANDING,
                topSpacing = 16.dp,
                bottomPadding = 16.dp,
                tag = "help_support_micro_footer"
            )
        }
    }
}
