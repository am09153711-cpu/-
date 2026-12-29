package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLanguage
import com.example.core.UiState
import com.example.core.stringsFor
import com.example.data.SocialRepository
import com.example.model.UserProfile
import com.example.model.VideoComment
import com.example.model.VideoPost
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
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

private const val TAG = "FeedViewModel"
private const val STOP_TIMEOUT_MS = 5000L

@OptIn(ExperimentalCoroutinesApi::class)
class FeedViewModel(
    private val repository: SocialRepository,
    val currentUserId: String,
    private val languageProvider: () -> AppLanguage = { AppLanguage.ARABIC }
) : ViewModel() {

    private fun strings() = stringsFor(languageProvider())

    init {
        viewModelScope.launch {
            val user = Firebase.auth.currentUser
            if (user != null && user.uid == currentUserId) {
                repository.ensureUserProfileAndStarterFeed(user)
            }
        }
    }

    val userProfile: StateFlow<UserProfile?> = repository.observeUserProfile(currentUserId)
        .catch { error ->
            val fsError = unwrapFirestoreException(error)
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing profile", fsError ?: error)
            emit(null)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val publicVideosState: StateFlow<UiState<List<VideoPost>>> = repository.observePublicVideos()
        .map<List<VideoPost>, UiState<List<VideoPost>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = unwrapFirestoreException(error)
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(TAG, "Error observing public videos", root)
            emit(UiState.Error(root.message ?: strings().feedLoadError))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val myVideosState: StateFlow<UiState<List<VideoPost>>> = repository.observeUserVideos(currentUserId)
        .map<List<VideoPost>, UiState<List<VideoPost>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = unwrapFirestoreException(error)
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(TAG, "Error observing user videos", root)
            emit(UiState.Error(root.message ?: strings().feedLoadError))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val followingIds: StateFlow<Set<String>> = repository.observeFollowingIds()
        .catch { error ->
            val fsError = unwrapFirestoreException(error)
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing following", fsError ?: error)
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val likedVideoIds: StateFlow<Set<String>> = repository.observeLikedVideoIds()
        .catch { error ->
            val fsError = unwrapFirestoreException(error)
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing liked videos", fsError ?: error)
            emit(emptySet())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    private val _selectedVideoForComments = MutableStateFlow<VideoPost?>(null)
    val selectedVideoForComments: StateFlow<VideoPost?> = _selectedVideoForComments.asStateFlow()

    val commentsState: StateFlow<UiState<List<VideoComment>>> = _selectedVideoForComments
        .flatMapLatest { video ->
            if (video == null) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeComments(video.id, video.visibility)
                    .map<List<VideoComment>, UiState<List<VideoComment>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsError = unwrapFirestoreException(error)
                        if (fsError == null && error is CancellationException) throw error
                        val root = fsError ?: error
                        Log.w(TAG, "Error observing comments", root)
                        emit(UiState.Error(root.message ?: strings().exploreLoadError))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Success(emptyList()))

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun openComments(video: VideoPost) {
        _selectedVideoForComments.value = video
    }

    fun closeComments() {
        _selectedVideoForComments.value = null
    }

    fun toggleLike(video: VideoPost) {
        val currentlyLiked = video.id in likedVideoIds.value
        viewModelScope.launch {
            repository.toggleLike(video, currentlyLiked).onFailure {
                _actionMessage.value = it.localizedMessage ?: strings().msgLikeFailed
            }
        }
    }

    fun toggleFollow(video: VideoPost) {
        toggleFollowUser(video.creatorId, video.creatorName, video.creatorHandle)
    }

    fun toggleFollowUser(targetUserId: String, targetName: String, targetHandle: String) {
        if (targetUserId == currentUserId || targetUserId.isBlank()) return
        val currentlyFollowing = targetUserId in followingIds.value
        viewModelScope.launch {
            repository.toggleFollow(
                targetUserId = targetUserId,
                targetName = targetName,
                targetHandle = targetHandle,
                currentlyFollowing = currentlyFollowing
            ).onFailure {
                _actionMessage.value = it.localizedMessage ?: strings().msgFollowFailed
            }
        }
    }

    fun sendComment(text: String) {
        val video = _selectedVideoForComments.value ?: return
        viewModelScope.launch {
            repository.addComment(video, userProfile.value, text)
                .onFailure {
                    _actionMessage.value = it.localizedMessage ?: strings().msgCommentFailed
                }
        }
    }

    fun recordShare(videoId: String) {
        viewModelScope.launch {
            repository.incrementShareCount(videoId)
        }
    }

    fun updateProfile(displayName: String, handle: String, bio: String) {
        viewModelScope.launch {
            repository.updateUserProfile(displayName, handle, bio)
                .onSuccess { _actionMessage.value = strings().msgProfileUpdated }
                .onFailure { _actionMessage.value = it.localizedMessage ?: strings().msgProfileUpdateFailed }
        }
    }

    fun toggleVideoVisibility(video: VideoPost) {
        val next = if (video.visibility == "PUBLIC") "PRIVATE" else "PUBLIC"
        viewModelScope.launch {
            repository.updateVideoVisibility(video.id, next)
                .onSuccess {
                    _actionMessage.value = if (next == "PUBLIC") {
                        strings().msgMadePublic
                    } else {
                        strings().msgMadePrivate
                    }
                }
                .onFailure {
                    _actionMessage.value = it.localizedMessage ?: strings().msgVisibilityFailed
                }
        }
    }

    fun deleteVideo(videoId: String) {
        viewModelScope.launch {
            repository.deleteVideo(videoId)
                .onSuccess { _actionMessage.value = strings().msgVideoDeleted }
                .onFailure { _actionMessage.value = it.localizedMessage ?: strings().msgDeleteFailed }
        }
    }

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
}
