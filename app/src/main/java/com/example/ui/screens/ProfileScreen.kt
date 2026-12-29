package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.signOutUser
import com.example.core.AppLanguage
import com.example.core.LocalAppLanguage
import com.example.core.LocalAppStrings
import com.example.core.UiState
import com.example.model.UserProfile
import com.example.model.VideoPost
import com.example.ui.components.CreatorAvatar
import com.example.ui.components.LanguageSwitchPill
import com.example.ui.components.NabdEmptyState
import com.example.ui.components.VideoThumbnailArt
import com.example.ui.components.formatCountArabic
import com.example.ui.theme.CarbonOutline
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CarbonSurfaceElevated
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.ObsidianBlack

@Composable
fun ProfileScreen(
    userProfile: UserProfile?,
    myVideosState: UiState<List<VideoPost>>,
    publicVideosState: UiState<List<VideoPost>>,
    likedVideoIds: Set<String>,
    savedVideoIds: Set<String> = emptySet(),
    unreadNotificationsCount: Int = 0,
    blockedUsers: List<com.example.model.BlockedUser> = emptyList(),
    onUnblockUser: (String) -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenMessages: () -> Unit = {},
    onUpdateProfile: (String, String, String) -> Unit,
    onToggleVisibility: (VideoPost) -> Unit,
    onDeleteVideo: (String) -> Unit,
    onOpenVideoInFeed: (String) -> Unit,
    onOpenStudio: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit = {}
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showBlockedDialog by remember { mutableStateOf(false) }
    var videoToDelete by remember { mutableStateOf<VideoPost?>(null) }

    val myVideos = (myVideosState as? UiState.Success)?.data.orEmpty()
    val likedVideos = remember(publicVideosState, likedVideoIds) {
        (publicVideosState as? UiState.Success)?.data
            ?.filter { it.id in likedVideoIds }
            .orEmpty()
    }
    val savedVideos = remember(publicVideosState, savedVideoIds) {
        (publicVideosState as? UiState.Success)?.data
            ?.filter { it.id in savedVideoIds }
            .orEmpty()
    }
    val totalLikesReceived = remember(myVideos, userProfile) {
        maxOf(userProfile?.likesCount ?: 0L, myVideos.sumOf { it.likesCount })
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
    ) {
        // Top header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = userProfile?.handle?.ifBlank { "@ytok" } ?: "@ytok",
                style = MaterialTheme.typography.titleLarge,
                color = NeonCyan
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box {
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.size(48.dp).testTag("open_notifications_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Notifications,
                            contentDescription = strings.notificationsTitle,
                            tint = NeonCyan
                        )
                    }
                    if (unreadNotificationsCount > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 10.dp, end = 10.dp)
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(NeonMagenta)
                        )
                    }
                }
                IconButton(
                    onClick = onOpenMessages,
                    modifier = Modifier.size(48.dp).testTag("open_messages_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MailOutline,
                        contentDescription = strings.messagesTitle,
                        tint = NeonCyan
                    )
                }
                IconButton(
                    onClick = { showBlockedDialog = true },
                    modifier = Modifier.size(48.dp).testTag("open_blocked_users_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Block,
                        contentDescription = strings.blockedUsersTitle,
                        tint = Color.White.copy(alpha = 0.8f)
                    )
                }
                IconButton(
                    onClick = { signOutUser(credentialManager, scope) },
                    modifier = Modifier.size(48.dp).testTag("sign_out_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                        contentDescription = strings.signOut,
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        // Creator Identity Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CreatorAvatar(
                avatarUrl = userProfile?.avatarUrl.orEmpty(),
                displayName = userProfile?.displayName ?: strings.defaultCreatorName,
                size = 84.dp,
                borderColor = NeonMagenta
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = userProfile?.displayName?.ifBlank { strings.defaultCreatorName } ?: strings.defaultCreatorName,
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White
            )
            if (!userProfile?.bio.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = userProfile?.bio.orEmpty(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CarbonSurface)
                    .border(1.dp, CarbonOutline, RoundedCornerShape(16.dp))
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                ProfileStatItem(
                    label = strings.followersStat,
                    value = formatCountArabic(userProfile?.followersCount ?: 0L)
                )
                ProfileStatItem(
                    label = strings.followingStat,
                    value = formatCountArabic(userProfile?.followingCount ?: 0L)
                )
                ProfileStatItem(
                    label = strings.likesStat,
                    value = formatCountArabic(totalLikesReceived)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { showEditDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.6f)),
                    modifier = Modifier.testTag("edit_profile_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        tint = NeonCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.editProfileBtn,
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                LanguageSwitchPill(
                    currentLanguage = currentLanguage,
                    onSelectLanguage = onSelectLanguage,
                    modifier = Modifier.testTag("profile_language_switch")
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = ObsidianBlack,
            contentColor = NeonMagenta,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = NeonMagenta
                )
            }
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text(strings.myVideosTab(myVideos.size), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text(strings.likedVideosTab(likedVideos.size), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text(strings.savedVideosTab(savedVideos.size), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            val activeList = when (selectedTab) {
                0 -> myVideos
                1 -> likedVideos
                else -> savedVideos
            }
            if (selectedTab == 0 && myVideosState is UiState.Loading) {
                CircularProgressIndicator(
                    color = NeonMagenta,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else if (activeList.isEmpty()) {
                NabdEmptyState(
                    title = when (selectedTab) {
                        0 -> strings.noOwnVideosTitle
                        1 -> strings.noLikedVideosTitle
                        else -> strings.noSavedVideosTitle
                    },
                    subtitle = when (selectedTab) {
                        0 -> strings.noOwnVideosSubtitle
                        1 -> strings.noLikedVideosSubtitle
                        else -> strings.noSavedVideosSubtitle
                    },
                    actionLabel = if (selectedTab == 0) strings.createClipBtn else null,
                    onAction = if (selectedTab == 0) onOpenStudio else null,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 150.dp),
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(activeList, key = { it.id }) { video ->
                        ProfileVideoTile(
                            video = video,
                            isOwnTab = selectedTab == 0,
                            onOpen = { onOpenVideoInFeed(video.id) },
                            onToggleVisibility = { onToggleVisibility(video) },
                            onDelete = { videoToDelete = video }
                        )
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        EditProfileDialog(
            initialName = userProfile?.displayName.orEmpty(),
            initialHandle = userProfile?.handle.orEmpty(),
            initialBio = userProfile?.bio.orEmpty(),
            onDismiss = { showEditDialog = false },
            onSave = { name, handle, bio ->
                onUpdateProfile(name, handle, bio)
                showEditDialog = false
            }
        )
    }

    if (showBlockedDialog) {
        AlertDialog(
            onDismissRequest = { showBlockedDialog = false },
            containerColor = CarbonSurfaceElevated,
            title = { Text(strings.blockedUsersTitle, color = Color.White) },
            text = {
                if (blockedUsers.isEmpty()) {
                    Text(strings.noBlockedUsersSubtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        blockedUsers.forEach { user ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = user.targetDisplayName.ifBlank { user.targetUserId.take(8) },
                                    color = Color.White,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                TextButton(onClick = { onUnblockUser(user.targetUserId) }) {
                                    Text(strings.unblockUserBtn, color = NeonCyan)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showBlockedDialog = false }) {
                    Text(strings.cancel, color = NeonMagenta)
                }
            }
        )
    }

    videoToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { videoToDelete = null },
            containerColor = CarbonSurfaceElevated,
            title = { Text(strings.deleteVideoTitle, color = Color.White) },
            text = { Text(strings.deleteVideoConfirm, color = MaterialTheme.colorScheme.onSurfaceVariant) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteVideo(target.id)
                        videoToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(strings.deleteBtn)
                }
            },
            dismissButton = {
                TextButton(onClick = { videoToDelete = null }) {
                    Text(strings.cancel)
                }
            }
        )
    }
}

@Composable
private fun ProfileStatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = Color.White
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun ProfileVideoTile(
    video: VideoPost,
    isOwnTab: Boolean,
    onOpen: () -> Unit,
    onToggleVisibility: () -> Unit,
    onDelete: () -> Unit
) {
    val strings = LocalAppStrings.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(0.72f)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, CarbonOutline, RoundedCornerShape(14.dp))
            .clickable(onClick = onOpen)
    ) {
        VideoThumbnailArt(video = video, modifier = Modifier.fillMaxSize())
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to ObsidianBlack.copy(alpha = 0.4f),
                        0.5f to Color.Transparent,
                        1f to ObsidianBlack.copy(alpha = 0.88f)
                    )
                )
        )

        if (isOwnTab) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    color = ObsidianBlack.copy(alpha = 0.7f),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(34.dp)
                        .clickable(onClick = onToggleVisibility)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (video.visibility == "PUBLIC") Icons.Rounded.Public else Icons.Rounded.Lock,
                            contentDescription = strings.togglePrivacyDesc,
                            tint = if (video.visibility == "PUBLIC") NeonCyan else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Surface(
                    color = ObsidianBlack.copy(alpha = 0.7f),
                    shape = CircleShape,
                    modifier = Modifier
                        .size(34.dp)
                        .clickable(onClick = onDelete)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = strings.deleteVideoDesc,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        Text(
            text = video.caption.ifBlank { strings.nabdVideoFallback },
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(10.dp)
        )
    }
}

@Composable
private fun EditProfileDialog(
    initialName: String,
    initialHandle: String,
    initialBio: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    val strings = LocalAppStrings.current
    var name by remember { mutableStateOf(initialName) }
    var handle by remember { mutableStateOf(initialHandle) }
    var bio by remember { mutableStateOf(initialBio) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CarbonSurfaceElevated,
        title = { Text(strings.editProfileTitle, color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 60) name = it },
                    label = { Text(strings.displayNameLabel) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { if (it.length <= 40) handle = it },
                    label = { Text(strings.handleLabel) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = bio,
                    onValueChange = { if (it.length <= 200) bio = it },
                    label = { Text(strings.bioLabel) },
                    maxLines = 3
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, handle, bio) },
                enabled = name.trim().isNotEmpty() && handle.trim().length >= 2,
                colors = ButtonDefaults.buttonColors(containerColor = NeonMagenta)
            ) {
                Text(strings.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel)
            }
        }
    )
}
