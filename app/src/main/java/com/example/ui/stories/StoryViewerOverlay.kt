package com.example.ui.stories

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.SkripzoStory
import com.example.core.SkripzoStoryComment
import com.example.core.SkripzoStoriesManager
import com.example.core.StoryMediaHelpers
import com.example.ui.components.SkripzoStoryIconMark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val CommentBubbleIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "CommentBubble",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = 2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(21f, 11.5f)
            arcTo(8.38f, 8.38f, 0f, false, true, 12.5f, 20f)
            arcTo(8.5f, 8.5f, 0f, false, true, 8.7f, 19.1f)
            lineTo(3f, 21f)
            lineTo(4.9f, 15.3f)
            arcTo(8.5f, 8.5f, 0f, false, true, 4f, 11.5f)
            arcTo(8.5f, 8.5f, 0f, false, true, 12.5f, 3f)
            arcTo(8.5f, 8.5f, 0f, false, true, 21f, 11.5f)
            close()
        }
    }.build()
}

private val ExternalLinkIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "ExternalLink",
        defaultWidth = 20.dp,
        defaultHeight = 20.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.White),
            strokeLineWidth = 2.2f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(18f, 13f)
            lineTo(18f, 19f)
            arcTo(2f, 2f, 0f, false, true, 16f, 21f)
            lineTo(5f, 21f)
            arcTo(2f, 2f, 0f, false, true, 3f, 19f)
            lineTo(3f, 8f)
            arcTo(2f, 2f, 0f, false, true, 5f, 6f)
            lineTo(11f, 6f)
            moveTo(15f, 3f)
            lineTo(21f, 3f)
            lineTo(21f, 9f)
            moveTo(10f, 14f)
            lineTo(21f, 3f)
        }
    }.build()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StoryViewerOverlay(
    stories: List<SkripzoStory>,
    currentUid: String,
    userName: String,
    userEmail: String,
    activePlan: String,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    if (stories.isEmpty()) {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    var currentIndex by remember { mutableIntStateOf(0) }
    val safeIndex = currentIndex.coerceIn(0, stories.lastIndex)
    val story = stories[safeIndex]

    var isHoldingPause by remember { mutableStateOf(false) }
    var showCommentsSheet by remember { mutableStateOf(false) }
    var progress by remember(story.id) { mutableFloatStateOf(0f) }
    var dragAccumulated by remember { mutableFloatStateOf(0f) }

    val likedIds by SkripzoStoriesManager.likedStoryIds.collectAsStateWithLifecycle()
    val comments by SkripzoStoriesManager.activeComments.collectAsStateWithLifecycle()
    val isLiked = likedIds.contains(story.id)
    val isPaused = isHoldingPause || showCommentsSheet

    // Proper Android hardware back / gesture handling
    BackHandler {
        if (showCommentsSheet) {
            showCommentsSheet = false
        } else {
            onClose()
        }
    }

    // Mark story seen immediately on display
    LaunchedEffect(story.id) {
        SkripzoStoriesManager.markStorySeen(context, story.id)
    }

    // Listen for comments when sheet is open
    DisposableEffect(showCommentsSheet, story.id) {
        if (showCommentsSheet) {
            SkripzoStoriesManager.listenComments(context, story.id)
        } else {
            SkripzoStoriesManager.detachCommentsListener()
        }
        onDispose {
            SkripzoStoriesManager.detachCommentsListener()
        }
    }

    // Auto-advancing timer for image stories and embedded links (direct videos advance on completion)
    LaunchedEffect(story.id, isPaused, story.type) {
        if (story.type == "video_direct" && StoryMediaHelpers.isDirectVideoUrl(story.mediaUrl)) {
            return@LaunchedEffect
        }
        val durationMs = if (story.type == "video_link") 15_000L else 7_000L
        val stepMs = 50L
        while (progress < 1f) {
            if (!isPaused) {
                delay(stepMs)
                progress = (progress + (stepMs.toFloat() / durationMs.toFloat())).coerceAtMost(1f)
            } else {
                delay(80L)
            }
        }
        if (safeIndex < stories.lastIndex) {
            currentIndex = safeIndex + 1
        } else {
            onClose()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A1411))
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        if (dragAccumulated > 140f) {
                            onClose()
                        }
                        dragAccumulated = 0f
                    },
                    onDragCancel = { dragAccumulated = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        if (dragAmount > 0f) dragAccumulated += dragAmount
                    }
                )
            }
    ) {
        // 1. Media Surface (Image Base64/HTTPS, Direct MP4 VideoView, or Sandboxed YouTube/Embed WebView)
        StoryMediaContent(
            story = story,
            isPaused = isPaused,
            onVideoProgress = { fraction -> progress = fraction },
            onVideoCompleted = {
                if (safeIndex < stories.lastIndex) {
                    currentIndex = safeIndex + 1
                } else {
                    onClose()
                }
            }
        )

        // 2. Tap left/right navigation + Hold-to-pause overlay (only when NOT interacting with embedded YouTube controls)
        if (story.type != "video_link") {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(0.32f)
                        .fillMaxHeight()
                        .pointerInput(safeIndex) {
                            detectTapGestures(
                                onPress = {
                                    isHoldingPause = true
                                    tryAwaitRelease()
                                    isHoldingPause = false
                                },
                                onTap = {
                                    if (safeIndex > 0) currentIndex = safeIndex - 1
                                    else progress = 0f
                                }
                            )
                        }
                )
                Box(
                    modifier = Modifier
                        .weight(0.68f)
                        .fillMaxHeight()
                        .pointerInput(safeIndex, stories.size) {
                            detectTapGestures(
                                onPress = {
                                    isHoldingPause = true
                                    tryAwaitRelease()
                                    isHoldingPause = false
                                },
                                onTap = {
                                    if (safeIndex < stories.lastIndex) currentIndex = safeIndex + 1
                                    else onClose()
                                }
                            )
                        }
                )
            }
        }

        // Top & bottom subtle dark scrims for crisp readability
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                    )
                )
        )

        // 3. Top Progress Bars + Clear Back (←) & Close (X) Navigation Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                stories.forEachIndexed { idx, _ ->
                    val segProgress = when {
                        idx < safeIndex -> 1f
                        idx == safeIndex -> progress
                        else -> 0f
                    }
                    LinearProgressIndicator(
                        progress = { segProgress },
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = Color(0xFF22D39A),
                        trackColor = Color.White.copy(alpha = 0.30f)
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to Studio",
                            tint = Color.White
                        )
                    }
                    SkripzoStoryIconMark(
                        modifier = Modifier.size(34.dp),
                        contentDescription = "SKRIPZO Story Icon"
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = story.title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "SKRIPZO • ${safeIndex + 1}/${stories.size}",
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 11.sp
                        )
                    }
                }

                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close Story",
                        tint = Color.White
                    )
                }
            }
        }

        // 4. Bottom Caption, Clickable CTA Link Pill & Safe-Area Interaction Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (story.caption.isNotBlank()) {
                Text(
                    text = story.caption,
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    lineHeight = 20.sp,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (story.ctaTitle.isNotBlank() && StoryMediaHelpers.isSafeHttpsUrl(story.ctaUrl)) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFF0F9D6E),
                    border = BorderStroke(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .clickable {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(story.ctaUrl))
                                )
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = story.ctaTitle,
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Icon(
                            imageVector = ExternalLinkIcon,
                            contentDescription = "Open link",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            // Bottom Like / Comment / Share Bar
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Like
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                SkripzoStoriesManager.toggleLike(
                                    context = context,
                                    story = story,
                                    userUid = currentUid,
                                    userName = userName,
                                    userEmail = userEmail,
                                    activePlan = activePlan
                                )
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Like story",
                            tint = if (isLiked) Color(0xFFFF5A79) else Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = story.likesCount.toString(),
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // Comment
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { showCommentsSheet = true }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = CommentBubbleIcon,
                            contentDescription = "Comment on story",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = story.commentsCount.toString(),
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    // Share (Native Android ACTION_SEND Share Sheet)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                val targetShareUrl = story.shareUrl.ifBlank { "https://minesaf.in" }
                                val shareBody = buildString {
                                    append(story.title)
                                    if (story.caption.isNotBlank()) {
                                        append("\n")
                                        append(story.caption)
                                    }
                                    append("\n\n")
                                    append(targetShareUrl)
                                }
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, story.title)
                                    putExtra(Intent.EXTRA_TEXT, shareBody)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share SKRIPZO Story"))
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Share story",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Share",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    if (showCommentsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        var commentDraft by remember { mutableStateOf("") }
        var posting by remember { mutableStateOf(false) }

        com.example.ui.components.SkripzoFloatingModalBottomSheet(
            onDismissRequest = { showCommentsSheet = false },
            sheetState = sheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Comments (${story.commentsCount})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = { showCommentsSheet = false }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close comments", tint = com.example.ui.components.SkripzoNeuTokens.InkPrimary)
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (comments.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 36.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No comments yet. Be the first to reply!",
                                    color = Color(0xFF5A7168),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    } else {
                        items(comments, key = { it.id }) { item ->
                            StoryCommentRow(comment = item)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = commentDraft,
                        onValueChange = { if (it.length <= 400) commentDraft = it },
                        placeholder = { Text("Write a comment...") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF0F9D6E),
                            unfocusedBorderColor = com.example.ui.components.SkripzoNeuTokens.Divider,
                            focusedContainerColor = Color(0xFFF3FBF8),
                            unfocusedContainerColor = Color(0xFFF3FBF8)
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = CircleShape,
                        color = if (commentDraft.isNotBlank() && !posting) Color(0xFF0F9D6E) else Color(0xFFCDE2DA),
                        modifier = Modifier
                            .size(48.dp)
                            .clickable(enabled = commentDraft.isNotBlank() && !posting) {
                                posting = true
                                val textToSend = commentDraft
                                commentDraft = ""
                                SkripzoStoriesManager.postComment(
                                    context = context,
                                    storyId = story.id,
                                    userUid = currentUid,
                                    userName = userName,
                                    userEmail = userEmail,
                                    activePlan = activePlan,
                                    rawText = textToSend
                                ) { ok ->
                                    posting = false
                                    if (!ok) commentDraft = textToSend
                                }
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Send comment",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Powered by SKRIPZO • minesaf.in",
                    color = com.example.ui.components.SkripzoNeuTokens.InkPrimary.copy(alpha = 0.50f),
                    fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                )
            }
        }
    }
}

