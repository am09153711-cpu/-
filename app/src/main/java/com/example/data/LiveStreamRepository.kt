package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.LiveMessage
import com.example.model.LiveStream
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class LiveStreamRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must sign in with Google first.")

    fun observeActiveStreams(): Flow<List<LiveStream>> = flow {
        val uid = requireUserId()
        val path = "liveStreams"
        emitAll(
            db.collection("liveStreams")
                .whereEqualTo("status", "LIVE")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LiveStream::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.startedAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeStream(streamId: String): Flow<LiveStream?> = flow {
        val uid = requireUserId()
        if (streamId.isBlank()) throw IllegalArgumentException("Stream ID must not be blank")
        val path = "liveStreams/$streamId"
        emitAll(
            db.collection("liveStreams").document(streamId)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(
                        LiveStream::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(streamId: String): Flow<List<LiveMessage>> = flow {
        val uid = requireUserId()
        if (streamId.isBlank()) throw IllegalArgumentException("Stream ID must not be blank")
        val path = "liveStreams/$streamId/messages"
        emitAll(
            db.collection("liveStreams").document(streamId)
                .collection("messages")
                .whereEqualTo("streamStatus", "LIVE")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LiveMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val toLog = fsError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun startLiveStream(
        hostProfile: UserProfile?,
        title: String,
        category: String,
        streamUrl: String
    ): Result<String> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeTitle = title.trim().take(100)
        if (safeTitle.isBlank()) {
            return Result.failure(IllegalArgumentException("Title is required"))
        }
        val streamId = "live_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "liveStreams/$streamId"
        val user = auth.currentUser
        val hostName = hostProfile?.displayName?.takeIf { it.isNotBlank() }
            ?: user?.displayName?.takeIf { it.isNotBlank() }
            ?: "Y Tok Creator"
        val hostHandle = hostProfile?.handle?.takeIf { it.isNotBlank() }
            ?: "@ytok"
        val hostAvatar = hostProfile?.avatarUrl?.takeIf { it.isNotBlank() }
            ?: user?.photoUrl?.toString()?.takeIf { it.isNotBlank() }
        val cleanUrl = streamUrl.trim().take(1000).takeIf {
            it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true)
        }

        val payload = mapOf(
            "hostId" to uid,
            "hostName" to hostName.take(60),
            "hostHandle" to hostHandle.take(40),
            "hostAvatarUrl" to hostAvatar?.take(500),
            "title" to safeTitle,
            "category" to category.ifBlank { "سينمائي" }.take(30),
            "status" to "LIVE",
            "streamUrl" to cleanUrl,
            "micMuted" to false,
            "viewersCount" to 0L,
            "heartsCount" to 0L,
            "messagesCount" to 0L,
            "lastReactionSeq" to 0L,
            "startedAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        return try {
            db.collection("liveStreams").document(streamId).set(payload).await()
            Result.success(streamId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePreviewFrame(streamId: String, base64Frame: String): Result<Unit> {
        if (base64Frame.length > 120_000) return Result.success(Unit)
        val path = "liveStreams/$streamId"
        return try {
            db.collection("liveStreams").document(streamId).update(
                mapOf(
                    "previewFrameData" to base64Frame,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Silently log throttled frame errors without spamming user snackbars
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setMicMuted(streamId: String, muted: Boolean): Result<Unit> {
        val path = "liveStreams/$streamId"
        return try {
            db.collection("liveStreams").document(streamId).update(
                mapOf(
                    "micMuted" to muted,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setPinnedMessage(streamId: String, text: String): Result<Unit> {
        val path = "liveStreams/$streamId"
        return try {
            db.collection("liveStreams").document(streamId).update(
                mapOf(
                    "pinnedMessage" to text.trim().take(200),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun endLiveStream(streamId: String): Result<Unit> {
        val path = "liveStreams/$streamId"
        return try {
            db.collection("liveStreams").document(streamId).update(
                mapOf(
                    "status" to "ENDED",
                    "viewersCount" to 0L,
                    "endedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinAsViewer(streamId: String, displayName: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "liveStreams/$streamId/viewers/$uid"
        return try {
            val streamRef = db.collection("liveStreams").document(streamId)
            val viewerRef = streamRef.collection("viewers").document(uid)
            val existingViewer = viewerRef.get().await()
            if (existingViewer.exists()) return Result.success(Unit)

            val streamSnap = streamRef.get().await()
            if (streamSnap.getString("status") != "LIVE") return Result.success(Unit)

            val viewerPayload = mapOf(
                "streamId" to streamId,
                "userId" to uid,
                "displayName" to displayName.trim().ifBlank { "Y Tok Viewer" }.take(60),
                "joinedAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            batch.set(viewerRef, viewerPayload)
            batch.update(
                streamRef,
                mapOf(
                    "viewersCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun leaveAsViewer(streamId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val path = "liveStreams/$streamId/viewers/$uid"
        return try {
            val streamRef = db.collection("liveStreams").document(streamId)
            val viewerRef = streamRef.collection("viewers").document(uid)
            val existingViewer = viewerRef.get().await()
            if (!existingViewer.exists()) return Result.success(Unit)

            val streamSnap = streamRef.get().await()
            val isLive = streamSnap.exists() && streamSnap.getString("status") == "LIVE"
            val currentCount = streamSnap.getLong("viewersCount") ?: 0L

            if (isLive && currentCount > 0L) {
                val batch = db.batch()
                batch.delete(viewerRef)
                batch.update(
                    streamRef,
                    mapOf(
                        "viewersCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
            } else {
                viewerRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        stream: LiveStream,
        senderProfile: UserProfile?,
        text: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanText = text.trim().take(300)
        if (cleanText.isBlank()) return Result.success(Unit)
        val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "liveStreams/${stream.id}/messages/$msgId"
        val user = auth.currentUser
        val authorName = senderProfile?.displayName?.takeIf { it.isNotBlank() }
            ?: user?.displayName?.takeIf { it.isNotBlank() }
            ?: "Y Tok User"
        val authorAvatar = senderProfile?.avatarUrl?.takeIf { it.isNotBlank() }
            ?: user?.photoUrl?.toString()?.takeIf { it.isNotBlank() }

        val msgPayload = mapOf(
            "streamId" to stream.id,
            "streamHostId" to stream.hostId,
            "streamStatus" to "LIVE",
            "authorId" to uid,
            "authorName" to authorName.take(60),
            "authorAvatarUrl" to authorAvatar?.take(500),
            "hostBadge" to (uid == stream.hostId),
            "text" to cleanText,
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        return try {
            val streamRef = db.collection("liveStreams").document(stream.id)
            val msgRef = streamRef.collection("messages").document(msgId)
            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(
                streamRef,
                mapOf(
                    "messagesCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(streamId: String, messageId: String): Result<Unit> {
        val path = "liveStreams/$streamId/messages/$messageId"
        return try {
            db.collection("liveStreams").document(streamId)
                .collection("messages").document(messageId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun sendReaction(streamId: String, emoji: String): Result<Unit> {
        val path = "liveStreams/$streamId"
        return try {
            db.collection("liveStreams").document(streamId).update(
                mapOf(
                    "heartsCount" to FieldValue.increment(1L),
                    "lastReactionSeq" to FieldValue.increment(1L),
                    "lastReactionEmoji" to emoji.take(16),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
