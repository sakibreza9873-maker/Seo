package com.example.ui.auth

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.components.SkripzoIconMark
import com.example.ui.theme.LocalMinesafDarkTheme
import com.example.ui.theme.rememberSkripzoReducedMotion
import com.example.viewmodel.AuthGateState
import com.example.viewmodel.AuthViewModel

// Exact "Mint Breeze • Light" Soft Neumorphism palette locked to Reference Image 1
private val NeuCanvas = Color(0xFFF3FBF8)
private val NeuCanvasGlowCenter = Color(0xFFFFFFFF)
private val NeuCanvasCornerTint = Color(0xFFE4F6EF)
private val NeuCardSurface = Color(0xFFFAFEFC)
private val NeuRaisedSurface = Color(0xFFF9FDFB)
private val NeuPillSurface = Color(0xFFEDF7F3)
private val NeuShadowDark = Color(0xFFB3CCC3)
private val NeuShadowSoft = Color(0xFFCDE1DA)
private val NeuHighlightLight = Color(0xFFFFFFFF)
private val NeuInkPrimary = Color(0xFF0F241D)
private val NeuInkSecondary = Color(0xFF4D665D)
private val NeuInkMuted = Color(0xFF6B8078)
private val NeuMintLink = Color(0xFF0F9D6E)
private val NeuErrorBg = Color(0xFFFEECEC)
private val NeuErrorInk = Color(0xFFDC2626)

/**
 * Draws dual Soft Neumorphic extruded shadows (top-left white highlight + bottom-right cool-mint shadow).
 */
private fun Modifier.softNeumorphicShadow(
    cornerRadius: Dp,
    elevationScale: Float = 1f,
    darkBlurPx: Float = 38f,
    darkOffsetYPx: Float = 14f,
    darkOffsetXPx: Float = 8f,
    darkAlpha: Float = 0.55f,
    lightBlurPx: Float = 26f,
    lightOffsetPx: Float = 8f,
    lightAlpha: Float = 0.95f
): Modifier = drawBehind {
    val radiusPx = cornerRadius.toPx()
    val scale = elevationScale.coerceIn(0f, 1.2f)
    drawIntoCanvas { canvas ->
        // Soft pure-white top-left highlight shadow
        val lightPaint = Paint().apply {
            isAntiAlias = true
            asFrameworkPaint().apply {
                color = android.graphics.Color.TRANSPARENT
                setShadowLayer(
                    (lightBlurPx * scale).coerceAtLeast(1f),
                    -lightOffsetPx * scale,
                    -lightOffsetPx * scale,
                    NeuHighlightLight.copy(alpha = lightAlpha * scale).toArgb()
                )
            }
        }
        canvas.drawRoundRect(
            0f,
            0f,
            size.width,
            size.height,
            radiusPx,
            radiusPx,
            lightPaint
        )

        // Cool-mint soft bottom-right ambient shadow
        val darkPaint = Paint().apply {
            isAntiAlias = true
            asFrameworkPaint().apply {
                color = android.graphics.Color.TRANSPARENT
                setShadowLayer(
                    (darkBlurPx * scale).coerceAtLeast(1f),
                    darkOffsetXPx * scale,
                    darkOffsetYPx * scale,
                    NeuShadowDark.copy(alpha = darkAlpha * scale).toArgb()
                )
            }
        }
        canvas.drawRoundRect(
            0f,
            0f,
            size.width,
            size.height,
            radiusPx,
            radiusPx,
            darkPaint
        )
    }
}

/**
 * Crisp multicolor Google 'G' vector mark drawn on Compose Canvas (no external asset dependency).
 */
@Composable
private fun GoogleGLogo(
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier.semantics {
            contentDescription = "Google"
            role = Role.Image
        }
    ) {
        val w = size.width
        val h = size.height
        val stroke = w * 0.21f
        val inset = stroke * 0.52f
        val arcTopLeft = Offset(inset, inset)
        val arcSize = Size(w - inset * 2f, h - inset * 2f)

        // Blue right-bottom curve
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -14f,
            sweepAngle = 59f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Green bottom curve
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 44f,
            sweepAngle = 92f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Yellow left curve
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 135f,
            sweepAngle = 90f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Red top curve
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = 224f,
            sweepAngle = 96f,
            useCenter = false,
            topLeft = arcTopLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Blue horizontal bar completing the 'G'
        val barPath = Path().apply {
            val cy = h * 0.50f
            val half = stroke * 0.49f
            moveTo(w * 0.51f, cy - half)
            lineTo(w - inset * 0.15f, cy - half)
            lineTo(w - inset * 0.15f, cy + half)
            lineTo(w * 0.51f, cy + half)
            close()
        }
        drawPath(path = barPath, color = Color(0xFF4285F4))
    }
}

