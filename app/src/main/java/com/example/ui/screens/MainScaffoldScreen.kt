package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.compose.runtime.rememberUpdatedState
import com.example.R
import com.example.core.AppLanguage
import com.example.core.LocalAppLanguage
import com.example.core.LocalAppStrings
import com.example.data.AiCaptionRepository
import com.example.data.CommunityRepository
import com.example.data.LiveStreamRepository
import com.example.data.SocialRepository
import com.example.core.UiState
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.ObsidianBlack
import com.example.ui.viewmodel.CommunityViewModel
import com.example.ui.viewmodel.FeedViewModel
import com.example.ui.viewmodel.LiveViewModel
import com.example.ui.viewmodel.StudioViewModel
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.serialization.Serializable

@Serializable data object FeedRoute
@Serializable data object ExploreRoute
@Serializable data object StudioRoute
@Serializable data object ProfileRoute
@Serializable data class LiveLobbyRoute(val openSetup: Boolean = false)
@Serializable data class LiveRoomRoute(val streamId: String)
@Serializable data object NotificationsRoute
@Serializable data object InboxRoute
@Serializable data class DirectChatRoute(
    val otherUserId: String,
    val otherName: String = "",
    val otherAvatar: String = ""
)
@Serializable data class CreatorProfileRoute(
    val creatorId: String,
    val creatorName: String = "",
    val creatorHandle: String = "",
    val creatorAvatarUrl: String = ""
)

