package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.example.core.UiState
import com.example.core.stringsFor
import com.example.data.CommunityRepository
import com.example.model.BlockedUser
import com.example.model.Conversation
import com.example.model.DirectMessage
import com.example.model.NotificationItem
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

private const val COMM_TAG = "CommunityViewModel"
private const val COMM_STOP_TIMEOUT_MS = 5000L

@OptIn(ExperimentalCoroutinesApi::class)
class CommunityViewModel(
    private val repository: CommunityRepository,
    val currentUserId: String,
    private val languageProvider: () -> AppLanguage = { AppLanguage.ARABIC }
) : ViewModel() {

    private fun strings() = stringsFor(languageProvider())

    val savedVideoIds: StateFlow<Set<String>> = repository.observeSavedVideoIds()
        .catch { error ->
            val fsError = unwrapFirestoreException(error)
            if (fsError == null && error is CancellationException) throw error
            Log.w(COMM_TAG, "Error observing saved videos", fsError ?: error)
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(COMM_STOP_TIMEOUT_MS), emptySet())

    val blockedUsers: StateFlow<List<BlockedUser>> = repository.observeBlockedUsers()
        .catch { error ->
            val fsError = unwrapFirestoreException(error)
            if (fsError == null && error is CancellationException) throw error
            Log.w(COMM_TAG, "Error observing blocked users", fsError ?: error)
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(COMM_STOP_TIMEOUT_MS), emptyList())

    val notificationsState: StateFlow<UiState<List<NotificationItem>>> = repository.observeNotifications()
        .map<List<NotificationItem>, UiState<List<NotificationItem>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = unwrapFirestoreException(error)
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(COMM_TAG, "Error observing notifications", root)
            emit(UiState.Error(root.message ?: strings().notificationsTitle))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(COMM_STOP_TIMEOUT_MS), UiState.Loading)

    val conversationsState: StateFlow<UiState<List<Conversation>>> = repository.observeConversations()
        .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = unwrapFirestoreException(error)
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(COMM_TAG, "Error observing conversations", root)
            emit(UiState.Error(root.message ?: strings().messagesTitle))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(COMM_STOP_TIMEOUT_MS), UiState.Loading)

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    val directMessagesState: StateFlow<UiState<List<DirectMessage>>> = _activeConversationId
        .flatMapLatest { convId ->
            if (convId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeDirectMessages(convId)
                    .map<List<DirectMessage>, UiState<List<DirectMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsError = unwrapFirestoreException(error)
                        if (fsError == null && error is CancellationException) throw error
                        val root = fsError ?: error
                        Log.w(COMM_TAG, "Error observing direct messages", root)
                        emit(UiState.Error(root.message ?: strings().messagesTitle))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(COMM_STOP_TIMEOUT_MS), UiState.Success(emptyList()))

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun conversationIdFor(otherUserId: String): String =
        repository.conversationIdFor(currentUserId, otherUserId)

    fun openConversation(convId: String) {
        _activeConversationId.value = convId
    }

    fun closeConversation() {
        _activeConversationId.value = null
    }

    fun toggleSaveVideo(videoId: String) {
        val currentlySaved = videoId in savedVideoIds.value
        viewModelScope.launch {
            repository.toggleSaveVideo(videoId, currentlySaved)
                .onSuccess {
                    _actionMessage.value = if (currentlySaved) strings().msgVideoUnsaved else strings().msgVideoSaved
                }
                .onFailure {
                    _actionMessage.value = strings().msgSaveFailed
                }
        }
    }

    fun blockUser(targetUserId: String, targetName: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.blockUser(targetUserId, targetName)
                .onSuccess {
                    _actionMessage.value = strings().msgUserBlocked
                    onDone()
                }
                .onFailure {
                    _actionMessage.value = strings().msgBlockFailed
                }
        }
    }

    fun unblockUser(targetUserId: String) {
        viewModelScope.launch {
            repository.unblockUser(targetUserId)
                .onSuccess { _actionMessage.value = strings().msgUserUnblocked }
                .onFailure { _actionMessage.value = strings().msgBlockFailed }
        }
    }

    fun sendNotification(
        recipientId: String,
        actorProfile: UserProfile?,
        type: String,
        targetId: String = "",
        previewText: String = ""
    ) {
        viewModelScope.launch {
            repository.sendNotification(recipientId, actorProfile, type, targetId, previewText)
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    fun markAllRead() {
        val list = (notificationsState.value as? UiState.Success)?.data.orEmpty()
        val unreadIds = list.filter { !it.readState }.map { it.id }
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            repository.markAllNotificationsRead(unreadIds)
                .onSuccess { _actionMessage.value = strings().msgAllNotifsRead }
        }
    }

    fun sendDirectMessage(
        myProfile: UserProfile?,
        otherUserId: String,
        otherName: String,
        otherAvatar: String,
        text: String,
        onSent: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.sendDirectMessage(myProfile, otherUserId, otherName, otherAvatar, text)
                .onSuccess { convId ->
                    _activeConversationId.value = convId
                    onSent(convId)
                }
                .onFailure {
                    _actionMessage.value = strings().msgMessageSendFailed
                }
        }
    }

    fun submitReport(
        targetType: String,
        targetId: String,
        reason: String,
        details: String
    ) {
        viewModelScope.launch {
            repository.submitReport(targetType, targetId, reason, details)
                .onSuccess { _actionMessage.value = strings().msgReportSent }
                .onFailure { _actionMessage.value = strings().msgReportFailed }
        }
    }

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
}