@Composable
fun AuthScreen(
    authViewModel: AuthViewModel,
    onSignOutRequested: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val isAppDarkTheme = LocalMinesafDarkTheme.current
    val reducedMotion = rememberSkripzoReducedMotion()

    // Ensure crisp dark status/navigation bar icons on the Mint Breeze Light Welcome screen
    if (!view.isInEditMode) {
        DisposableEffect(view, isAppDarkTheme) {
            val window = (view.context as? Activity)?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            controller?.isAppearanceLightStatusBars = true
            controller?.isAppearanceLightNavigationBars = true
            onDispose {
                controller?.isAppearanceLightStatusBars = !isAppDarkTheme
                controller?.isAppearanceLightNavigationBars = !isAppDarkTheme
            }
        }
    }

    val gateState by authViewModel.gateState.collectAsStateWithLifecycle()
    val errorMessage by authViewModel.errorMessage.collectAsStateWithLifecycle()
    val infoMessage by authViewModel.infoMessage.collectAsStateWithLifecycle()
    val isSubmitting by authViewModel.isSubmitting.collectAsStateWithLifecycle()

    var isGoogleLoading by remember { mutableStateOf(false) }
    var showHelpSupportSheet by remember { mutableStateOf(false) }

    val googleBtnInteraction = remember { MutableInteractionSource() }
    val isGooglePressed by googleBtnInteraction.collectIsPressedAsState()
    val googleBtnScale by animateFloatAsState(
        targetValue = if (isGooglePressed && !isGoogleLoading && !isSubmitting) 0.975f else 1f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 120),
        label = "google_btn_press_scale"
    )
    val googleBtnElevation by animateFloatAsState(
        targetValue = if (isGooglePressed && !isGoogleLoading && !isSubmitting) 0.30f else 1f,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 120),
        label = "google_btn_press_shadow"
    )

    val festivalActive = com.example.ui.components.LocalGlobalFestivalThemeState.current.isFestivalActive
    val authRootModifier = if (festivalActive) {
        Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .imePadding()
    } else {
        Modifier
            .fillMaxSize()
            .background(NeuCanvas)
            .drawBehind {
                // Subtle ambient radial glow matching reference Soft Neumorphism canvas
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(NeuCanvasGlowCenter.copy(alpha = 0.72f), NeuCanvas, NeuCanvasCornerTint.copy(alpha = 0.52f)),
                        center = Offset(size.width * 0.5f, size.height * 0.24f),
                        radius = size.maxDimension * 0.78f
                    )
                )
            }
            .imePadding()
    }

    Box(
        modifier = authRootModifier,
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 460.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Spacer(Modifier.height(16.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Centered SKRIPZO logo inside raised white Soft Neumorphic outer frame
                Box(
                    modifier = Modifier
                        .size(116.dp)
                        .softNeumorphicShadow(
                            cornerRadius = 32.dp,
                            darkBlurPx = 42f,
                            darkOffsetXPx = 6f,
                            darkOffsetYPx = 14f,
                            darkAlpha = 0.52f,
                            lightBlurPx = 28f,
                            lightOffsetPx = 9f,
                            lightAlpha = 0.98f
                        )
                        .clip(RoundedCornerShape(32.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFFFFFFFF), Color(0xFFF3FAF7))
                            )
                        )
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind {
                                drawIntoCanvas { canvas ->
                                    val p = Paint().apply {
                                        isAntiAlias = true
                                        asFrameworkPaint().apply {
                                            color = android.graphics.Color.TRANSPARENT
                                            setShadowLayer(
                                                18f,
                                                0f,
                                                8f,
                                                Color(0x400A211B).toArgb()
                                            )
                                        }
                                    }
                                    canvas.drawRoundRect(
                                        2f,
                                        2f,
                                        size.width - 2f,
                                        size.height - 2f,
                                        20.dp.toPx(),
                                        20.dp.toPx(),
                                        p
                                    )
                                }
                            }
                    ) {
                        SkripzoIconMark(
                            modifier = Modifier.fillMaxSize(),
                            showSquircleBase = true,
                            contentDescription = "SKRIPZO Logo"
                        )
                    }
                }

                Spacer(Modifier.height(22.dp))

                Text(
                    text = "SKRIPZO",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 36.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.8.sp
                    ),
                    color = NeuInkPrimary,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(10.dp))

                // Soft Neumorphic Pill Subtitle
                Box(
                    modifier = Modifier
                        .softNeumorphicShadow(
                            cornerRadius = 999.dp,
                            darkBlurPx = 18f,
                            darkOffsetXPx = 3f,
                            darkOffsetYPx = 6f,
                            darkAlpha = 0.50f,
                            lightBlurPx = 14f,
                            lightOffsetPx = 5f,
                            lightAlpha = 0.96f
                        )
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0xFFF6FCFA), NeuPillSurface)
                            )
                        )
                        .drawBehind {
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.85f),
                                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                                style = Stroke(width = 1.dp.toPx())
                            )
                        }
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "A minesaf.in Studio • Creator Studio",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Medium,
                            letterSpacing = 0.1.sp
                        ),
                        color = NeuInkPrimary.copy(alpha = 0.86f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.height(36.dp))

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        color = NeuErrorBg,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, NeuErrorInk.copy(alpha = 0.22f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = errorMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = NeuErrorInk,
                                textAlign = TextAlign.Center
                            )
                            TextButton(
                                enabled = !isGoogleLoading && !isSubmitting,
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
                                },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = "Retry Sign-In",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = NeuMintLink
                                )
                            }
                        }
                    }
                }

                if (!infoMessage.isNullOrBlank()) {
                    Surface(
                        color = Color(0xFFE3F7F0),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, NeuMintLink.copy(alpha = 0.28f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                    ) {
                        Text(
                            text = infoMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = NeuInkPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }

                when (val state = gateState) {
                    is AuthGateState.CheckingProfile -> {
                        NeuSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = NeuMintLink,
                                    strokeWidth = 2.6.dp,
                                    modifier = Modifier.size(30.dp)
                                )
                                Text(
                                    text = "Opening SKRIPZO Studio...",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = NeuInkPrimary,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    is AuthGateState.AccountBlocked -> {
                        NeuSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(NeuErrorBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Shield,
                                        contentDescription = "Account Suspended",
                                        tint = NeuErrorInk,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Text(
                                    text = "Account Restricted",
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = NeuInkPrimary
                                )
                                Text(
                                    text = buildString {
                                        append("Access for ${state.email} has been paused by an administrator.")
                                        if (state.reason.isNotBlank()) {
                                            append("\n\nReason: ${state.reason}")
                                        }
                                        append("\n\nContact support@minesaf.in for assistance.")
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = NeuInkSecondary,
                                    textAlign = TextAlign.Center
                                )
                                Surface(
                                    color = NeuMintLink,
                                    shape = RoundedCornerShape(14.dp),
                                    onClick = {
                                        runCatching {
                                            context.startActivity(
                                                Intent(
                                                    Intent.ACTION_VIEW,
                                                    Uri.parse(state.supportConfig.supportUrl.ifBlank { "https://minesaf.in/support" })
                                                )
                                            )
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 50.dp)
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Visit Support Center",
                                            color = Color.White,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                TextButton(onClick = onSignOutRequested) {
                                    Text("Sign Out", color = NeuInkSecondary)
                                }
                            }
                        }
                    }

                    is AuthGateState.Unauthenticated,
                    is AuthGateState.NeedsProfileCompletion,
                    is AuthGateState.Ready -> {
                        val isFinishingSignedInProfile = state is AuthGateState.NeedsProfileCompletion
                        val isBusy = isGoogleLoading || isSubmitting

                        // Main Single Extruded Soft Neumorphic Sign-In Card (24dp radius, NO blue top border)
                        NeuSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Welcome to SKRIPZO",
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontSize = 23.sp,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = (-0.2).sp
                                    ),
                                    color = NeuInkPrimary,
                                    textAlign = TextAlign.Center
                                )

                                Spacer(Modifier.height(10.dp))

                                Text(
                                    text = "Sign in with Google to access your scripts, notes, and studio.",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 15.sp,
                                        lineHeight = 22.sp
                                    ),
                                    color = NeuInkSecondary,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )

                                Spacer(Modifier.height(26.dp))

                                // Tactile Raised Soft Neumorphic "Continue with Google" Button (120ms press-in)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .graphicsLayer {
                                            scaleX = googleBtnScale
                                            scaleY = googleBtnScale
                                        }
                                        .softNeumorphicShadow(
                                            cornerRadius = 16.dp,
                                            elevationScale = googleBtnElevation,
                                            darkBlurPx = 22f,
                                            darkOffsetXPx = 3f,
                                            darkOffsetYPx = 8f,
                                            darkAlpha = 0.52f,
                                            lightBlurPx = 16f,
                                            lightOffsetPx = 5f,
                                            lightAlpha = 0.96f
                                        )
                                        .height(58.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            Brush.verticalGradient(
                                                colors = if (isGooglePressed && !isBusy) {
                                                    listOf(Color(0xFFEDF6F2), Color(0xFFF6FCFA))
                                                } else {
                                                    listOf(Color(0xFFFFFFFF), NeuRaisedSurface)
                                                }
                                            )
                                        )
                                        .drawBehind {
                                            drawRoundRect(
                                                color = Color.White.copy(alpha = 0.92f),
                                                cornerRadius = CornerRadius(16.dp.toPx(), 16.dp.toPx()),
                                                style = Stroke(width = 1.dp.toPx())
                                            )
                                        }
                                        .semantics {
                                            contentDescription = "Continue with Google"
                                        }
                                        .clickable(
                                            enabled = !isBusy,
                                            role = Role.Button,
                                            interactionSource = googleBtnInteraction,
                                            indication = null
                                        ) {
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
                                        }
                                        .testTag("google_sign_in_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isBusy) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            CircularProgressIndicator(
                                                color = NeuMintLink,
                                                strokeWidth = 2.2.dp,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = "Signing in...",
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontSize = 15.5.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = NeuInkPrimary
                                            )
                                        }
                                    } else {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            GoogleGLogo(modifier = Modifier.size(22.dp))
                                            Text(
                                                text = "Continue with Google",
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    letterSpacing = 0.05.sp
                                                ),
                                                color = NeuInkPrimary
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(10.dp))

                                // Clean mint "Need Help? >" link directly below button (>=48dp touch target)
                                Box(
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(role = Role.Button) {
                                            showHelpSupportSheet = true
                                        }
                                        .padding(horizontal = 16.dp, vertical = 10.dp)
                                        .testTag("need_help_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "Need Help?",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = NeuMintLink
                                        )
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = NeuMintLink,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                if (isFinishingSignedInProfile) {
                                    Spacer(Modifier.height(6.dp))
                                    HorizontalDivider(color = NeuShadowSoft.copy(alpha = 0.5f))
                                    TextButton(onClick = onSignOutRequested) {
                                        Text(
                                            text = "Use a different Google account",
                                            color = NeuInkSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Minimal single-line footer
            Text(
                text = "By continuing, you agree to Terms & Privacy • minesaf.in",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = 0.05.sp
                ),
                color = NeuInkMuted,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp, bottom = 8.dp)
            )
        }
    }

    if (showHelpSupportSheet) {
        HelpSupportBottomSheet(
            onDismiss = { showHelpSupportSheet = false },
            onSubmitTicket = { email, mobileNumber, problem, onComplete ->
                authViewModel.submitHelpSupportTicket(
                    email = email,
                    mobileNumber = mobileNumber,
                    problem = problem
                ) { result ->
                    onComplete(result)
                    if (result.isSuccess) {
                        showHelpSupportSheet = false
                        Toast.makeText(
                            context,
                            "Request sent. Our team will contact you soon.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        )
    }
}

@Composable
private fun NeuSurfaceCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(
        modifier = modifier
            .softNeumorphicShadow(
                cornerRadius = 24.dp,
                darkBlurPx = 44f,
                darkOffsetXPx = 6f,
                darkOffsetYPx = 16f,
                darkAlpha = 0.50f,
                lightBlurPx = 30f,
                lightOffsetPx = 10f,
                lightAlpha = 0.98f
            )
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFFFFFFFF), NeuCardSurface)
                )
            )
            .drawBehind {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.92f),
                    cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx()),
                    style = Stroke(width = 1.dp.toPx())
                )
            }
            .padding(horizontal = 24.dp, vertical = 28.dp)
    ) {
        content()
    }
}
