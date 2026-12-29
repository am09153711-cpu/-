package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.LocalAppStrings
import com.example.model.LiveMessage
import com.example.model.LiveStream
import com.example.ui.components.formatCountArabic
import com.example.ui.theme.CarbonOutline
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CarbonSurfaceElevated
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianBlack
import kotlin.math.roundToInt
import kotlin.math.sin

@Immutable
internal data class FloatingReaction(
    val id: Long,
    val emoji: String,
    val xSeed: Float
)

internal val LiveReactionEmojis = listOf("❤️", "🔥", "👏", "✨", "😍")

@Composable
internal fun FloatingReactionsLayer(
    reactions: List<FloatingReaction>,
    onReactionDone: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        reactions.forEach { reaction ->
            keyedReaction(reaction = reaction, onDone = { onReactionDone(reaction.id) })
        }
    }
}

@Composable
private fun keyedReaction(
    reaction: FloatingReaction,
    onDone: () -> Unit
) {
    val progress = remember(reaction.id) { Animatable(0f) }
    LaunchedEffect(reaction.id) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 1800, easing = FastOutSlowInEasing)
        )
        onDone()
    }
    val p = progress.value
    val yOffset = (-280f * p).roundToInt()
    val sway = (sin(p * 6.28f + reaction.xSeed) * 28f).roundToInt()
    val alpha = when {
        p < 0.15f -> p / 0.15f
        p > 0.72f -> (1f - p) / 0.28f
        else -> 1f
    }.coerceIn(0f, 1f)
    val scale = 0.75f + (0.55f * (1f - (p * 0.4f)))

    Text(
        text = reaction.emoji,
        fontSize = 30.sp,
        modifier = Modifier
            .offset { IntOffset(x = sway + (reaction.xSeed * 24f).roundToInt(), y = yOffset) }
            .alpha(alpha)
            .scale(scale)
    )
}

@Composable
internal fun PinnedMessageBanner(
    text: String,
    isHost: Boolean,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    AnimatedVisibility(
        visible = text.isNotBlank(),
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Surface(
            color = CarbonSurface.copy(alpha = 0.88f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, NeonGold.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = strings.livePinnedLabel,
                    tint = NeonGold,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.livePinnedLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonGold,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isHost) {
                    IconButton(
                        onClick = onClear,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = strings.liveUnpinDesc,
                            tint = Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun LiveChatPanel(
    messages: List<LiveMessage>,
    pinnedMessage: String,
    isHost: Boolean,
    currentUserId: String,
    onPinMessage: (LiveMessage) -> Unit,
    onDeleteMessage: (LiveMessage) -> Unit,
    onSendMessage: (String) -> Unit,
    onSendReaction: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var draft by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Chat messages stream
        if (messages.isEmpty()) {
            Surface(
                color = ObsidianBlack.copy(alpha = 0.48f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = strings.liveNoMessagesYet,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        } else {
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .heightIn(max = 220.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    LiveChatBubble(
                        message = msg,
                        isPinned = pinnedMessage == msg.text,
                        canPin = isHost,
                        canDelete = isHost || msg.authorId == currentUserId,
                        onPin = { onPinMessage(msg) },
                        onDelete = { onDeleteMessage(msg) }
                    )
                }
            }
        }

        // Reaction emojis row
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiveReactionEmojis.forEach { emoji ->
                Surface(
                    color = ObsidianBlack.copy(alpha = 0.58f),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(48.dp)
                        .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .clickable { onSendReaction(emoji) }
                        .testTag("live_reaction_$emoji")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(text = emoji, fontSize = 20.sp)
                    }
                }
            }
        }

        // Message input row
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { if (it.length <= 300) draft = it },
                placeholder = {
                    Text(
                        text = strings.liveSaySomethingHint,
                        color = Color.White.copy(alpha = 0.6f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = ObsidianBlack.copy(alpha = 0.72f),
                    unfocusedContainerColor = ObsidianBlack.copy(alpha = 0.58f),
                    focusedBorderColor = NeonCyan,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("live_chat_input")
            )

            Surface(
                color = if (draft.isNotBlank()) NeonMagenta else CarbonSurfaceElevated.copy(alpha = 0.8f),
                shape = CircleShape,
                modifier = Modifier
                    .size(48.dp)
                    .clickable(enabled = draft.isNotBlank()) {
                        onSendMessage(draft)
                        draft = ""
                    }
                    .testTag("live_chat_send_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = strings.send,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveChatBubble(
    message: LiveMessage,
    isPinned: Boolean,
    canPin: Boolean,
    canDelete: Boolean,
    onPin: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalAppStrings.current
    Surface(
        color = ObsidianBlack.copy(alpha = if (message.hostBadge) 0.72f else 0.52f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .border(
                width = if (message.hostBadge || isPinned) 1.dp else 0.dp,
                color = when {
                    isPinned -> NeonGold.copy(alpha = 0.65f)
                    message.hostBadge -> NeonMagenta.copy(alpha = 0.5f)
                    else -> Color.Transparent
                },
                shape = RoundedCornerShape(14.dp)
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 10.dp, end = if (canPin || canDelete) 2.dp else 10.dp, top = 6.dp, bottom = 6.dp)
        ) {
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = message.authorName,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (message.hostBadge) NeonMagenta else NeonCyan,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (message.hostBadge) {
                        Surface(
                            color = NeonMagenta,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = strings.liveHostLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White
                )
            }
            if (canPin) {
                IconButton(
                    onClick = onPin,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = if (isPinned) strings.liveUnpinDesc else strings.livePinMessageDesc,
                        tint = if (isPinned) NeonGold else Color.White.copy(alpha = 0.6f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            if (canDelete && !canPin) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = strings.deleteBtn,
                        tint = Color.White.copy(alpha = 0.55f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun LiveEndedSummaryOverlay(
    stream: LiveStream,
    elapsedSeconds: Long,
    isHost: Boolean,
    onBackToLobby: () -> Unit
) {
    val strings = LocalAppStrings.current
    val mins = elapsedSeconds / 60
    val secs = elapsedSeconds % 60
    val durationText = String.format("%02d:%02d", mins, secs)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        ObsidianBlack.copy(alpha = 0.94f),
                        CarbonSurface.copy(alpha = 0.96f),
                        ObsidianBlack
                    )
                )
            )
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(CarbonSurface)
                .border(1.dp, NeonViolet.copy(alpha = 0.45f), RoundedCornerShape(24.dp))
                .padding(24.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(NeonMagenta.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = NeonMagenta,
                    modifier = Modifier.size(32.dp)
                )
            }

            Text(
                text = strings.liveEndedTitle,
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = if (isHost) stream.title else strings.liveEndedByHostSubtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CarbonSurfaceElevated)
                    .border(1.dp, CarbonOutline, RoundedCornerShape(16.dp))
                    .padding(vertical = 14.dp, horizontal = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                SummaryStatItem(label = strings.liveSummaryDuration, value = durationText, color = NeonCyan)
                SummaryStatItem(
                    label = strings.liveSummaryHearts,
                    value = formatCountArabic(stream.heartsCount),
                    color = NeonMagenta
                )
                SummaryStatItem(
                    label = strings.liveSummaryMessages,
                    value = formatCountArabic(stream.messagesCount),
                    color = NeonGold
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = onBackToLobby,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeonMagenta),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("live_back_to_lobby_button")
            ) {
                Text(
                    text = strings.liveBackToLobbyBtn,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun SummaryStatItem(
    label: String,
    value: String,
    color: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = color,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