@Composable
fun MainScaffoldScreen(
    currentUserId: String,
    onSelectLanguage: (AppLanguage) -> Unit = {}
) {
    val currentLanguage = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val latestLanguage by rememberUpdatedState(currentLanguage)
    val feedViewModel: FeedViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                FeedViewModel(
                    repository = SocialRepository(db),
                    currentUserId = currentUserId,
                    languageProvider = { latestLanguage }
                )
            }
        }
    )

    val studioViewModel: StudioViewModel = viewModel(
        key = "studio_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                StudioViewModel(
                    socialRepository = SocialRepository(db),
                    aiCaptionRepository = AiCaptionRepository(),
                    languageProvider = { latestLanguage }
                )
            }
        }
    )

    val liveViewModel: LiveViewModel = viewModel(
        key = "live_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                LiveViewModel(
                    repository = LiveStreamRepository(db),
                    currentUserId = currentUserId,
                    languageProvider = { latestLanguage }
                )
            }
        }
    )

    val communityViewModel: CommunityViewModel = viewModel(
        key = "community_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                CommunityViewModel(
                    repository = CommunityRepository(db),
                    currentUserId = currentUserId,
                    languageProvider = { latestLanguage }
                )
            }
        }
    )

    val userProfile by feedViewModel.userProfile.collectAsStateWithLifecycle()
    val publicVideosState by feedViewModel.publicVideosState.collectAsStateWithLifecycle()
    val myVideosState by feedViewModel.myVideosState.collectAsStateWithLifecycle()
    val followingIds by feedViewModel.followingIds.collectAsStateWithLifecycle()
    val likedVideoIds by feedViewModel.likedVideoIds.collectAsStateWithLifecycle()
    val selectedVideoForComments by feedViewModel.selectedVideoForComments.collectAsStateWithLifecycle()
    val commentsState by feedViewModel.commentsState.collectAsStateWithLifecycle()
    val actionMessage by feedViewModel.actionMessage.collectAsStateWithLifecycle()

    val savedVideoIds by communityViewModel.savedVideoIds.collectAsStateWithLifecycle()
    val blockedUsers by communityViewModel.blockedUsers.collectAsStateWithLifecycle()
    val blockedUserIds = remember(blockedUsers) { blockedUsers.map { it.targetUserId }.toSet() }
    val notificationsState by communityViewModel.notificationsState.collectAsStateWithLifecycle()
    val unreadNotifCount = remember(notificationsState) {
        (notificationsState as? UiState.Success)?.data?.count { !it.readState } ?: 0
    }
    val conversationsState by communityViewModel.conversationsState.collectAsStateWithLifecycle()
    val directMessagesState by communityViewModel.directMessagesState.collectAsStateWithLifecycle()
    val communityActionMessage by communityViewModel.actionMessage.collectAsStateWithLifecycle()

    val activeLiveStreamsState by liveViewModel.activeStreamsState.collectAsStateWithLifecycle()
    val currentLiveStreamState by liveViewModel.currentStreamState.collectAsStateWithLifecycle()
    val liveMessagesState by liveViewModel.messagesState.collectAsStateWithLifecycle()
    val isStartingLive by liveViewModel.isStarting.collectAsStateWithLifecycle()
    val liveActionMessage by liveViewModel.actionMessage.collectAsStateWithLifecycle()
    val activeLiveCount = (activeLiveStreamsState as? UiState.Success)?.data?.size ?: 0

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = navBackStackEntry?.destination
    val hideBottomBar = currentDest?.hasRoute<StudioRoute>() == true ||
        currentDest?.hasRoute<LiveLobbyRoute>() == true ||
        currentDest?.hasRoute<LiveRoomRoute>() == true ||
        currentDest?.hasRoute<NotificationsRoute>() == true ||
        currentDest?.hasRoute<InboxRoute>() == true ||
        currentDest?.hasRoute<DirectChatRoute>() == true ||
        currentDest?.hasRoute<CreatorProfileRoute>() == true

    val snackbarHostState = remember { SnackbarHostState() }
    var focusVideoId by remember { mutableStateOf<String?>(null) }
    var pendingOpenLiveSetup by remember { mutableStateOf(false) }

    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            feedViewModel.clearActionMessage()
        }
    }

    LaunchedEffect(liveActionMessage) {
        val msg = liveActionMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            liveViewModel.clearActionMessage()
        }
    }

    LaunchedEffect(communityActionMessage) {
        val msg = communityActionMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            communityViewModel.clearActionMessage()
        }
    }

    Scaffold(
        containerColor = ObsidianBlack,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (!hideBottomBar) {
                NabdBottomBar(
                    isFeedSelected = currentDest?.hasRoute<FeedRoute>() == true,
                    isExploreSelected = currentDest?.hasRoute<ExploreRoute>() == true,
                    isProfileSelected = currentDest?.hasRoute<ProfileRoute>() == true,
                    onSelectFeed = {
                        navController.navigate(FeedRoute) {
                            popUpTo(FeedRoute) { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    onSelectExplore = {
                        navController.navigate(ExploreRoute) {
                            popUpTo(FeedRoute)
                            launchSingleTop = true
                        }
                    },
                    onSelectStudio = {
                        navController.navigate(StudioRoute) {
                            launchSingleTop = true
                        }
                    },
                    onSelectProfile = {
                        navController.navigate(ProfileRoute) {
                            popUpTo(FeedRoute)
                            launchSingleTop = true
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = FeedRoute
            ) {
                composable<FeedRoute> {
                    FeedScreen(
                        videosState = publicVideosState,
                        followingIds = followingIds,
                        likedVideoIds = likedVideoIds,
                        savedVideoIds = savedVideoIds,
                        blockedUserIds = blockedUserIds,
                        currentUserId = currentUserId,
                        initialFocusVideoId = focusVideoId,
                        selectedVideoForComments = selectedVideoForComments,
                        commentsState = commentsState,
                        onToggleLike = { video ->
                            val wasLiked = video.id in likedVideoIds
                            feedViewModel.toggleLike(video)
                            if (!wasLiked && video.creatorId != currentUserId) {
                                communityViewModel.sendNotification(
                                    recipientId = video.creatorId,
                                    actorProfile = userProfile,
                                    type = "LIKE",
                                    targetId = video.id,
                                    previewText = video.caption.take(80)
                                )
                            }
                        },
                        onToggleSave = { video -> communityViewModel.toggleSaveVideo(video.id) },
                        onToggleFollow = { video ->
                            val wasFollowing = video.creatorId in followingIds
                            feedViewModel.toggleFollow(video)
                            if (!wasFollowing && video.creatorId != currentUserId) {
                                communityViewModel.sendNotification(
                                    recipientId = video.creatorId,
                                    actorProfile = userProfile,
                                    type = "FOLLOW",
                                    targetId = currentUserId
                                )
                            }
                        },
                        onOpenComments = { feedViewModel.openComments(it) },
                        onCloseComments = { feedViewModel.closeComments() },
                        onSendComment = { text ->
                            val target = selectedVideoForComments
                            feedViewModel.sendComment(text)
                            if (target != null && target.creatorId != currentUserId) {
                                communityViewModel.sendNotification(
                                    recipientId = target.creatorId,
                                    actorProfile = userProfile,
                                    type = "COMMENT",
                                    targetId = target.id,
                                    previewText = text.take(100)
                                )
                            }
                        },
                        onRecordShare = { feedViewModel.recordShare(it) },
                        onOpenCreatorProfile = { video ->
                            navController.navigate(
                                CreatorProfileRoute(
                                    creatorId = video.creatorId,
                                    creatorName = video.creatorName,
                                    creatorHandle = video.creatorHandle,
                                    creatorAvatarUrl = video.creatorAvatarUrl
                                )
                            )
                        },
                        onReportVideo = { video, reason, details ->
                            communityViewModel.submitReport("VIDEO", video.id, reason, details)
                        },
                        onOpenStudio = { navController.navigate(StudioRoute) },
                        onOpenLive = {
                            navController.navigate(LiveLobbyRoute(openSetup = false)) {
                                launchSingleTop = true
                            }
                        },
                        activeLiveCount = activeLiveCount,
                        onClearFocusVideo = { focusVideoId = null }
                    )
                }

                composable<ExploreRoute> {
                    ExploreScreen(
                        videosState = publicVideosState,
                        blockedUserIds = blockedUserIds,
                        onOpenVideoInFeed = { videoId ->
                            focusVideoId = videoId
                            navController.navigate(FeedRoute) {
                                popUpTo(FeedRoute) { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        onOpenStudio = { navController.navigate(StudioRoute) }
                    )
                }

                composable<StudioRoute> {
                    StudioScreen(
                        viewModel = studioViewModel,
                        userProfile = userProfile,
                        onClose = { navController.popBackStack() },
                        onGoLive = {
                            pendingOpenLiveSetup = true
                            navController.navigate(LiveLobbyRoute(openSetup = true)) {
                                launchSingleTop = true
                            }
                        },
                        onPublishedSuccess = {
                            navController.navigate(FeedRoute) {
                                popUpTo(FeedRoute) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    )
                }

                composable<LiveLobbyRoute> {
                    LiveLobbyScreen(
                        streamsState = activeLiveStreamsState,
                        userProfile = userProfile,
                        isStarting = isStartingLive,
                        openSetupInitially = pendingOpenLiveSetup,
                        onConsumeInitialSetup = { pendingOpenLiveSetup = false },
                        onStartBroadcast = { title, category, streamUrl ->
                            liveViewModel.startBroadcast(
                                hostProfile = userProfile,
                                title = title,
                                category = category,
                                streamUrl = streamUrl,
                                onStarted = { streamId ->
                                    navController.navigate(LiveRoomRoute(streamId = streamId)) {
                                        launchSingleTop = true
                                    }
                                }
                            )
                        },
                        onJoinStream = { streamId ->
                            liveViewModel.openRoom(streamId)
                            navController.navigate(LiveRoomRoute(streamId = streamId)) {
                                launchSingleTop = true
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable<LiveRoomRoute> { entry ->
                    val routeStreamId = try {
                        entry.toRoute<LiveRoomRoute>().streamId
                    } catch (_: Exception) {
                        entry.arguments?.getString("streamId").orEmpty()
                    }
                    val activeId by liveViewModel.activeStreamId.collectAsStateWithLifecycle()
                    val streamId = routeStreamId.ifBlank { activeId.orEmpty() }
                    LaunchedEffect(streamId) {
                        if (streamId.isNotBlank()) {
                            liveViewModel.openRoom(streamId)
                        }
                    }
                    LiveRoomScreen(
                        streamId = streamId,
                        streamState = currentLiveStreamState,
                        messagesState = liveMessagesState,
                        currentUserId = currentUserId,
                        currentDisplayName = userProfile?.displayName?.ifBlank { strings.defaultCreatorName }
                            ?: strings.defaultCreatorName,
                        followingIds = followingIds,
                        onToggleFollowHost = { hostId, hostName, hostHandle ->
                            feedViewModel.toggleFollowUser(hostId, hostName, hostHandle)
                        },
                        onUpdatePreviewFrame = { id, frame -> liveViewModel.updatePreviewFrame(id, frame) },
                        onToggleMicMuted = { stream -> liveViewModel.toggleMicMuted(stream) },
                        onTogglePinMessage = { stream, text -> liveViewModel.togglePinMessage(stream, text) },
                        onEndBroadcast = { id -> liveViewModel.endBroadcast(id) },
                        onJoinAsViewer = { id, name -> liveViewModel.joinAsViewer(id, name) },
                        onLeaveAsViewer = { id -> liveViewModel.leaveAsViewer(id) },
                        onSendMessage = { stream, text ->
                            liveViewModel.sendMessage(stream, userProfile, text)
                        },
                        onDeleteMessage = { id, msgId -> liveViewModel.deleteMessage(id, msgId) },
                        onSendReaction = { id, emoji -> liveViewModel.sendReaction(id, emoji) },
                        onClose = {
                            liveViewModel.closeRoom()
                            navController.popBackStack()
                        }
                    )
                }

                composable<NotificationsRoute> {
                    NotificationsScreen(
                        notificationsState = notificationsState,
                        onNotificationClick = { item ->
                            if (!item.readState) communityViewModel.markNotificationRead(item.id)
                            when (item.type) {
                                "LIKE", "COMMENT" -> if (item.targetId.isNotBlank()) {
                                    focusVideoId = item.targetId
                                    navController.navigate(FeedRoute) {
                                        popUpTo(FeedRoute) { inclusive = false }
                                        launchSingleTop = true
                                    }
                                }
                                "FOLLOW" -> if (item.actorId.isNotBlank()) {
                                    navController.navigate(
                                        CreatorProfileRoute(
                                            creatorId = item.actorId,
                                            creatorName = item.actorName,
                                            creatorAvatarUrl = item.actorAvatarUrl
                                        )
                                    )
                                }
                                "MESSAGE" -> if (item.actorId.isNotBlank()) {
                                    navController.navigate(
                                        DirectChatRoute(
                                            otherUserId = item.actorId,
                                            otherName = item.actorName,
                                            otherAvatar = item.actorAvatarUrl
                                        )
                                    )
                                }
                                "LIVE" -> if (item.targetId.isNotBlank()) {
                                    liveViewModel.openRoom(item.targetId)
                                    navController.navigate(LiveRoomRoute(item.targetId))
                                }
                            }
                        },
                        onMarkAllRead = { communityViewModel.markAllRead() },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable<InboxRoute> {
                    ConversationsInboxScreen(
                        conversationsState = conversationsState,
                        currentUserId = currentUserId,
                        onOpenConversation = { otherId, otherName, otherAvatar ->
                            navController.navigate(
                                DirectChatRoute(otherId, otherName, otherAvatar)
                            )
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable<DirectChatRoute> { entry ->
                    val route = entry.toRoute<DirectChatRoute>()
                    val convId = remember(route.otherUserId) {
                        communityViewModel.conversationIdFor(route.otherUserId)
                    }
                    LaunchedEffect(convId) {
                        communityViewModel.openConversation(convId)
                    }
                    DirectChatScreen(
                        otherUserId = route.otherUserId,
                        otherName = route.otherName,
                        otherAvatar = route.otherAvatar,
                        currentUserId = currentUserId,
                        messagesState = directMessagesState,
                        onSendMessage = { text ->
                            communityViewModel.sendDirectMessage(
                                myProfile = userProfile,
                                otherUserId = route.otherUserId,
                                otherName = route.otherName,
                                otherAvatar = route.otherAvatar,
                                text = text
                            )
                        },
                        onOpenCreatorProfile = {
                            navController.navigate(
                                CreatorProfileRoute(
                                    creatorId = route.otherUserId,
                                    creatorName = route.otherName,
                                    creatorAvatarUrl = route.otherAvatar
                                )
                            )
                        },
                        onBack = {
                            communityViewModel.closeConversation()
                            navController.popBackStack()
                        }
                    )
                }

                composable<CreatorProfileRoute> { entry ->
                    val route = entry.toRoute<CreatorProfileRoute>()
                    val isFollowing = route.creatorId in followingIds
                    val isBlocked = route.creatorId in blockedUserIds
                    CreatorProfileScreen(
                        creatorId = route.creatorId,
                        creatorName = route.creatorName,
                        creatorHandle = route.creatorHandle,
                        creatorAvatarUrl = route.creatorAvatarUrl,
                        isSelf = route.creatorId == currentUserId,
                        isFollowing = isFollowing,
                        isBlocked = isBlocked,
                        publicVideosState = publicVideosState,
                        onToggleFollow = {
                            feedViewModel.toggleFollowUser(route.creatorId, route.creatorName, route.creatorHandle)
                            if (!isFollowing && route.creatorId != currentUserId) {
                                communityViewModel.sendNotification(
                                    recipientId = route.creatorId,
                                    actorProfile = userProfile,
                                    type = "FOLLOW",
                                    targetId = currentUserId
                                )
                            }
                        },
                        onMessageClick = {
                            navController.navigate(
                                DirectChatRoute(
                                    otherUserId = route.creatorId,
                                    otherName = route.creatorName,
                                    otherAvatar = route.creatorAvatarUrl
                                )
                            )
                        },
                        onOpenVideoInFeed = { videoId ->
                            focusVideoId = videoId
                            navController.navigate(FeedRoute) {
                                popUpTo(FeedRoute) { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        onReportUser = { reason, details ->
                            communityViewModel.submitReport("USER", route.creatorId, reason, details)
                        },
                        onToggleBlock = {
                            if (isBlocked) {
                                communityViewModel.unblockUser(route.creatorId)
                            } else {
                                communityViewModel.blockUser(route.creatorId, route.creatorName) {
                                    navController.popBackStack()
                                }
                            }
                        },
                        onBack = { navController.popBackStack() }
                    )
                }

                composable<ProfileRoute> {
                    ProfileScreen(
                        userProfile = userProfile,
                        myVideosState = myVideosState,
                        publicVideosState = publicVideosState,
                        likedVideoIds = likedVideoIds,
                        savedVideoIds = savedVideoIds,
                        unreadNotificationsCount = unreadNotifCount,
                        blockedUsers = blockedUsers,
                        onUnblockUser = { communityViewModel.unblockUser(it) },
                        onOpenNotifications = { navController.navigate(NotificationsRoute) },
                        onOpenMessages = { navController.navigate(InboxRoute) },
                        onUpdateProfile = { name, handle, bio ->
                            feedViewModel.updateProfile(name, handle, bio)
                        },
                        onToggleVisibility = { feedViewModel.toggleVideoVisibility(it) },
                        onDeleteVideo = { feedViewModel.deleteVideo(it) },
                        onOpenVideoInFeed = { videoId ->
                            focusVideoId = videoId
                            navController.navigate(FeedRoute) {
                                popUpTo(FeedRoute) { inclusive = false }
                                launchSingleTop = true
                            }
                        },
                        onOpenStudio = { navController.navigate(StudioRoute) },
                        onSelectLanguage = onSelectLanguage
                    )
                }
            }
        }
    }
}

@Composable
private fun NabdBottomBar(
    isFeedSelected: Boolean,
    isExploreSelected: Boolean,
    isProfileSelected: Boolean,
    onSelectFeed: () -> Unit,
    onSelectExplore: () -> Unit,
    onSelectStudio: () -> Unit,
    onSelectProfile: () -> Unit
) {
    val strings = LocalAppStrings.current
    NavigationBar(
        containerColor = CarbonSurface,
        contentColor = Color.White,
        windowInsets = WindowInsets.navigationBars
    ) {
        NavigationBarItem(
            selected = isFeedSelected,
            onClick = onSelectFeed,
            icon = {
                Icon(
                    imageVector = if (isFeedSelected) Icons.Rounded.Home else Icons.Outlined.Home,
                    contentDescription = strings.navFeed
                )
            },
            label = { Text(strings.navFeed) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = NeonCyan,
                selectedTextColor = NeonCyan,
                indicatorColor = NeonCyan.copy(alpha = 0.14f)
            ),
            modifier = Modifier.testTag("nav_feed")
        )

        NavigationBarItem(
            selected = isExploreSelected,
            onClick = onSelectExplore,
            icon = {
                Icon(
                    imageVector = if (isExploreSelected) Icons.Rounded.Explore else Icons.Outlined.Explore,
                    contentDescription = strings.navExplore
                )
            },
            label = { Text(strings.navExplore) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = NeonCyan,
                selectedTextColor = NeonCyan,
                indicatorColor = NeonCyan.copy(alpha = 0.14f)
            ),
            modifier = Modifier.testTag("nav_explore")
        )

        // Center neon Create (+) pill
        Box(
            modifier = Modifier
                .weight(1f)
                .height(56.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(54.dp)
                    .height(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.horizontalGradient(listOf(NeonCyan, NeonMagenta))
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .clickable(onClick = onSelectStudio)
                    .testTag("nav_studio"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = strings.navStudio,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        NavigationBarItem(
            selected = isProfileSelected,
            onClick = onSelectProfile,
            icon = {
                Icon(
                    imageVector = if (isProfileSelected) Icons.Rounded.Person else Icons.Outlined.Person,
                    contentDescription = strings.navProfile
                )
            },
            label = { Text(strings.navProfile) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = NeonMagenta,
                selectedTextColor = NeonMagenta,
                indicatorColor = NeonMagenta.copy(alpha = 0.14f)
            ),
            modifier = Modifier.testTag("nav_profile")
        )
    }
}
