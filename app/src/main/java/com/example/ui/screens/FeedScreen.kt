package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.core.LocalAppLanguage
import com.example.core.LocalAppStrings
import com.example.core.UiState
import com.example.data.VideoEditorEngine
import com.example.model.MusicTrackPreset
import com.example.model.VideoComment
import com.example.model.VideoFilterPreset
import com.example.model.VideoPost
import com.example.ui.components.CreatorAvatar
import com.example.ui.components.NabdEmptyState
import com.example.ui.components.formatCountArabic
import com.example.ui.theme.CarbonOutline
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CarbonSurfaceElevated
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.ObsidianBlack
import kotlinx.coroutines.delay

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    videosState: UiState<List<VideoPost>>,
    followingIds: Set<String>,
    likedVideoIds: Set<String>,
    savedVideoIds: Set<String> = emptySet(),
    blockedUserIds: Set<String> = emptySet(),
    currentUserId: String,
    initialFocusVideoId: String?,
    selectedVideoForComments: VideoPost?,
    commentsState: UiState<List<VideoComment>>,
    onToggleLike: (VideoPost) -> Unit,
    onToggleSave: (VideoPost) -> Unit = {},
    onToggleFollow: (VideoPost) -> Unit,
    onOpenComments: (VideoPost) -> Unit,
    onCloseComments: () -> Unit,
    onSendComment: (String) -> Unit,
    onRecordShare: (String) -> Unit,
    onOpenCreatorProfile: (VideoPost) -> Unit = {},
    onReportVideo: (VideoPost, String, String) -> Unit = { _, _, _ -> },
    onOpenStudio: () -> Unit,
    onOpenLive: () -> Unit = {},
    activeLiveCount: Int = 0,
    onClearFocusVideo: () -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = For You, 1 = Following
    var isMuted by remember { mutableStateOf(false) }
    var videoToReport by remember { mutableStateOf<VideoPost?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        when (videosState) {
            is UiState.Loading -> {
                CircularProgressIndicator(
                    color = NeonMagenta,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            is UiState.Error -> {
                NabdEmptyState(
                    title = strings.feedLoadError,
                    subtitle = videosState.message,
                    actionLabel = strings.retry,
                    onAction = onOpenStudio,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
            is UiState.Success -> {
                val filteredVideos = remember(videosState.data, selectedTab, followingIds, blockedUserIds) {
                    val visible = videosState.data.filter { it.creatorId !in blockedUserIds }
                    if (selectedTab == 1) {
                        visible.filter { it.creatorId in followingIds }
                    } else {
                        visible
                    }
                }

                if (filteredVideos.isEmpty()) {
                    NabdEmptyState(
                        title = if (selectedTab == 1) strings.emptyFollowingTitle else strings.emptyFeedTitle,
                        subtitle = if (selectedTab == 1) {
                            strings.emptyFollowingSubtitle
                        } else {
                            strings.emptyFeedSubtitle
                        },
                        actionLabel = if (selectedTab == 1) strings.showForYouTab else strings.createVideoNow,
                        onAction = {
                            if (selectedTab == 1) selectedTab = 0 else onOpenStudio()
                        },
                        modifier = Modifier.align(Alignment.Center)
                    )
                } else {
                    val pagerState = rememberPagerState(pageCount = { filteredVideos.size })

                    LaunchedEffect(initialFocusVideoId, filteredVideos) {
                        if (initialFocusVideoId != null) {
                            val idx = filteredVideos.indexOfFirst { it.id == initialFocusVideoId }
                            if (idx >= 0) {
                                pagerState.scrollToPage(idx)
                            }
                            onClearFocusVideo()
                        }
                    }

                    VerticalPager(
                        state = pagerState,
                        modifier = Modifier.fillMaxSize(),
                        key = { index -> filteredVideos[index].id }
                    ) { page ->
                        val video = filteredVideos[page]
                        val isActive = pagerState.currentPage == page && selectedVideoForComments == null
                        VideoReelPage(
                            video = video,
                            isActive = isActive,
                            isMuted = isMuted,
                            isLiked = video.id in likedVideoIds,
                            isSaved = video.id in savedVideoIds,
                            isFollowing = video.creatorId in followingIds,
                            isOwnVideo = video.creatorId == currentUserId,
                            onToggleMute = { isMuted = !isMuted },
                            onToggleLike = { onToggleLike(video) },
                            onToggleSave = { onToggleSave(video) },
                            onToggleFollow = { onToggleFollow(video) },
                            onOpenComments = { onOpenComments(video) },
                            onOpenCreator = { onOpenCreatorProfile(video) },
                            onReport = { videoToReport = video },
                            onShare = { onRecordShare(video.id) }
                        )
                    }
                }
            }
        }

        // Top floating tab bar (مباشر + لك / أتابعه)
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 10.dp, start = 14.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Glowing LIVE entry pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(22.dp))
                    .background(NeonMagenta.copy(alpha = 0.9f))
                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                    .clickable(onClick = onOpenLive)
                    .minimumInteractiveComponentSize()
                    .padding(horizontal = 12.dp, vertical = 7.dp)
                    .testTag("feed_live_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Sensors,
                    contentDescription = strings.liveTitle,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = if (activeLiveCount > 0) {
                        "${strings.liveBadge} ($activeLiveCount)"
                    } else {
                        strings.liveBadge
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(ObsidianBlack.copy(alpha = 0.55f))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(24.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FeedTopTab(
                    label = strings.tabForYou,
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    modifier = Modifier.testTag("tab_for_you")
                )
                FeedTopTab(
                    label = strings.tabFollowing,
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    modifier = Modifier.testTag("tab_following")
                )
            }

            Spacer(modifier = Modifier.width(48.dp))
        }
    }

    if (selectedVideoForComments != null) {
        CommentsBottomSheet(
            video = selectedVideoForComments,
            commentsState = commentsState,
            onDismiss = onCloseComments,
            onSendComment = onSendComment
        )
    }

    videoToReport?.let { target ->
        ReportContentDialog(
            onDismiss = { videoToReport = null },
            onSubmit = { reason, details ->
                videoToReport = null
                onReportVideo(target, reason, details)
            }
        )
    }
}

@Composable
private fun FeedTopTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.65f),
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
        Spacer(modifier = Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .width(24.dp)
                .height(3.dp)
                .clip(CircleShape)
                .background(if (selected) NeonCyan else Color.Transparent)
        )
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoReelPage(
    video: VideoPost,
    isActive: Boolean,
    isMuted: Boolean,
    isLiked: Boolean,
    isSaved: Boolean = false,
    isFollowing: Boolean,
    isOwnVideo: Boolean,
    onToggleMute: () -> Unit,
    onToggleLike: () -> Unit,
    onToggleSave: () -> Unit = {},
    onToggleFollow: () -> Unit,
    onOpenComments: () -> Unit,
    onOpenCreator: () -> Unit = {},
    onReport: () -> Unit = {},
    onShare: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var isManuallyPaused by remember(video.id) { mutableStateOf(false) }
    var showHeartBurst by remember { mutableStateOf(false) }

    val player = remember(video.id) {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        ExoPlayer.Builder(context).build().apply {
            setAudioAttributes(audioAttributes, true)
            repeatMode = Player.REPEAT_MODE_ONE
            volume = if (isMuted) 0f else 1f
            setMediaItem(MediaItem.fromUri(Uri.parse(video.videoUri)))
            // Apply live GPU filter effects if this is a streamed clip not already baked locally
            if (!video.videoUri.startsWith("file://")) {
                val preset = VideoFilterPreset.fromId(video.filterId)
                val fx = VideoEditorEngine.buildFilterEffects(preset)
                if (fx.isNotEmpty()) {
                    setVideoEffects(fx)
                }
            }
            playbackParameters = PlaybackParameters(video.playbackSpeed.toFloat().coerceIn(0.5f, 2.0f))
            prepare()
        }
    }

    LaunchedEffect(isActive, isManuallyPaused, isMuted) {
        player.volume = if (isMuted) 0f else 1f
        player.playWhenReady = isActive && !isManuallyPaused
    }

    LaunchedEffect(showHeartBurst) {
        if (showHeartBurst) {
            delay(750L)
            showHeartBurst = false
        }
    }

    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                player.playWhenReady = false
            } else if (event == Lifecycle.Event.ON_RESUME && isActive && !isManuallyPaused) {
                player.volume = if (isMuted) 0f else 1f
                player.playWhenReady = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.release()
        }
    }

    val likeScale by animateFloatAsState(
        targetValue = if (isLiked) 1.18f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "likeScale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .pointerInput(video.id, isLiked) {
                detectTapGestures(
                    onTap = { isManuallyPaused = !isManuallyPaused },
                    onDoubleTap = {
                        showHeartBurst = true
                        if (!isLiked) onToggleLike()
                    }
                )
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Subtle top/bottom cinematic vignette for crisp legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to ObsidianBlack.copy(alpha = 0.42f),
                        0.3f to Color.Transparent,
                        0.62f to Color.Transparent,
                        1f to ObsidianBlack.copy(alpha = 0.88f)
                    )
                )
        )

        // Overlay text badge (for remote streamed presets)
        if (video.overlayText.isNotBlank() && !video.videoUri.startsWith("file://")) {
            Surface(
                color = ObsidianBlack.copy(alpha = 0.65f),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 74.dp)
                    .border(1.dp, NeonCyan.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
            ) {
                Text(
                    text = video.overlayText,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }

        // Pause indicator
        AnimatedVisibility(
            visible = isManuallyPaused,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(ObsidianBlack.copy(alpha = 0.55f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = strings.playDesc,
                    tint = Color.White,
                    modifier = Modifier.size(40.dp)
                )
            }
        }

        // Double-tap heart burst
        AnimatedVisibility(
            visible = showHeartBurst,
            enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
            exit = scaleOut() + fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = null,
                tint = NeonMagenta,
                modifier = Modifier.size(110.dp)
            )
        }

        // Side engagement column
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Creator avatar + Follow pill
            Box(contentAlignment = Alignment.BottomCenter) {
                Box(modifier = Modifier.clickable(onClick = onOpenCreator)) {
                    CreatorAvatar(
                        avatarUrl = video.creatorAvatarUrl,
                        displayName = video.creatorName,
                        size = 50.dp,
                        borderColor = NeonMagenta
                    )
                }
                if (!isOwnVideo) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (isFollowing) NeonCyan else NeonMagenta)
                            .clickable(onClick = onToggleFollow)
                            .testTag("follow_button_${video.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFollowing) Icons.Rounded.Check else Icons.Rounded.Add,
                            contentDescription = if (isFollowing) strings.following else strings.follow,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // Like
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onToggleLike,
                    modifier = Modifier.testTag("like_button_${video.id}")
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = strings.likeDesc,
                        tint = if (isLiked) NeonMagenta else Color.White,
                        modifier = Modifier.size((32 * likeScale).dp)
                    )
                }
                Text(
                    text = formatCountArabic(video.likesCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }

            // Comment
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = onOpenComments,
                    modifier = Modifier.testTag("comment_button_${video.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ChatBubbleOutline,
                        contentDescription = strings.commentsDesc,
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Text(
                    text = formatCountArabic(video.commentsCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }

            // Share
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(
                    onClick = {
                        onShare()
                        val shareText = strings.shareMessageFormat(video.caption)
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(Intent.createChooser(intent, strings.shareChooserTitle))
                    },
                    modifier = Modifier.testTag("share_button_${video.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = strings.shareDesc,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Text(
                    text = formatCountArabic(video.sharesCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }

            // Bookmark (Save)
            IconButton(
                onClick = onToggleSave,
                modifier = Modifier.size(48.dp).testTag("save_button_${video.id}")
            ) {
                Icon(
                    imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    contentDescription = if (isSaved) strings.unsaveVideoDesc else strings.saveVideoDesc,
                    tint = if (isSaved) NeonCyan else Color.White,
                    modifier = Modifier.size(28.dp)
                )
            }

            // Report (for other creators' videos)
            if (!isOwnVideo) {
                IconButton(
                    onClick = onReport,
                    modifier = Modifier.size(48.dp).testTag("report_button_${video.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = strings.reportBtn,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Mute/Unmute
            IconButton(
                onClick = onToggleMute,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(ObsidianBlack.copy(alpha = 0.55f))
            ) {
                Icon(
                    imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = if (isMuted) strings.unmuteDesc else strings.muteDesc,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            // Music cover disc
            Image(
                painter = painterResource(id = R.drawable.img_music_cover),
                contentDescription = video.musicTitle,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .border(1.5.dp, NeonCyan.copy(alpha = 0.7f), CircleShape)
            )
        }

        // Bottom caption & creator info
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.78f)
                .padding(start = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onOpenCreator)
            ) {
                Text(
                    text = video.creatorName,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    color = NeonCyan.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = VideoFilterPreset.fromId(video.filterId).label(currentLanguage),
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            if (video.caption.isNotBlank()) {
                Text(
                    text = video.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.94f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (video.hashtags.isNotEmpty()) {
                Text(
                    text = video.hashtags.joinToString(" ") { "#$it" },
                    style = MaterialTheme.typography.labelLarge,
                    color = NeonCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                val resolvedMusic = if (video.musicTitle.isBlank()) {
                    strings.originalAudioWithCreator(video.creatorHandle)
                } else {
                    val presetTrack = MusicTrackPreset.fromTitle(video.musicTitle)
                    if (presetTrack != MusicTrackPreset.NONE) {
                        presetTrack.title(currentLanguage)
                    } else {
                        video.musicTitle
                    }
                }
                Text(
                    text = resolvedMusic,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsBottomSheet(
    video: VideoPost,
    commentsState: UiState<List<VideoComment>>,
    onDismiss: () -> Unit,
    onSendComment: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var commentText by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = CarbonSurface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(440.dp)
                .padding(horizontal = 16.dp)
        ) {
            Text(
                text = "${strings.commentsTitle} (${formatCountArabic(video.commentsCount)})",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                modifier = Modifier.padding(bottom = 12.dp)
            )
            HorizontalDivider(color = CarbonOutline)

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (commentsState) {
                    is UiState.Loading -> {
                        CircularProgressIndicator(
                            color = NeonCyan,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    is UiState.Error -> {
                        Text(
                            text = commentsState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    is UiState.Success -> {
                        if (commentsState.data.isEmpty()) {
                            Text(
                                text = strings.noCommentsYet,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 12.dp)
                            ) {
                                items(commentsState.data, key = { it.id }) { comment ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        CreatorAvatar(
                                            avatarUrl = comment.authorAvatarUrl,
                                            displayName = comment.authorName,
                                            size = 36.dp,
                                            borderColor = NeonCyan
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(CarbonSurfaceElevated)
                                                .padding(10.dp)
                                        ) {
                                            Text(
                                                text = comment.authorName,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = NeonCyan
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = comment.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = CarbonOutline)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { if (it.length <= 400) commentText = it },
                    placeholder = { Text(strings.addCommentHint) },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = CarbonOutline,
                        focusedContainerColor = CarbonSurfaceElevated,
                        unfocusedContainerColor = CarbonSurfaceElevated
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("comment_input")
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        if (commentText.isNotBlank()) {
                            onSendComment(commentText)
                            commentText = ""
                        }
                    },
                    enabled = commentText.isNotBlank(),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (commentText.isNotBlank()) NeonMagenta else CarbonSurfaceElevated
                        )
                        .testTag("send_comment_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = strings.send,
                        tint = Color.White
                    )
                }
            }
        }
    }
}
