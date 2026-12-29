package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.example.core.UiState
import com.example.core.stringsFor
import com.example.data.LiveStreamRepository
import com.example.model.LiveMessage
import com.example.model.LiveStream
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "LiveViewModel"
private const val LIVE_STOP_TIMEOUT_MS = 5000L

@OptIn(ExperimentalCoroutinesApi::class)
class LiveViewModel(
    private val repository: LiveStreamRepository,
    val currentUserId: String,
    private val languageProvider: () -> AppLanguage = { AppLanguage.ARABIC }
) : ViewModel() {

    private fun strings() = stringsFor(languageProvider())

    val activeStreamsState: StateFlow<UiState<List<LiveStream>>> = repository.observeActiveStreams()
        .map<List<LiveStream>, UiState<List<LiveStream>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = unwrapFirestoreException(error)
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(TAG, "Error observing live streams", root)
            emit(UiState.Error(root.message ?: strings().liveLoadError))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(LIVE_STOP_TIMEOUT_MS), UiState.Loading)

    private val _activeStreamId = MutableStateFlow<String?>(null)
    val activeStreamId: StateFlow<String?> = _activeStreamId.asStateFlow()

    val currentStreamState: StateFlow<UiState<LiveStream?>> = _activeStreamId
        .flatMapLatest { streamId ->
            if (streamId.isNullOrBlank()) {
                flowOf(UiState.Success(null))
            } else {
                repository.observeStream(streamId)
                    .map<LiveStream?, UiState<LiveStream?>> { UiState.Success(it) }
                    .catch { error ->
                        val fsError = unwrapFirestoreException(error)
                        if (fsError == null && error is CancellationException) throw error
                        val root = fsError ?: error
                        Log.w(TAG, "Error observing live room $streamId", root)
                        emit(UiState.Error(root.message ?: strings().liveLoadError))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(LIVE_STOP_TIMEOUT_MS), UiState.Success(null))

    val messagesState: StateFlow<UiState<List<LiveMessage>>> = _activeStreamId
        .flatMapLatest { streamId ->
            if (streamId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeMessages(streamId)
                    .map<List<LiveMessage>, UiState<List<LiveMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsError = unwrapFirestoreException(error)
                        if (fsError == null && error is CancellationException) throw error
                        val root = fsError ?: error
                        Log.w(TAG, "Error observing live chat $streamId", root)
                        emit(UiState.Error(root.message ?: strings().liveLoadError))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(LIVE_STOP_TIMEOUT_MS), UiState.Success(emptyList()))

    private val _isStarting = MutableStateFlow(false)
    val isStarting: StateFlow<Boolean> = _isStarting.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun openRoom(streamId: String) {
        _activeStreamId.value = streamId
    }

    fun closeRoom() {
        _activeStreamId.value = null
    }

    fun startBroadcast(
        hostProfile: UserProfile?,
        title: String,
        category: String,
        streamUrl: String,
        onStarted: (String) -> Unit
    ) {
        if (_isStarting.value) return
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) {
            _actionMessage.value = strings().msgLiveTitleRequired
            return
        }
        viewModelScope.launch {
            _isStarting.value = true
            val result = repository.startLiveStream(hostProfile, cleanTitle, category, streamUrl)
            _isStarting.value = false
            result.onSuccess { streamId ->
                _activeStreamId.value = streamId
                onStarted(streamId)
            }.onFailure { err ->
                Log.w(TAG, "Failed to start live stream", err)
                _actionMessage.value = strings().msgLiveStartFailed
            }
        }
    }

    fun updatePreviewFrame(streamId: String, base64Frame: String) {
        viewModelScope.launch {
            repository.updatePreviewFrame(streamId, base64Frame)
        }
    }

    fun toggleMicMuted(stream: LiveStream) {
        viewModelScope.launch {
            val result = repository.setMicMuted(stream.id, !stream.micMuted)
            if (result.isFailure) {
                _actionMessage.value = strings().msgLiveMicFailed
            }
        }
    }

    fun togglePinMessage(stream: LiveStream, text: String) {
        viewModelScope.launch {
            val newPin = if (stream.pinnedMessage == text) "" else text
            val result = repository.setPinnedMessage(stream.id, newPin)
            if (result.isSuccess) {
                _actionMessage.value = if (newPin.isBlank()) {
                    strings().msgLivePinCleared
                } else {
                    strings().msgLivePinUpdated
                }
            } else {
                _actionMessage.value = strings().msgLiveMessageFailed
            }
        }
    }

    fun endBroadcast(streamId: String, onEnded: () -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.endLiveStream(streamId)
            if (result.isSuccess) {
                _actionMessage.value = strings().msgLiveEnded
                onEnded()
            } else {
                _actionMessage.value = strings().msgLiveEndFailed
            }
        }
    }

    fun joinAsViewer(streamId: String, displayName: String) {
        viewModelScope.launch {
            repository.joinAsViewer(streamId, displayName)
        }
    }

    fun leaveAsViewer(streamId: String) {
        viewModelScope.launch {
            repository.leaveAsViewer(streamId)
        }
    }

    fun sendMessage(stream: LiveStream, senderProfile: UserProfile?, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val result = repository.sendMessage(stream, senderProfile, text)
            if (result.isFailure) {
                _actionMessage.value = strings().msgLiveMessageFailed
            }
        }
    }

    fun deleteMessage(streamId: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteMessage(streamId, messageId)
        }
    }

    fun sendReaction(streamId: String, emoji: String) {
        viewModelScope.launch {
            val result = repository.sendReaction(streamId, emoji)
            if (result.isFailure) {
                _actionMessage.value = strings().msgLiveReactionFailed
            }
        }
    }

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
}
