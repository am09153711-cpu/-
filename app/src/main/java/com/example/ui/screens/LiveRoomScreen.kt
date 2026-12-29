package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import android.util.Log
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.core.LocalAppStrings
import com.example.core.UiState
import com.example.model.LiveMessage
import com.example.model.LiveStream
import com.example.ui.components.CreatorAvatar
import com.example.ui.components.NabdEmptyState
import com.example.ui.components.formatCountArabic
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianBlack
import java.io.ByteArrayOutputStream
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val LIVE_ROOM_TAG = "LiveRoomScreen"
private const val PREVIEW_FRAME_INTERVAL_MS = 4000L
private const val MAX_PREVIEW_BASE64_LEN = 118_000

@Composable
fun LiveRoomScreen(
    streamId: String,
    streamState: UiState<LiveStream?>,
    messagesState: UiState<List<LiveMessage>>,
    currentUserId: String,
    currentDisplayName: String,
    followingIds: Set<String>,
    onToggleFollowHost: (hostId: String, hostName: String, hostHandle: String) -> Unit,
    onUpdatePreviewFrame: (streamId: String, base64Frame: String) -> Unit,
    onToggleMicMuted: (LiveStream) -> Unit,
    onTogglePinMessage: (LiveStream, String) -> Unit,
    onEndBroadcast: (String) -> Unit,
    onJoinAsViewer: (streamId: String, displayName: String) -> Unit,
    onLeaveAsViewer: (String) -> Unit,
    onSendMessage: (LiveStream, String) -> Unit,
    onDeleteMessage: (streamId: String, messageId: String) -> Unit,
    onSendReaction: (streamId: String, emoji: String) -> Unit,
    onClose: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var showEndDialog by remember { mutableStateOf(false) }

    val loadedStream = (streamState as? UiState.Success)?.data
    val isHost = loadedStream?.hostId == currentUserId

    var lastObservedSeq by remember(streamId) { mutableLongStateOf(-1L) }
    val floatingReactions = remember { mutableStateListOf<FloatingReaction>() }
    var elapsedSeconds by remember(streamId) { mutableLongStateOf(0L) }
    var lastEndedSnapshot by remember(streamId) { mutableStateOf<LiveStream?>(null) }

    if (loadedStream != null) {
        lastEndedSnapshot = loadedStream
    }

    // Back button behavior: hosts confirm before ending active broadcast
    BackHandler {
        if (isHost && loadedStream?.status == "LIVE") {
            showEndDialog = true
        } else {
            onClose()
        }
    }

    // Viewer presence join/leave lifecycle
    val isViewerOfLiveStream = loadedStream != null && !isHost && loadedStream.status == "LIVE"
    DisposableEffect(streamId, isViewerOfLiveStream) {
        if (isViewerOfLiveStream) {
            onJoinAsViewer(streamId, currentDisplayName)
        }
        onDispose {
            if (isViewerOfLiveStream) {
                onLeaveAsViewer(streamId)
            }
        }
    }

    // Timer for live duration
    LaunchedEffect(loadedStream?.id, loadedStream?.status) {
        if (loadedStream?.status == "LIVE") {
            val startMs = loadedStream.startedAt?.toDate()?.time ?: System.currentTimeMillis()
            while (true) {
                elapsedSeconds = ((System.currentTimeMillis() - startMs) / 1000L).coerceAtLeast(0L)
                delay(1000L)
            }
        }
    }

    // Real-time reaction burst watcher across all participants
    LaunchedEffect(loadedStream?.lastReactionSeq, loadedStream?.lastReactionEmoji) {
        val stream = loadedStream ?: return@LaunchedEffect
        val seq = stream.lastReactionSeq
        if (lastObservedSeq == -1L) {
            lastObservedSeq = seq
            return@LaunchedEffect
        }
        if (seq > lastObservedSeq) {
            lastObservedSeq = seq
            val emoji = stream.lastReactionEmoji.ifBlank { "❤️" }
            floatingReactions.add(
                FloatingReaction(
                    id = seq * 100 + Random.nextInt(0, 99),
                    emoji = emoji,
                    xSeed = Random.nextFloat() * 2f - 1f
                )
            )
            if (floatingReactions.size > 16) {
                floatingReactions.removeAt(0)
            }
        }
    }

    val activeStream = loadedStream ?: lastEndedSnapshot
    val messages = (messagesState as? UiState.Success)?.data ?: emptyList()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        when {
            streamState is UiState.Loading && activeStream == null -> {
                CircularProgressIndicator(
                    color = NeonMagenta,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            activeStream == null -> {
                NabdEmptyState(
                    title = strings.liveEndedTitle,
                    subtitle = strings.liveEndedByHostSubtitle,
                    actionLabel = strings.liveBackToLobbyBtn,
                    onAction = onClose,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            else -> {
                // Background video/camera layer
                if (isHost && activeStream.status == "LIVE") {
                    HostCameraLiveLayer(
                        streamId = activeStream.id,
                        micMuted = activeStream.micMuted,
                        onUpdatePreviewFrame = onUpdatePreviewFrame,
                        onToggleMic = { onToggleMicMuted(activeStream) },
                        onRequestEnd = { showEndDialog = true }
                    )
                } else {
                    ViewerStreamMediaLayer(
                        stream = activeStream,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Readability scrims top & bottom
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to ObsidianBlack.copy(alpha = 0.7f),
                                0.25f to Color.Transparent,
                                0.58f to Color.Transparent,
                                1f to ObsidianBlack.copy(alpha = 0.85f)
                            )
                        )
                )

                // Top header + pinned banner
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Host identity chip
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(28.dp))
                                .background(ObsidianBlack.copy(alpha = 0.58f))
                                .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp))
                                .padding(start = 6.dp, end = 10.dp, top = 4.dp, bottom = 4.dp)
                        ) {
                            CreatorAvatar(
                                avatarUrl = activeStream.hostAvatarUrl,
                                displayName = activeStream.hostName,
                                size = 38.dp,
                                borderColor = NeonMagenta
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeStream.hostName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = activeStream.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (!isHost && activeStream.status == "LIVE") {
                                val isFollowing = activeStream.hostId in followingIds
                                Surface(
                                    color = if (isFollowing) CarbonSurface else NeonMagenta,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .padding(start = 6.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .testTag("live_follow_host_button")
                                ) {
                                    TextButton(
                                        onClick = {
                                            onToggleFollowHost(
                                                activeStream.hostId,
                                                activeStream.hostName,
                                                activeStream.hostHandle
                                            )
                                        },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text(
                                            text = if (isFollowing) strings.following else strings.follow,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        // Right actions: Share + Back/End
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, strings.liveShareText(activeStream.title))
                                    }
                                    context.startActivity(
                                        Intent.createChooser(shareIntent, strings.shareChooserTitle)
                                    )
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(ObsidianBlack.copy(alpha = 0.55f))
                                    .testTag("live_share_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = strings.shareDesc,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(4.dp))

                            if (isHost && activeStream.status == "LIVE") {
                                Button(
                                    onClick = { showEndDialog = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonMagenta),
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("live_end_button")
                                ) {
                                    Text(
                                        text = strings.liveEndBtn,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                IconButton(
                                    onClick = onClose,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(ObsidianBlack.copy(alpha = 0.55f))
                                        .testTag("live_room_close_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = strings.backDesc,
                                        tint = Color.White
                                    )
                                }
                            }
                        }
                    }

                    // Status badges row (LIVE + timer + viewers + hearts + stream mode)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val mins = elapsedSeconds / 60
                        val secs = elapsedSeconds % 60
                        Surface(
                            color = NeonMagenta,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(
                                text = String.format("● %s %02d:%02d", strings.liveBadge, mins, secs),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        Surface(
                            color = ObsidianBlack.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Visibility,
                                    contentDescription = null,
                                    tint = NeonCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = formatCountArabic(activeStream.viewersCount),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }

                        Surface(
                            color = ObsidianBlack.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    tint = NeonMagenta,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = formatCountArabic(activeStream.heartsCount),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }

                        if (activeStream.micMuted && !isHost) {
                            Surface(
                                color = ObsidianBlack.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MicOff,
                                        contentDescription = null,
                                        tint = NeonMagenta,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = strings.liveHostMutedBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }

                    // Mode indicator pill (External video stream vs live camera preview)
                    Surface(
                        color = ObsidianBlack.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = if (activeStream.streamUrl.isNotBlank()) {
                                strings.liveExternalStreamBadge
                            } else {
                                strings.livePreviewModeBadge
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    PinnedMessageBanner(
                        text = activeStream.pinnedMessage,
                        isHost = isHost,
                        onClear = { onTogglePinMessage(activeStream, activeStream.pinnedMessage) }
                    )
                }

                // Floating hearts/emojis layer anchored near bottom end
                FloatingReactionsLayer(
                    reactions = floatingReactions,
                    onReactionDone = { id -> floatingReactions.removeAll { it.id == id } },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 44.dp, bottom = 150.dp)
                )

                // Live chat + reaction bar + input
                if (activeStream.status == "LIVE") {
                    LiveChatPanel(
                        messages = messages,
                        pinnedMessage = activeStream.pinnedMessage,
                        isHost = isHost,
                        currentUserId = currentUserId,
                        onPinMessage = { msg -> onTogglePinMessage(activeStream, msg.text) },
                        onDeleteMessage = { msg -> onDeleteMessage(activeStream.id, msg.id) },
                        onSendMessage = { text -> onSendMessage(activeStream, text) },
                        onSendReaction = { emoji -> onSendReaction(activeStream.id, emoji) },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }

                // Ended overlay (terminal state summary)
                if (activeStream.status == "ENDED") {
                    LiveEndedSummaryOverlay(
                        stream = activeStream,
                        elapsedSeconds = elapsedSeconds,
                        isHost = isHost,
                        onBackToLobby = onClose
                    )
                }
            }
        }
    }

    if (showEndDialog && activeStream != null) {
        AlertDialog(
            onDismissRequest = { showEndDialog = false },
            containerColor = CarbonSurface,
            titleContentColor = Color.White,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = { Text(strings.liveEndConfirmTitle) },
            text = { Text(strings.liveEndConfirmBody) },
            confirmButton = {
                Button(
                    onClick = {
                        showEndDialog = false
                        onEndBroadcast(activeStream.id)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = NeonMagenta),
                    modifier = Modifier.testTag("confirm_end_live_button")
                ) {
                    Text(strings.liveEndBtn, color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEndDialog = false }) {
                    Text(strings.cancel, color = NeonCyan)
                }
            }
        )
    }
}

@Composable
private fun HostCameraLiveLayer(
    streamId: String,
    micMuted: Boolean,
    onUpdatePreviewFrame: (streamId: String, base64Frame: String) -> Unit,
    onToggleMic: () -> Unit,
    onRequestEnd: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasPermissions by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasPermissions = result[Manifest.permission.CAMERA] == true &&
            result[Manifest.permission.RECORD_AUDIO] == true
    }

    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_FRONT) }
    var isTorchOn by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    val previewView = remember(context) { PreviewView(context) }

    LaunchedEffect(hasPermissions, lensFacing) {
        if (!hasPermissions) return@LaunchedEffect
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val selector = CameraSelector.Builder().requireLensFacing(lensFacing).build()
                provider.unbindAll()
                boundCamera = provider.bindToLifecycle(lifecycleOwner, selector, preview)
                cameraError = false
            } catch (e: Exception) {
                Log.w(LIVE_ROOM_TAG, "Host camera bind failed", e)
                cameraError = true
            }
        }, ContextCompat.getMainExecutor(context))
    }

    // Periodic low-res JPEG preview thumbnail sync so viewers see real camera frames
    LaunchedEffect(streamId, hasPermissions, cameraError) {
        if (!hasPermissions || cameraError) return@LaunchedEffect
        while (true) {
            delay(PREVIEW_FRAME_INTERVAL_MS)
            val bitmap = try {
                previewView.bitmap
            } catch (_: Exception) {
                null
            }
            if (bitmap != null) {
                val encoded = withContext(Dispatchers.IO) {
                    encodePreviewFrame(bitmap)
                }
                if (encoded != null && encoded.length <= MAX_PREVIEW_BASE64_LEN) {
                    onUpdatePreviewFrame(streamId, encoded)
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (hasPermissions && !cameraError) {
            AndroidView(
                factory = {
                    previewView.apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(NeonViolet.copy(alpha = 0.45f), ObsidianBlack, NeonMagenta.copy(alpha = 0.35f))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LiveTv,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(56.dp)
                    )
                    Text(
                        text = if (!hasPermissions) strings.grantPermissionsSubtitle else strings.cameraUnavailableError,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    if (!hasPermissions) {
                        Button(
                            onClick = {
                                permissionLauncher.launch(
                                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = NeonMagenta),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(strings.enableCameraMicBtn, color = Color.White)
                        }
                    }
                }
            }
        }

        // Right-side host control rail (switch camera, torch, mic)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp)
                .padding(bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            IconButton(
                onClick = onToggleMic,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (micMuted) NeonMagenta else ObsidianBlack.copy(alpha = 0.6f))
                    .testTag("live_mic_toggle_button")
            ) {
                Icon(
                    imageVector = if (micMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = if (micMuted) strings.liveMicOffDesc else strings.liveMicOnDesc,
                    tint = Color.White
                )
            }
            if (hasPermissions && !cameraError) {
                IconButton(
                    onClick = {
                        lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                            CameraSelector.LENS_FACING_FRONT
                        } else {
                            CameraSelector.LENS_FACING_BACK
                        }
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(ObsidianBlack.copy(alpha = 0.6f))
                        .testTag("live_switch_camera_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cameraswitch,
                        contentDescription = strings.switchCameraDesc,
                        tint = Color.White
                    )
                }
                IconButton(
                    onClick = {
                        val next = !isTorchOn
                        isTorchOn = next
                        boundCamera?.cameraControl?.enableTorch(next)
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(ObsidianBlack.copy(alpha = 0.6f))
                        .testTag("live_torch_button")
                ) {
                    Icon(
                        imageVector = if (isTorchOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                        contentDescription = strings.flashDesc,
                        tint = if (isTorchOn) NeonCyan else Color.White
                    )
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun ViewerStreamMediaLayer(
    stream: LiveStream,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    if (stream.streamUrl.isNotBlank()) {
        val context = LocalContext.current
        val lifecycleOwner = LocalLifecycleOwner.current
        val exoPlayer = remember(stream.streamUrl) {
            ExoPlayer.Builder(context)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                        .build(),
                    true
                )
                .build().apply {
                    setMediaItem(MediaItem.fromUri(Uri.parse(stream.streamUrl)))
                    repeatMode = Player.REPEAT_MODE_OFF
                    playWhenReady = true
                    prepare()
                }
        }

        DisposableEffect(lifecycleOwner, exoPlayer) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_PAUSE -> exoPlayer.pause()
                    Lifecycle.Event.ON_RESUME -> if (stream.status == "LIVE") exoPlayer.play()
                    else -> Unit
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
                exoPlayer.release()
            }
        }

        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            modifier = modifier
        )
    } else {
        val frameBitmap = remember(stream.previewFrameData) {
            decodePreviewBitmap(stream.previewFrameData)
        }
        if (frameBitmap != null) {
            Image(
                bitmap = frameBitmap,
                contentDescription = stream.title,
                contentScale = ContentScale.Crop,
                modifier = modifier
            )
        } else {
            Box(
                modifier = modifier.background(
                    Brush.verticalGradient(
                        listOf(NeonViolet.copy(alpha = 0.5f), ObsidianBlack, NeonMagenta.copy(alpha = 0.4f))
                    )
                ),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CreatorAvatar(
                        avatarUrl = stream.hostAvatarUrl,
                        displayName = stream.hostName,
                        size = 92.dp,
                        borderColor = NeonMagenta
                    )
                    Text(
                        text = strings.liveWaitingForFrame,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}

private fun encodePreviewFrame(source: Bitmap): String? {
    return try {
        val targetWidth = 270
        val scale = targetWidth.toFloat() / source.width.coerceAtLeast(1)
        val targetHeight = (source.height * scale).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(source, targetWidth, targetHeight, true)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 45, out)
        val bytes = out.toByteArray()
        if (scaled != source) scaled.recycle()
        Base64.encodeToString(bytes, Base64.NO_WRAP)
    } catch (_: Exception) {
        null
    }
}
