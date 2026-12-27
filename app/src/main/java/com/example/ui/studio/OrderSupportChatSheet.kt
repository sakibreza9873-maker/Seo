package com.example.ui.studio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ChannelReviewOrder
import com.example.data.model.OrderChatMessage
import com.example.data.remote.ChannelReviewRepository
import com.example.ui.components.SkripzoNeuTokens
import kotlinx.coroutines.launch

/**
 * Text-only AI + Human Hybrid Order Support Chat Sheet.
 * Zero image/screenshot uploads — displays a clean email banner instructing users to email
 * YT Studio / IG Insights screenshots to support@minesaf.in with their Order ID.
 */
@Composable
fun OrderSupportChatDialog(
    order: ChannelReviewOrder,
    repo: ChannelReviewRepository,
    backendBaseUrl: String,
    userName: String,
    onDismiss: () -> Unit,
    onToast: (String) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val orderDocId = order.id.ifBlank { order.orderId }
    val messages by remember(orderDocId) { repo.observeOrderMessages(orderDocId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val listState = rememberLazyListState()

    var inputText by remember { mutableStateOf("") }
    var isSending by remember { mutableStateOf(false) }
    var isAiTyping by remember { mutableStateOf(false) }
    var requestingHuman by remember { mutableStateOf(false) }

    val isHumanConnected = order.chatMode.equals("human", ignoreCase = true)
    val waitingForHuman = order.humanSupportRequested && !isHumanConnected

    LaunchedEffect(orderDocId, messages.size) {
        repo.markChatReadByUser(orderDocId)
        if (messages.isNotEmpty()) {
            runCatching { listState.animateScrollToItem(messages.lastIndex) }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(
            shape = RoundedCornerShape(0.dp),
            color = scheme.background,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .testTag("order_support_fullscreen_chat")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
            ) {
                // Dedicated Full-Screen Header
                Surface(color = scheme.surface, shadowElevation = 1.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier.testTag("order_chat_close_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back to My Orders",
                                    tint = scheme.onSurface
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Support Chat • ${order.planTitle}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = scheme.onSurface
                                )
                                Text(
                                    text = "ID: ${order.orderId.ifBlank { order.id }} • ${order.status.replace("_", " ").replaceFirstChar { it.uppercase() }}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scheme.onSurfaceVariant
                                )
                            }
                        }

                        // Mode pill + Escalate Button
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isHumanConnected) scheme.primaryContainer else scheme.surfaceVariant,
                                border = BorderStroke(1.dp, if (isHumanConnected) scheme.primary.copy(alpha = 0.4f) else SkripzoNeuTokens.Divider)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (isHumanConnected) scheme.primary else scheme.secondary)
                                    )
                                    Text(
                                        text = when {
                                            isHumanConnected -> "Support Team Connected"
                                            waitingForHuman -> "Support Requested • AI Active"
                                            else -> "Chatting with SKRIPZO AI"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = if (isHumanConnected) scheme.primary else scheme.onSurface
                                    )
                                }
                            }

                            if (!isHumanConnected && !waitingForHuman) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = scheme.primaryContainer,
                                    border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .heightIn(min = 36.dp)
                                        .clickable(enabled = !requestingHuman) {
                                            requestingHuman = true
                                            scope.launch {
                                                val res = repo.requestHumanSupport(orderDocId, userName)
                                                requestingHuman = false
                                                res.onSuccess {
                                                    onToast("Support team notified! We'll join this chat shortly.")
                                                }.onFailure {
                                                    onToast("Could not request support right now.")
                                                }
                                            }
                                        }
                                        .testTag("order_chat_connect_human_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(Icons.Outlined.SupportAgent, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(14.dp))
                                        Text(
                                            text = if (requestingHuman) "Requesting..." else "Connect to Support Team",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = scheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Zero Image Upload Policy Banner
                Surface(
                    color = scheme.primaryContainer.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Outlined.Email, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Text-only chat. To send YT Studio / IG Insights screenshots, email them to support@minesaf.in with Order ID ${order.orderId.ifBlank { order.id }}.",
                            style = MaterialTheme.typography.labelSmall,
                            color = scheme.onSurface
                        )
                    }
                }

                HorizontalDivider(color = SkripzoNeuTokens.Divider)

                // Messages List
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (messages.isEmpty()) {
                        item {
                            OrderChatBubble(
                                msg = OrderChatMessage(
                                    senderRole = "ai",
                                    senderName = "SKRIPZO AI",
                                    text = "Hi! I'm SKRIPZO AI. I can share live updates on your ${order.planTitle} order (status: ${order.status.replace("_", " ")}, ETA: ${order.deliveryEtaText.ifBlank { "48 hours" }}). Ask anything or tap \"Connect to Support Team\" above."
                                )
                            )
                        }
                    }
                    items(messages, key = { it.id.ifBlank { it.text.hashCode().toString() } }) { msg ->
                        OrderChatBubble(msg = msg)
                    }
                    item {
                        AnimatedVisibility(visible = isAiTyping) {
                            Text(
                                text = "SKRIPZO AI is replying...",
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Composer
                Surface(color = scheme.surface, shadowElevation = 2.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it.take(1200) },
                            placeholder = { Text("Type your question (text only)...", fontSize = 13.5.sp) },
                            maxLines = 3,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f).testTag("order_chat_input")
                        )
                        Surface(
                            shape = CircleShape,
                            color = if (inputText.isNotBlank() && !isSending) scheme.primary else SkripzoNeuTokens.Divider,
                            modifier = Modifier
                                .size(48.dp)
                                .clickable(enabled = inputText.isNotBlank() && !isSending) {
                                    val outgoing = inputText.trim()
                                    inputText = ""
                                    isSending = true
                                    scope.launch {
                                        val res = repo.sendOrderChatMessage(
                                            orderDocId = orderDocId,
                                            senderName = userName,
                                            text = outgoing,
                                            senderRole = "user"
                                        )
                                        isSending = false
                                        if (res.isFailure) {
                                            onToast("Message failed to send.")
                                            return@launch
                                        }
                                        // Only auto-reply with AI when human specialist has NOT taken over
                                        if (!isHumanConnected) {
                                            isAiTyping = true
                                            val aiReply = repo.fetchOrderSupportAiReply(
                                                backendBaseUrl = backendBaseUrl,
                                                order = order,
                                                userMessage = outgoing
                                            )
                                            isAiTyping = false
                                            repo.sendOrderChatMessage(
                                                orderDocId = orderDocId,
                                                senderName = "SKRIPZO AI",
                                                text = aiReply,
                                                senderRole = "ai"
                                            )
                                        }
                                    }
                                }
                                .testTag("order_chat_send_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isSending) {
                                    CircularProgressIndicator(
                                        color = scheme.onPrimary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "Send message",
                                        tint = scheme.onPrimary,
                                        modifier = Modifier.size(20.dp)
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

@Composable
private fun OrderChatBubble(msg: OrderChatMessage) {
    val scheme = MaterialTheme.colorScheme
    val isUser = msg.senderRole.equals("user", ignoreCase = true)
    val isAdmin = msg.senderRole.equals("admin", ignoreCase = true)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp
            ),
            color = when {
                isUser -> scheme.primary
                isAdmin -> scheme.primaryContainer
                else -> scheme.surface
            },
            border = if (isUser) null else BorderStroke(1.dp, if (isAdmin) scheme.primary.copy(alpha = 0.45f) else SkripzoNeuTokens.Divider),
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (!isUser) {
                    Text(
                        text = if (isAdmin) "${msg.senderName.ifBlank { "Support Team" }} • Team" else "SKRIPZO AI",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.5.sp),
                        color = scheme.primary
                    )
                }
                Text(
                    text = msg.text,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
                    color = if (isUser) scheme.onPrimary else scheme.onSurface
                )
            }
        }
    }
}
