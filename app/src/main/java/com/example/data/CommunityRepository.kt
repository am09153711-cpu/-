package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.BlockedUser
import com.example.model.Conversation
import com.example.model.DirectMessage
import com.example.model.NotificationItem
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
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CommunityRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must sign in with Google first.")

    // --- Saved Videos (Bookmarks) ---
    fun observeSavedVideoIds(): Flow<Set<String>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/savedVideos"
        emitAll(
            db.collection("users").document(uid)
                .collection("savedVideos")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .catch { error ->
                    logFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun toggleSaveVideo(videoId: String, currentlySaved: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/savedVideos/$videoId"
        return try {
            val ref = db.collection("users").document(uid).collection("savedVideos").document(videoId)
            if (currentlySaved) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "videoId" to videoId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Blocked Users ---
    fun observeBlockedUsers(): Flow<List<BlockedUser>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/blockedUsers"
        emitAll(
            db.collection("users").document(uid)
                .collection("blockedUsers")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        BlockedUser::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun blockUser(targetUserId: String, targetDisplayName: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (uid == targetUserId || targetUserId.isBlank()) return Result.success(Unit)
        val path = "users/$uid/blockedUsers/$targetUserId"
        return try {
            val payload = mapOf(
                "userId" to uid,
                "targetUserId" to targetUserId,
                "targetDisplayName" to targetDisplayName.take(60),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(uid)
                .collection("blockedUsers").document(targetUserId)
                .set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun unblockUser(targetUserId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/blockedUsers/$targetUserId"
        return try {
            db.collection("users").document(uid)
                .collection("blockedUsers").document(targetUserId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Notifications ---
    fun observeNotifications(): Flow<List<NotificationItem>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid)
                .collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        NotificationItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun sendNotification(
        recipientId: String,
        actorProfile: UserProfile?,
        type: String,
        targetId: String = "",
        previewText: String = ""
    ) {
        val uid = auth.currentUser?.uid ?: return
        if (recipientId.isBlank() || recipientId == uid) return
        val notifId = "n_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "users/$recipientId/notifications/$notifId"
        val user = auth.currentUser
        val actorName = actorProfile?.displayName?.takeIf { it.isNotBlank() }
            ?: user?.displayName?.takeIf { it.isNotBlank() }
            ?: "Y Tok User"
        val actorAvatar = actorProfile?.avatarUrl?.takeIf { it.isNotBlank() }
            ?: user?.photoUrl?.toString()?.takeIf { it.isNotBlank() }
        val payload = mapOf(
            "recipientId" to recipientId,
            "actorId" to uid,
            "actorName" to actorName.take(60),
            "actorAvatarUrl" to actorAvatar?.take(500),
            "type" to type,
            "targetId" to targetId.takeIf { it.isNotBlank() }?.take(128),
            "previewText" to previewText.takeIf { it.isNotBlank() }?.take(160),
            "readState" to false,
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        try {
            db.collection("users").document(recipientId)
                .collection("notifications").document(notifId)
                .set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/notifications/$notificationId"
        return try {
            db.collection("users").document(uid)
                .collection("notifications").document(notificationId)
                .update(mapOf("readState" to true)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(unreadIds: List<String>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        if (unreadIds.isEmpty()) return Result.success(Unit)
        return try {
            val batch = db.batch()
            unreadIds.take(50).forEach { id ->
                val ref = db.collection("users").document(uid).collection("notifications").document(id)
                batch.update(ref, mapOf("readState" to true))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/notifications")
            Result.failure(e)
        }
    }

    // --- Direct Messages & Conversations ---
    fun conversationIdFor(uidA: String, uidB: String): String {
        val sorted = listOf(uidA, uidB).sorted()
        return "${sorted[0]}_${sorted[1]}"
    }

    fun observeConversations(): Flow<List<Conversation>> = flow {
        val uid = requireUserId()
        val path = "conversations"
        emitAll(
            db.collection("conversations")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        Conversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.lastMessageAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeDirectMessages(conversationId: String): Flow<List<DirectMessage>> = flow {
        val uid = requireUserId()
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations").document(conversationId)
                .collection("messages")
                .whereArrayContains("participantIds", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        DirectMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun sendDirectMessage(
        myProfile: UserProfile?,
        otherUserId: String,
        otherName: String,
        otherAvatar: String,
        text: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val cleanText = text.trim().take(500)
        if (cleanText.isBlank() || otherUserId.isBlank() || otherUserId == uid) {
            return Result.failure(IllegalArgumentException("Invalid message"))
        }
        val sortedIds = listOf(uid, otherUserId).sorted()
        val convId = "${sortedIds[0]}_${sortedIds[1]}"
        val convRef = db.collection("conversations").document(convId)
        val msgId = "dm_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val msgRef = convRef.collection("messages").document(msgId)

        val myName = myProfile?.displayName?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.displayName?.takeIf { it.isNotBlank() }
            ?: "Y Tok User"
        val myAvatar = myProfile?.avatarUrl?.takeIf { it.isNotBlank() }
            ?: auth.currentUser?.photoUrl?.toString().orEmpty()

        val namesMap = mapOf(
            uid to myName.take(60),
            otherUserId to otherName.ifBlank { "Y Tok Creator" }.take(60)
        )
        val avatarsMap = mapOf(
            uid to myAvatar.take(500),
            otherUserId to otherAvatar.take(500)
        )

        return try {
            val convSnap = convRef.get().await()
            val batch = db.batch()
            if (!convSnap.exists()) {
                batch.set(
                    convRef,
                    mapOf(
                        "participantIds" to sortedIds,
                        "participantNames" to namesMap,
                        "participantAvatars" to avatarsMap,
                        "lastMessageText" to cleanText.take(300),
                        "lastMessageSenderId" to uid,
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    convRef,
                    mapOf(
                        "participantNames" to namesMap,
                        "participantAvatars" to avatarsMap,
                        "lastMessageText" to cleanText.take(300),
                        "lastMessageSenderId" to uid,
                        "lastMessageAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.set(
                msgRef,
                mapOf(
                    "conversationId" to convId,
                    "participantIds" to sortedIds,
                    "senderId" to uid,
                    "senderName" to myName.take(60),
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            sendNotification(
                recipientId = otherUserId,
                actorProfile = myProfile,
                type = "MESSAGE",
                targetId = convId,
                previewText = cleanText.take(120)
            )
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "conversations/$convId")
            Result.failure(e)
        }
    }

    // --- Reports ---
    suspend fun submitReport(
        targetType: String,
        targetId: String,
        reason: String,
        details: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val reportId = "rep_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "reports/$reportId"
        val payload = mapOf(
            "reporterId" to uid,
            "targetType" to targetType.uppercase(),
            "targetId" to targetId.take(128),
            "reason" to reason.trim().ifBlank { "Other" }.take(200),
            "details" to details.trim().takeIf { it.isNotBlank() }?.take(400),
            "status" to "OPEN",
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        return try {
            db.collection("reports").document(reportId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private fun logFlowError(error: Throwable, op: OperationType, path: String, uid: String) {
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) return
        val toLog = fsError ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(toLog, op, path)
        }
    }
}