@Composable
private fun StoryCommentRow(comment: SkripzoStoryComment) {
    val timeLabel = remember(comment.createdAtMillis) {
        if (comment.createdAtMillis <= 0L) "Just now"
        else SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(Date(comment.createdAtMillis))
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFFF3FBF8),
        border = BorderStroke(1.dp, com.example.ui.components.SkripzoNeuTokens.Divider),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = comment.userName,
                    color = com.example.ui.components.SkripzoNeuTokens.InkPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = timeLabel,
                    color = Color(0xFF5A7168),
                    fontSize = 11.sp
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = comment.text,
                color = Color(0xFF213A31),
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun StoryMediaContent(
    story: SkripzoStory,
    isPaused: Boolean,
    onVideoProgress: (Float) -> Unit,
    onVideoCompleted: () -> Unit
) {
    val contentScale = if (story.fitMode == "fill") ContentScale.Crop else ContentScale.Fit

    when (story.type) {
        "image" -> {
            if (StoryMediaHelpers.isDataWebpUrl(story.mediaUrl)) {
                val decoded by produceState<ImageBitmap?>(initialValue = null, key1 = story.mediaUrl) {
                    value = withContext(Dispatchers.IO) {
                        StoryMediaHelpers.decodeBase64Bitmap(story.mediaUrl)?.asImageBitmap()
                    }
                }
                if (decoded != null) {
                    Image(
                        bitmap = decoded!!,
                        contentDescription = story.title,
                        contentScale = contentScale,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color(0xFF0F9D6E))
                    }
                }
            } else if (StoryMediaHelpers.isSafeHttpsUrl(story.mediaUrl)) {
                AsyncImage(
                    model = story.mediaUrl,
                    contentDescription = story.title,
                    contentScale = contentScale,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        "video_direct" -> {
            if (StoryMediaHelpers.isSafeHttpsUrl(story.mediaUrl)) {
                var videoViewRef by remember(story.id) { mutableStateOf<VideoView?>(null) }
                var loading by remember(story.id) { mutableStateOf(true) }

                LaunchedEffect(videoViewRef, isPaused) {
                    val vv = videoViewRef ?: return@LaunchedEffect
                    if (isPaused) {
                        if (vv.isPlaying) vv.pause()
                    } else {
                        runCatching { vv.start() }
                    }
                }

                LaunchedEffect(videoViewRef, isPaused, story.id) {
                    while (true) {
                        val vv = videoViewRef
                        if (vv != null && vv.duration > 0 && !isPaused) {
                            onVideoProgress((vv.currentPosition.toFloat() / vv.duration.toFloat()).coerceIn(0f, 1f))
                        }
                        delay(100L)
                    }
                }

                DisposableEffect(story.id) {
                    onDispose {
                        runCatching { videoViewRef?.stopPlayback() }
                        videoViewRef = null
                    }
                }

                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                setVideoURI(Uri.parse(story.mediaUrl))
                                setMediaController(null)
                                setOnPreparedListener { mp ->
                                    loading = false
                                    mp.isLooping = false
                                    if (!isPaused) start()
                                }
                                setOnCompletionListener {
                                    onVideoProgress(1f)
                                    onVideoCompleted()
                                }
                                setOnErrorListener { _, _, _ ->
                                    loading = false
                                    true
                                }
                                videoViewRef = this
                            }
                        }
                    )
                    if (loading) {
                        CircularProgressIndicator(color = Color(0xFF0F9D6E))
                    }
                }
            }
        }

        "video_link" -> {
            val ytEmbed = remember(story.mediaUrl) { StoryMediaHelpers.extractYouTubeEmbedUrl(story.mediaUrl) }
            val safeDirect = remember(story.mediaUrl) {
                StoryMediaHelpers.isDirectVideoUrl(story.mediaUrl) && StoryMediaHelpers.isSafeHttpsUrl(story.mediaUrl)
            }
            if (safeDirect) {
                StoryMediaContent(
                    story = story.copy(type = "video_direct"),
                    isPaused = isPaused,
                    onVideoProgress = onVideoProgress,
                    onVideoCompleted = onVideoCompleted
                )
            } else {
                val targetUrl = ytEmbed ?: story.mediaUrl.takeIf { StoryMediaHelpers.isSafeHttpsUrl(it) }
                if (targetUrl != null) {
                    var webViewRef by remember(story.id) { mutableStateOf<WebView?>(null) }
                    var loading by remember(story.id) { mutableStateOf(true) }

                    LaunchedEffect(isPaused, webViewRef) {
                        val wv = webViewRef ?: return@LaunchedEffect
                        if (isPaused) wv.onPause() else wv.onResume()
                    }

                    DisposableEffect(story.id) {
                        onDispose {
                            webViewRef?.apply {
                                stopLoading()
                                onPause()
                                destroy()
                            }
                            webViewRef = null
                        }
                    }

                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        AndroidView(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight(if (story.fitMode == "fill") 1f else 0.72f),
                            factory = { ctx ->
                                WebView(ctx).apply {
                                    setBackgroundColor(android.graphics.Color.BLACK)
                                    settings.javaScriptEnabled = true
                                    settings.domStorageEnabled = true
                                    settings.mediaPlaybackRequiresUserGesture = false
                                    settings.allowFileAccess = false
                                    settings.allowContentAccess = false
                                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                    webChromeClient = WebChromeClient()
                                    webViewClient = object : WebViewClient() {
                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            loading = false
                                        }
                                        override fun shouldOverrideUrlLoading(
                                            view: WebView?,
                                            request: WebResourceRequest?
                                        ): Boolean {
                                            val reqUrl = request?.url?.toString().orEmpty()
                                            return !StoryMediaHelpers.isSafeHttpsUrl(reqUrl)
                                        }
                                    }
                                    loadUrl(targetUrl)
                                    webViewRef = this
                                }
                            }
                        )
                        if (loading) {
                            CircularProgressIndicator(color = Color(0xFF0F9D6E))
                        }
                    }
                }
            }
        }
    }
}
