package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.MailOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.LocalAppStrings
import com.example.core.UiState
import com.example.model.VideoPost
import com.example.ui.components.CreatorAvatar
import com.example.ui.components.NabdEmptyState
import com.example.ui.components.formatCountArabic
import com.example.ui.theme.CarbonOutline
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.ObsidianBlack

@Composable
fun CreatorProfileScreen(
    creatorId: String,
    creatorName: String,
    creatorHandle: String,
    creatorAvatarUrl: String,
    isSelf: Boolean,
    isFollowing: Boolean,
    isBlocked: Boolean,
    publicVideosState: UiState<List<VideoPost>>,
    onToggleFollow: () -> Unit,
    onMessageClick: () -> Unit,
    onOpenVideoInFeed: (String) -> Unit,
    onReportUser: (reason: String, details: String) -> Unit,
    onToggleBlock: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val strings = LocalAppStrings.current
    var showMenu by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var showBlockDialog by remember { mutableStateOf(false) }

    val creatorVideos = remember(publicVideosState, creatorId) {
        (publicVideosState as? UiState.Success)?.data
            ?.filter { it.creatorId == creatorId }
            .orEmpty()
    }
    val totalLikes = remember(creatorVideos) { creatorVideos.sumOf { it.likesCount } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.size(48.dp).testTag("creator_profile_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = strings.backDesc,
                        tint = Color.White
                    )
                }
                Text(
                    text = creatorHandle.ifBlank { strings.creatorProfileTitle },
                    style = MaterialTheme.typography.titleLarge,
                    color = NeonCyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!isSelf) {
                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.size(48.dp).testTag("creator_more_options_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = strings.moreOptionsDesc,
                            tint = Color.White
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        containerColor = CarbonSurface
                    ) {
                        DropdownMenuItem(
                            text = { Text(strings.reportBtn, color = Color.White) },
                            leadingIcon = { Icon(Icons.Rounded.Flag, contentDescription = null, tint = NeonMagenta) },
                            onClick = {
                                showMenu = false
                                showReportDialog = true
                            }
                        )
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (isBlocked) strings.unblockUserBtn else strings.blockUserBtn,
                                    color = if (isBlocked) NeonCyan else MaterialTheme.colorScheme.error
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Block,
                                    contentDescription = null,
                                    tint = if (isBlocked) NeonCyan else MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = {
                                showMenu = false
                                if (isBlocked) onToggleBlock() else showBlockDialog = true
                            }
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            CreatorAvatar(
                avatarUrl = creatorAvatarUrl,
                displayName = creatorName.ifBlank { strings.defaultCreatorName },
                size = 86.dp,
                borderColor = NeonMagenta
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = creatorName.ifBlank { strings.defaultCreatorName },
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(CarbonSurface)
                    .border(1.dp, CarbonOutline, RoundedCornerShape(16.dp))
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = creatorVideos.size.toString(),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.navFeed,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = formatCountArabic(totalLikes),
                        style = MaterialTheme.typography.titleLarge,
                        color = NeonMagenta,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.likesStat,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!isSelf) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onToggleFollow,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isFollowing) CarbonSurface else NeonMagenta
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("creator_follow_button")
                    ) {
                        Text(
                            text = if (isFollowing) strings.following else strings.follow,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = onMessageClick,
                        shape = RoundedCornerShape(12.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, NeonCyan.copy(alpha = 0.7f)),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("creator_message_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MailOutline,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(strings.messageBtn, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (creatorVideos.isEmpty()) {
                NabdEmptyState(
                    title = strings.creatorNoVideosTitle,
                    subtitle = strings.creatorNoVideosSubtitle,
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
                    items(creatorVideos, key = { it.id }) { video ->
                        ProfileVideoTile(
                            video = video,
                            isOwnTab = false,
                            onOpen = { onOpenVideoInFeed(video.id) },
                            onToggleVisibility = {},
                            onDelete = {}
                        )
                    }
                }
            }
        }
    }

    if (showReportDialog) {
        ReportContentDialog(
            onDismiss = { showReportDialog = false },
            onSubmit = { reason, details ->
                showReportDialog = false
                onReportUser(reason, details)
            }
        )
    }

    if (showBlockDialog) {
        BlockUserConfirmDialog(
            userName = creatorName.ifBlank { strings.defaultCreatorName },
            onDismiss = { showBlockDialog = false },
            onConfirm = {
                showBlockDialog = false
                onToggleBlock()
            }
        )
    }
}
