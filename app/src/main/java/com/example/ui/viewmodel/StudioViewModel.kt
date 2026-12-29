package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.example.core.stringsFor
import com.example.data.AiCaptionRepository
import com.example.data.AiCaptionSuggestion
import com.example.data.SocialRepository
import com.example.data.VideoEditorEngine
import com.example.model.MusicTrackPreset
import com.example.model.NabdCategories
import com.example.model.UserProfile
import com.example.model.VideoEditConfig
import com.example.model.VideoFilterPreset
import com.example.model.VideoTemplate
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface ExportState {
    data object Idle : ExportState
    data class Exporting(val progress: Float) : ExportState
    data class Completed(val outputFile: File) : ExportState
    data class Error(val message: String) : ExportState
}

sealed interface AiCaptionState {
    data object Idle : AiCaptionState
    data object Loading : AiCaptionState
    data class Success(val suggestion: AiCaptionSuggestion) : AiCaptionState
    data class Error(val message: String) : AiCaptionState
}

sealed interface PublishState {
    data object Idle : PublishState
    data object Publishing : PublishState
    data object Published : PublishState
    data class Error(val message: String) : PublishState
}

class StudioViewModel(
    private val socialRepository: SocialRepository,
    private val aiCaptionRepository: AiCaptionRepository,
    private val languageProvider: () -> AppLanguage = { AppLanguage.ARABIC }
) : ViewModel() {

    private fun strings() = stringsFor(languageProvider())

    private val _editConfig = MutableStateFlow(VideoEditConfig())
    val editConfig: StateFlow<VideoEditConfig> = _editConfig.asStateFlow()

    private val _previewFrame = MutableStateFlow<Bitmap?>(null)
    val previewFrame: StateFlow<Bitmap?> = _previewFrame.asStateFlow()

    private val _caption = MutableStateFlow("")
    val caption: StateFlow<String> = _caption.asStateFlow()

    private val _hashtagsInput = MutableStateFlow(strings().defaultHashtags)
    val hashtagsInput: StateFlow<String> = _hashtagsInput.asStateFlow()

    private val _selectedCategory = MutableStateFlow(NabdCategories.publishable.first())
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _visibility = MutableStateFlow("PUBLIC")
    val visibility: StateFlow<String> = _visibility.asStateFlow()

    private val _exportState = MutableStateFlow<ExportState>(ExportState.Idle)
    val exportState: StateFlow<ExportState> = _exportState.asStateFlow()

    private val _aiState = MutableStateFlow<AiCaptionState>(AiCaptionState.Idle)
    val aiState: StateFlow<AiCaptionState> = _aiState.asStateFlow()

    private val _publishState = MutableStateFlow<PublishState>(PublishState.Idle)
    val publishState: StateFlow<PublishState> = _publishState.asStateFlow()

    private val _selectedTemplate = MutableStateFlow<VideoTemplate?>(null)
    val selectedTemplate: StateFlow<VideoTemplate?> = _selectedTemplate.asStateFlow()

    private val _drafts = MutableStateFlow<List<com.example.model.StudioDraft>>(emptyList())
    val drafts: StateFlow<List<com.example.model.StudioDraft>> = _drafts.asStateFlow()

    private val _draftMessage = MutableStateFlow<String?>(null)
    val draftMessage: StateFlow<String?> = _draftMessage.asStateFlow()

    fun clearDraftMessage() {
        _draftMessage.value = null
    }

    fun loadDrafts(context: Context) {
        _drafts.value = com.example.data.StudioDraftsStore(context).loadAll()
    }

    fun saveCurrentDraft(context: Context) {
        val cfg = _editConfig.value
        if (cfg.sourceUri.isBlank()) return
        val draft = com.example.model.StudioDraft(
            id = "draft_${System.currentTimeMillis()}",
            sourceUri = cfg.sourceUri,
            totalDurationMs = cfg.totalDurationMs,
            trimStartMs = cfg.trimStartMs,
            trimEndMs = cfg.trimEndMs,
            playbackSpeed = cfg.playbackSpeed,
            rotationDegrees = cfg.rotationDegrees,
            filterId = cfg.filterPreset.name,
            overlayText = cfg.overlayText,
            overlayColorHex = cfg.overlayColorHex,
            stickerEmoji = cfg.stickerEmoji,
            musicTrackName = cfg.musicTrack.name,
            muteOriginalAudio = cfg.muteOriginalAudio,
            caption = _caption.value,
            hashtags = _hashtagsInput.value,
            category = _selectedCategory.value,
            savedAtMs = System.currentTimeMillis()
        )
        _drafts.value = com.example.data.StudioDraftsStore(context).save(draft)
        _draftMessage.value = strings().msgDraftSaved
    }

    fun resumeDraft(context: Context, draft: com.example.model.StudioDraft) {
        _exportState.value = ExportState.Idle
        _publishState.value = PublishState.Idle
        _aiState.value = AiCaptionState.Idle
        val music = MusicTrackPreset.entries.firstOrNull { it.name == draft.musicTrackName } ?: MusicTrackPreset.NONE
        _editConfig.value = VideoEditConfig(
            sourceUri = draft.sourceUri,
            totalDurationMs = draft.totalDurationMs,
            trimStartMs = draft.trimStartMs,
            trimEndMs = draft.trimEndMs,
            playbackSpeed = draft.playbackSpeed,
            rotationDegrees = draft.rotationDegrees,
            filterPreset = VideoFilterPreset.fromId(draft.filterId),
            overlayText = draft.overlayText,
            overlayColorHex = draft.overlayColorHex,
            stickerEmoji = draft.stickerEmoji,
            musicTrack = music,
            muteOriginalAudio = draft.muteOriginalAudio
        )
        _caption.value = draft.caption
        _hashtagsInput.value = draft.hashtags
        _selectedCategory.value = draft.category
        viewModelScope.launch {
            val (_, bitmap) = VideoEditorEngine.extractVideoInfoAndThumbnail(context, draft.sourceUri)
            _previewFrame.value = bitmap
        }
    }

    fun deleteDraft(context: Context, draftId: String) {
        _drafts.value = com.example.data.StudioDraftsStore(context).delete(draftId)
        _draftMessage.value = strings().msgDraftDeleted
    }

    fun loadSourceVideo(context: Context, uriString: String) {
        _exportState.value = ExportState.Idle
        _publishState.value = PublishState.Idle
        _aiState.value = AiCaptionState.Idle
        val pendingTemplate = _selectedTemplate.value
        _editConfig.value = VideoEditConfig(sourceUri = uriString)
        viewModelScope.launch {
            val (durationMs, bitmap) = VideoEditorEngine.extractVideoInfoAndThumbnail(context, uriString)
            _previewFrame.value = bitmap
            val safeTotal = durationMs.coerceAtLeast(1_500L)
            val maxSuggested = pendingTemplate?.suggestedDurationMs ?: 180_000L
            val clampedEnd = minOf(safeTotal, maxSuggested).coerceAtLeast(1_500L)
            _editConfig.update {
                it.copy(
                    totalDurationMs = safeTotal,
                    trimStartMs = 0L,
                    trimEndMs = clampedEnd
                )
            }
            if (pendingTemplate != null) {
                applyTemplateConfig(pendingTemplate)
            }
        }
    }

    fun selectTemplate(template: VideoTemplate) {
        _selectedTemplate.value = template
        if (_editConfig.value.sourceUri.isNotBlank()) {
            applyTemplateConfig(template)
        }
    }

    fun clearSelectedTemplate() {
        _selectedTemplate.value = null
    }

    fun resetTemplateEdits() {
        _selectedTemplate.value = null
        val current = _editConfig.value
        _editConfig.value = VideoEditConfig(
            sourceUri = current.sourceUri,
            totalDurationMs = current.totalDurationMs,
            trimStartMs = 0L,
            trimEndMs = current.totalDurationMs.coerceIn(1_500L, 180_000L)
        )
        _caption.value = ""
        _hashtagsInput.value = strings().defaultHashtags
        _selectedCategory.value = NabdCategories.publishable.first()
    }

    private fun applyTemplateConfig(template: VideoTemplate) {
        val lang = languageProvider()
        _editConfig.update { cfg ->
            val safeTotal = cfg.totalDurationMs.coerceAtLeast(1_500L)
            val targetEnd = minOf(safeTotal, template.suggestedDurationMs).coerceAtLeast(1_500L)
            cfg.copy(
                trimStartMs = 0L,
                trimEndMs = targetEnd,
                playbackSpeed = template.playbackSpeed,
                filterPreset = template.filterPreset,
                overlayText = template.overlayText(lang),
                overlayColorHex = template.overlayColorHex,
                stickerEmoji = template.stickerEmoji,
                musicTrack = template.musicTrack,
                muteOriginalAudio = template.muteOriginalAudio
            )
        }
        _selectedCategory.value = template.category
        _caption.value = template.caption(lang)
        _hashtagsInput.value = template.hashtags(lang)
    }

    fun clearSourceVideo() {
        _editConfig.value = VideoEditConfig()
        _previewFrame.value = null
        _selectedTemplate.value = null
        _exportState.value = ExportState.Idle
        _aiState.value = AiCaptionState.Idle
        _publishState.value = PublishState.Idle
    }

    fun updateTrim(startMs: Long, endMs: Long) {
        val total = _editConfig.value.totalDurationMs
        val safeStart = startMs.coerceIn(0L, (total - 1000L).coerceAtLeast(0L))
        val safeEnd = endMs.coerceIn(safeStart + 1000L, total.coerceAtLeast(safeStart + 1000L))
        _editConfig.update { it.copy(trimStartMs = safeStart, trimEndMs = safeEnd) }
    }

    fun setSpeed(speed: Float) {
        _editConfig.update { it.copy(playbackSpeed = speed) }
    }

    fun rotate90() {
        _editConfig.update { it.copy(rotationDegrees = (it.rotationDegrees + 90) % 360) }
    }

    fun setFilter(preset: VideoFilterPreset) {
        _editConfig.update { it.copy(filterPreset = preset) }
    }

    fun setOverlayText(text: String) {
        _editConfig.update { it.copy(overlayText = text.take(80)) }
    }

    fun setOverlayColor(hex: Long) {
        _editConfig.update { it.copy(overlayColorHex = hex) }
    }

    fun setSticker(emoji: String) {
        _editConfig.update { it.copy(stickerEmoji = emoji) }
    }

    fun setMusicTrack(track: MusicTrackPreset) {
        _editConfig.update {
            it.copy(
                musicTrack = track,
                muteOriginalAudio = if (track == MusicTrackPreset.NONE) false else it.muteOriginalAudio
            )
        }
    }

    fun toggleMuteOriginal() {
        _editConfig.update { it.copy(muteOriginalAudio = !it.muteOriginalAudio) }
    }

    fun setCaption(text: String) {
        _caption.value = text.take(280)
    }

    fun setHashtagsInput(text: String) {
        _hashtagsInput.value = text.take(180)
    }

    fun setCategory(category: String) {
        _selectedCategory.value = category
    }

    fun setVisibility(vis: String) {
        _visibility.value = if (vis == "PRIVATE") "PRIVATE" else "PUBLIC"
    }

    fun generateAiCaption() {
        val cfg = _editConfig.value
        val lang = languageProvider()
        val s = strings()
        _aiState.value = AiCaptionState.Loading
        viewModelScope.launch {
            aiCaptionRepository.generateSmartCaption(
                userHint = _caption.value,
                filterLabel = cfg.filterPreset.label(lang),
                musicLabel = cfg.musicTrack.title(lang),
                frameBitmap = _previewFrame.value,
                language = lang
            ).onSuccess { suggestion ->
                _caption.value = suggestion.caption
                _hashtagsInput.value = suggestion.hashtags.joinToString(" ")
                _selectedCategory.value = suggestion.category
                _aiState.value = AiCaptionState.Success(suggestion)
            }.onFailure { err ->
                _aiState.value = AiCaptionState.Error(
                    err.localizedMessage ?: s.msgAiFailed
                )
            }
        }
    }

    fun exportAndPublish(context: Context, profile: UserProfile?) {
        val cfg = _editConfig.value
        val s = strings()
        val lang = languageProvider()
        if (cfg.sourceUri.isBlank()) {
            _publishState.value = PublishState.Error(s.msgPickVideoFirst)
            return
        }
        viewModelScope.launch {
            _exportState.value = ExportState.Exporting(0f)
            _publishState.value = PublishState.Publishing

            val exportResult = VideoEditorEngine.exportEditedVideo(
                context = context.applicationContext,
                config = cfg,
                onProgress = { progress ->
                    _exportState.value = ExportState.Exporting(progress)
                }
            )

            exportResult.fold(
                onSuccess = { exportedFile ->
                    _exportState.value = ExportState.Completed(exportedFile)
                    val thumbBase64 = VideoEditorEngine.bitmapToBase64Thumbnail(_previewFrame.value)
                    val finalUri = android.net.Uri.fromFile(exportedFile).toString()
                    val tagsList = _hashtagsInput.value
                        .split(" ", "،", ",", "\n")
                        .map { it.trim().removePrefix("#") }
                        .filter { it.isNotBlank() }
                        .distinct()
                        .take(10)

                    val duration = (cfg.trimEndMs - cfg.trimStartMs).coerceAtLeast(1000L)
                    val pubRes = socialRepository.publishVideo(
                        profile = profile,
                        caption = _caption.value.ifBlank { s.defaultStudioCaption },
                        hashtags = tagsList.ifEmpty { listOf(s.defaultHashtagWord) },
                        category = _selectedCategory.value,
                        videoUri = finalUri,
                        thumbnailData = thumbBase64,
                        filterId = cfg.filterPreset.name,
                        playbackSpeed = cfg.playbackSpeed.toDouble(),
                        rotationDegrees = cfg.rotationDegrees,
                        musicTitle = cfg.musicTrack.title(lang),
                        overlayText = cfg.overlayText,
                        durationMs = duration,
                        visibility = _visibility.value
                    )
                    pubRes.fold(
                        onSuccess = {
                            _publishState.value = PublishState.Published
                        },
                        onFailure = { err ->
                            _publishState.value = PublishState.Error(
                                err.localizedMessage ?: s.msgExportedNotPublished
                            )
                        }
                    )
                },
                onFailure = { err ->
                    _exportState.value = ExportState.Error(
                        err.localizedMessage ?: s.msgExportFailed
                    )
                    _publishState.value = PublishState.Error(
                        err.localizedMessage ?: s.msgExportFailed
                    )
                }
            )
        }
    }

    fun resetPublishState() {
        _publishState.value = PublishState.Idle
        _exportState.value = ExportState.Idle
    }
}
