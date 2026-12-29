package com.example.ui.screens

import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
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
import com.example.data.VideoEditorEngine
import com.example.model.MusicTrackPreset
import com.example.model.NabdCategories
import com.example.model.UserProfile
import com.example.model.VideoEditConfig
import com.example.model.VideoFilterPreset
import com.example.model.VideoTemplate
import com.example.ui.theme.CarbonOutline
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CarbonSurfaceElevated
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonGold
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SuccessMint
import com.example.ui.viewmodel.AiCaptionState
import com.example.ui.viewmodel.ExportState
import com.example.ui.viewmodel.PublishState
import com.example.ui.viewmodel.StudioViewModel

@OptIn(UnstableApi::class)
@Composable
fun StudioEditorWorkspace(
    viewModel: StudioViewModel,
    config: VideoEditConfig,
    selectedTemplate: VideoTemplate?,
    caption: String,
    hashtagsInput: String,
    selectedCategory: String,
    visibility: String,
    exportState: ExportState,
    aiState: AiCaptionState,
    publishState: PublishState,
    userProfile: UserProfile?,
    onBack: () -> Unit,
    onSaveDraft: () -> Unit = {},
    onPublishedSuccess: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current
    var selectedToolTab by remember {
        mutableIntStateOf(if (selectedTemplate != null) 1 else 0)
    } // 0=Templates, 1=Trim, 2=Filters, 3=Text & Audio, 4=Publish

    LaunchedEffect(publishState) {
        if (publishState is PublishState.Published) {
            onPublishedSuccess()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current

    val exoPlayer = remember(config.sourceUri) {
        val videoAudioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        ExoPlayer.Builder(context).build().apply {
            setAudioAttributes(videoAudioAttributes, true)
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
        }
    }

    val musicPlayer = remember {
        val musicAudioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        ExoPlayer.Builder(context).build().apply {
            setAudioAttributes(musicAudioAttributes, false)
            repeatMode = Player.REPEAT_MODE_ONE
            volume = 1f
        }
    }

    LaunchedEffect(config.musicTrack) {
        val musicFile = VideoEditorEngine.ensureMusicWavFile(context, config.musicTrack)
        if (musicFile != null) {
            musicPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(musicFile)))
            musicPlayer.volume = 1f
            musicPlayer.prepare()
            musicPlayer.playWhenReady = true
        } else {
            musicPlayer.stop()
            musicPlayer.clearMediaItems()
        }
    }

    LaunchedEffect(
        config.sourceUri,
        config.trimStartMs,
        config.trimEndMs,
        config.filterPreset,
        config.rotationDegrees,
        config.playbackSpeed,
        config.muteOriginalAudio
    ) {
        val safeStart = config.trimStartMs.coerceAtLeast(0L)
        val safeEnd = config.trimEndMs.coerceAtLeast(safeStart + 1000L)
        val item = MediaItem.Builder()
            .setUri(Uri.parse(config.sourceUri))
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(safeStart)
                    .setEndPositionMs(safeEnd)
                    .build()
            )
            .build()
        val fx = VideoEditorEngine.buildFilterEffects(config.filterPreset).toMutableList()
        if (config.rotationDegrees != 0) {
            fx.add(
                0,
                androidx.media3.effect.ScaleAndRotateTransformation.Builder()
                    .setRotationDegrees(config.rotationDegrees.toFloat())
                    .build()
            )
        }
        exoPlayer.setVideoEffects(fx)
        exoPlayer.setMediaItem(item)
        exoPlayer.playbackParameters = PlaybackParameters(config.playbackSpeed)
        exoPlayer.volume = if (config.muteOriginalAudio) 0f else 1f
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    DisposableEffect(lifecycleOwner, exoPlayer, musicPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                exoPlayer.playWhenReady = false
                musicPlayer.playWhenReady = false
            } else if (event == Lifecycle.Event.ON_RESUME) {
                exoPlayer.playWhenReady = true
                if (musicPlayer.mediaItemCount > 0) {
                    musicPlayer.playWhenReady = true
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            exoPlayer.release()
            musicPlayer.release()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top editor bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(CarbonSurface)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = strings.changeVideoDesc,
                    tint = Color.White
                )
            }

            Text(
                text = strings.studioTitle,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onSaveDraft,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(CarbonSurface)
                        .testTag("studio_save_draft_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Save,
                        contentDescription = strings.saveDraftBtn,
                        tint = NeonCyan
                    )
                }

                Button(
                    onClick = { selectedToolTab = 4 },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = NeonMagenta),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(strings.nextBtn, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Video Preview Viewport
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(CarbonSurface)
                .border(1.dp, CarbonOutline, RoundedCornerShape(22.dp))
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Live Arabic text & sticker overlay preview
            val badgeText = buildString {
                if (config.stickerEmoji.isNotBlank()) append(config.stickerEmoji).append(" ")
                if (config.overlayText.isNotBlank()) append(config.overlayText.trim())
            }.trim()

            if (badgeText.isNotEmpty()) {
                Surface(
                    color = ObsidianBlack.copy(alpha = 0.78f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 26.dp, start = 16.dp, end = 16.dp)
                        .border(1.5.dp, Color(config.overlayColorHex), RoundedCornerShape(18.dp))
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            // Music pill indicator
            if (config.musicTrack != MusicTrackPreset.NONE) {
                Surface(
                    color = ObsidianBlack.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = config.musicTrack.title(currentLanguage),
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Tool tabs
        ScrollableTabRow(
            selectedTabIndex = selectedToolTab,
            containerColor = CarbonSurface,
            contentColor = NeonCyan,
            edgePadding = 8.dp
        ) {
            EditorToolTab(strings.tabTemplates, Icons.Rounded.AutoFixHigh, selectedToolTab == 0) { selectedToolTab = 0 }
            EditorToolTab(strings.tabTrimSpeed, Icons.Rounded.ContentCut, selectedToolTab == 1) { selectedToolTab = 1 }
            EditorToolTab(strings.tabFilters, Icons.Rounded.FilterVintage, selectedToolTab == 2) { selectedToolTab = 2 }
            EditorToolTab(strings.tabTextMusic, Icons.Rounded.TextFields, selectedToolTab == 3) { selectedToolTab = 3 }
            EditorToolTab(strings.tabPublishAi, Icons.Rounded.Publish, selectedToolTab == 4) { selectedToolTab = 4 }
        }

        // Tool panel body
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(265.dp)
                .background(CarbonSurface)
                .padding(14.dp)
        ) {
            when (selectedToolTab) {
                0 -> TemplatesEditorPanel(
                    selectedTemplate = selectedTemplate,
                    onSelectTemplate = { viewModel.selectTemplate(it) },
                    onResetTemplate = { viewModel.resetTemplateEdits() }
                )
                1 -> TrimAndSpeedPanel(config = config, viewModel = viewModel)
                2 -> FiltersPanel(config = config, viewModel = viewModel)
                3 -> TextAndMusicPanel(config = config, viewModel = viewModel)
                4 -> PublishAndAiPanel(
                    viewModel = viewModel,
                    caption = caption,
                    hashtagsInput = hashtagsInput,
                    selectedCategory = selectedCategory,
                    visibility = visibility,
                    exportState = exportState,
                    aiState = aiState,
                    publishState = publishState,
                    onPublish = { viewModel.exportAndPublish(context, userProfile) }
                )
            }
        }
    }
}

@Composable
private fun EditorToolTab(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit
) {
    Tab(
        selected = selected,
        onClick = onClick,
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (selected) NeonCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}

@Composable
private fun TrimAndSpeedPanel(config: VideoEditConfig, viewModel: StudioViewModel) {
    val strings = LocalAppStrings.current
    val total = config.totalDurationMs.coerceAtLeast(2_000L).toFloat()
    val range = config.trimStartMs.toFloat()..config.trimEndMs.toFloat().coerceAtMost(total)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = strings.trimRangeLabel(formatSeconds(config.trimStartMs), formatSeconds(config.trimEndMs)),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
            Text(
                text = strings.durationLabel(formatSeconds(config.trimEndMs - config.trimStartMs)),
                style = MaterialTheme.typography.bodyMedium,
                color = NeonCyan
            )
        }

        RangeSlider(
            value = range,
            onValueChange = { newRange ->
                viewModel.updateTrim(newRange.start.toLong(), newRange.endInclusive.toLong())
            },
            valueRange = 0f..total,
            colors = SliderDefaults.colors(
                thumbColor = NeonMagenta,
                activeTrackColor = NeonCyan,
                inactiveTrackColor = CarbonOutline
            )
        )

        Text(strings.playbackSpeedLabel, style = MaterialTheme.typography.titleMedium, color = Color.White)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(0.5f, 1.0f, 1.5f, 2.0f).forEach { spd ->
                val selected = config.playbackSpeed == spd
                FilterChip(
                    selected = selected,
                    onClick = { viewModel.setSpeed(spd) },
                    label = { Text("${spd}x") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NeonMagenta,
                        selectedLabelColor = Color.White,
                        containerColor = CarbonSurfaceElevated
                    )
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            OutlinedButton(
                onClick = { viewModel.rotate90() },
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.RotateRight,
                    contentDescription = strings.rotate90Desc,
                    tint = NeonCyan
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("${config.rotationDegrees}°", color = Color.White)
            }
        }
    }
}

@Composable
private fun FiltersPanel(config: VideoEditConfig, viewModel: StudioViewModel) {
    val strings = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = strings.chooseFilterTitle,
            style = MaterialTheme.typography.titleMedium,
            color = Color.White
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            items(VideoFilterPreset.entries) { preset ->
                val selected = config.filterPreset == preset
                val accent = Color(preset.accentHex)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(96.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(CarbonSurfaceElevated)
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) accent else CarbonOutline,
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable { viewModel.setFilter(preset) }
                        .padding(10.dp)
                        .testTag("filter_${preset.name}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(54.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(accent, ObsidianBlack, accent.copy(alpha = 0.5f))
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = Color.White
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = preset.label(currentLanguage),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selected) accent else Color.White,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun TextAndMusicPanel(config: VideoEditConfig, viewModel: StudioViewModel) {
    val strings = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current
    val overlayColors = listOf(0xFFFF2A6DL, 0xFF05D9E8L, 0xFF9D4EDDL, 0xFFFFBE0BL, 0xFFFFFFFFL)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = config.overlayText,
            onValueChange = { viewModel.setOverlayText(it) },
            label = { Text(strings.overlayTextLabel) },
            placeholder = { Text(strings.overlayTextPlaceholder) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            overlayColors.forEach { hex ->
                val selected = config.overlayColorHex == hex
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) Color.White else CarbonOutline,
                            shape = CircleShape
                        )
                        .clickable { viewModel.setOverlayColor(hex) }
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(NabdCategories.stickers) { emoji ->
                    val isSel = config.stickerEmoji == emoji
                    Surface(
                        color = if (isSel) NeonMagenta.copy(alpha = 0.35f) else CarbonSurfaceElevated,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { viewModel.setSticker(emoji) }
                    ) {
                        Text(
                            text = emoji.ifBlank { strings.noStickerLabel },
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        Text(strings.soundtrackLabel, style = MaterialTheme.typography.titleMedium, color = Color.White)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(MusicTrackPreset.entries) { track ->
                val isSelected = config.musicTrack == track
                FilterChip(
                    selected = isSelected,
                    onClick = { viewModel.setMusicTrack(track) },
                    label = { Text(track.title(currentLanguage)) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NeonCyan,
                        selectedLabelColor = ObsidianBlack,
                        containerColor = CarbonSurfaceElevated
                    )
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(strings.muteOriginalAudioLabel, style = MaterialTheme.typography.bodyMedium, color = Color.White)
            Switch(
                checked = config.muteOriginalAudio,
                onCheckedChange = { viewModel.toggleMuteOriginal() }
            )
        }
    }
}

@Composable
private fun PublishAndAiPanel(
    viewModel: StudioViewModel,
    caption: String,
    hashtagsInput: String,
    selectedCategory: String,
    visibility: String,
    exportState: ExportState,
    aiState: AiCaptionState,
    publishState: PublishState,
    onPublish: () -> Unit
) {
    val strings = LocalAppStrings.current
    val currentLanguage = LocalAppLanguage.current
    val isBusy = exportState is ExportState.Exporting || publishState is PublishState.Publishing

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // AI Smart Suggestion Button + Result Banner
        Button(
            onClick = { viewModel.generateAiCaption() },
            enabled = aiState !is AiCaptionState.Loading && !isBusy,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = NeonViolet),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("ai_suggest_button")
        ) {
            if (aiState is AiCaptionState.Loading) {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.aiGeneratingLabel)
            } else {
                Icon(imageVector = Icons.Rounded.AutoAwesome, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.aiSuggestBtn)
            }
        }

        if (aiState is AiCaptionState.Error) {
            Text(
                text = aiState.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        } else if (aiState is AiCaptionState.Success) {
            Card(
                colors = CardDefaults.cardColors(containerColor = NeonViolet.copy(alpha = 0.16f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(
                    text = strings.aiSuggestedBanner(aiState.suggestion.moodNote),
                    style = MaterialTheme.typography.labelLarge,
                    color = NeonCyan,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        OutlinedTextField(
            value = caption,
            onValueChange = { viewModel.setCaption(it) },
            label = { Text(strings.videoCaptionLabel) },
            maxLines = 2,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("publish_caption_input")
        )

        OutlinedTextField(
            value = hashtagsInput,
            onValueChange = { viewModel.setHashtagsInput(it) },
            label = { Text(strings.hashtagsHintLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(NabdCategories.publishable) { cat ->
                FilterChip(
                    selected = selectedCategory == cat,
                    onClick = { viewModel.setCategory(cat) },
                    label = { Text(NabdCategories.displayLabel(cat, currentLanguage)) }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(strings.publicVisibilityLabel, style = MaterialTheme.typography.bodyMedium, color = Color.White)
            Switch(
                checked = visibility == "PUBLIC",
                onCheckedChange = { isPub -> viewModel.setVisibility(if (isPub) "PUBLIC" else "PRIVATE") }
            )
        }

        if (exportState is ExportState.Exporting) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = strings.exportingProgress((exportState.progress * 100).toInt()),
                    style = MaterialTheme.typography.labelLarge,
                    color = NeonCyan
                )
                LinearProgressIndicator(
                    progress = { exportState.progress },
                    color = NeonMagenta,
                    trackColor = CarbonOutline,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (publishState is PublishState.Error) {
            Text(
                text = publishState.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }

        Button(
            onClick = onPublish,
            enabled = !isBusy,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = NeonMagenta),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("export_publish_button")
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.exportingPublishingBtn)
            } else {
                Text(strings.exportAndPublishBtn)
            }
        }
    }
}

private fun formatSeconds(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60
    val secs = totalSec % 60
    return String.format("%02d:%02d", mins, secs)
}
