package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.UserProfile
import com.example.model.VideoComment
import com.example.model.VideoFilterPreset
import com.example.model.VideoPost
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.Firebase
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

class SocialRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("يجب تسجيل الدخول بحساب Google أولاً.")

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        if (userId.isBlank()) throw IllegalArgumentException("User ID must not be blank")
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snap ->
                    snap.toObject(
                        UserProfile::class.java,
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

    fun observePublicVideos(): Flow<List<VideoPost>> = flow {
        val uid = requireUserId()
        val path = "videos"
        emitAll(
            db.collection("videos")
                .whereEqualTo("visibility", "PUBLIC")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        VideoPost::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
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

    fun observeUserVideos(creatorId: String): Flow<List<VideoPost>> = flow {
        val uid = requireUserId()
        val path = "videos"
        emitAll(
            db.collection("videos")
                .whereEqualTo("creatorId", creatorId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        VideoPost::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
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

    fun observeFollowingIds(): Flow<Set<String>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/following"
        emitAll(
            db.collection("users").document(uid).collection("following")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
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

    fun observeLikedVideoIds(): Flow<Set<String>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/likedVideos"
        emitAll(
            db.collection("users").document(uid).collection("likedVideos")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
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

    fun observeComments(
        videoId: String,
        videoVisibility: String
    ): Flow<List<VideoComment>> = flow {
        val uid = requireUserId()
        val path = "videos/$videoId/comments"
        val query = if (videoVisibility == "PUBLIC") {
            db.collection("videos").document(videoId).collection("comments")
                .whereEqualTo("videoVisibility", "PUBLIC")
        } else {
            db.collection("videos").document(videoId).collection("comments")
                .whereEqualTo("videoCreatorId", uid)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(
                        VideoComment::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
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

    suspend fun ensureUserProfileAndStarterFeed(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val userDocPath = "users/$uid"
        return try {
            val userRef = db.collection("users").document(uid)
            val snapshot = userRef.get().await()
            val displayName = (user.displayName?.takeIf { it.isNotBlank() } ?: "مبدع واي توك").take(60)
            val safeHandle = ("@" + uid.take(8).lowercase()).take(40)
            val avatarUrl = user.photoUrl?.toString()?.take(500)

            if (!snapshot.exists()) {
                val profilePayload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName,
                    "handle" to safeHandle,
                    "bio" to "أصنع لحظاتي الإبداعية على واي توك",
                    "avatarUrl" to avatarUrl,
                    "publicProfile" to true,
                    "followersCount" to 0L,
                    "followingCount" to 0L,
                    "likesCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                userRef.set(profilePayload).await()
            }

            // Seed starter playable clips once if the public feed is empty
            val existingPublic = db.collection("videos")
                .whereEqualTo("visibility", "PUBLIC")
                .limit(1)
                .get()
                .await()

            if (existingPublic.isEmpty) {
                val starters = listOf(
                    StarterSeed(
                        caption = "أضواء المدينة ليلاً بتأثير النيون السينمائي",
                        hashtags = listOf("واي_توك", "نيون", "سينما"),
                        category = "سينمائي",
                        videoUri = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
                        filterId = VideoFilterPreset.NEON_CYBER.name,
                        musicTitle = "نبض النيون",
                        overlayText = "ليالي المدينة ✨"
                    ),
                    StarterSeed(
                        caption = "مغامرة سريعة ومونتاج احترافي بألوان دافئة",
                        hashtags = listOf("سفر", "فلوق", "مغامرة"),
                        category = "سفر",
                        videoUri = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
                        filterId = VideoFilterPreset.CINEMA_WARM.name,
                        musicTitle = "سراب الصحراء",
                        overlayText = "انطلق نحو الأفق 🎬"
                    ),
                    StarterSeed(
                        caption = "طاقة إيجابية وإيقاع متناغم مع فلاتر واي توك",
                        hashtags = listOf("موسيقى", "ترند", "إبداع"),
                        category = "موسيقى",
                        videoUri = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerFun.mp4",
                        filterId = VideoFilterPreset.MAGENTA_PULSE.name,
                        musicTitle = "إيقاع الأفق",
                        overlayText = "عيش اللحظة ⚡"
                    )
                )

                val batch = db.batch()
                starters.forEach { seed ->
                    val vidRef = db.collection("videos").document()
                    val payload = mapOf(
                        "creatorId" to uid,
                        "creatorName" to displayName,
                        "creatorHandle" to safeHandle,
                        "creatorAvatarUrl" to avatarUrl,
                        "caption" to seed.caption,
                        "hashtags" to seed.hashtags,
                        "category" to seed.category,
                        "videoUri" to seed.videoUri,
                        "filterId" to seed.filterId,
                        "playbackSpeed" to 1.0,
                        "rotationDegrees" to 0,
                        "musicTitle" to seed.musicTitle,
                        "overlayText" to seed.overlayText,
                        "durationMs" to 15000L,
                        "visibility" to "PUBLIC",
                        "likesCount" to 0L,
                        "commentsCount" to 0L,
                        "sharesCount" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null } as Map<String, Any>
                    batch.set(vidRef, payload)
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userDocPath)
            Result.failure(e)
        }
    }

    suspend fun publishVideo(
        profile: UserProfile?,
        caption: String,
        hashtags: List<String>,
        category: String,
        videoUri: String,
        thumbnailData: String,
        filterId: String,
        playbackSpeed: Double,
        rotationDegrees: Int,
        musicTitle: String,
        overlayText: String,
        durationMs: Long,
        visibility: String = "PUBLIC"
    ): Result<String> {
        val docRef = db.collection("videos").document()
        val path = docRef.path
        return try {
            val uid = requireUserId()
            val cleanCaption = caption.trim().take(300)
            val cleanTags = hashtags.map { it.trim().removePrefix("#") }
                .filter { it.isNotBlank() }
                .take(10)
            val safeName = (profile?.displayName?.takeIf { it.isNotBlank() } ?: "مبدع واي توك").take(60)
            val safeHandle = (profile?.handle?.takeIf { it.isNotBlank() } ?: "@${uid.take(8)}").take(40)
            val safeAvatar = profile?.avatarUrl?.takeIf { it.isNotBlank() }?.take(500)
            val safeThumb = thumbnailData.takeIf { it.isNotBlank() && it.length <= 120_000 }
            val safeMusic = musicTitle.takeIf { it.isNotBlank() }?.take(80)
            val safeOverlay = overlayText.takeIf { it.isNotBlank() }?.take(120)

            val payload = mapOf(
                "creatorId" to uid,
                "creatorName" to safeName,
                "creatorHandle" to safeHandle,
                "creatorAvatarUrl" to safeAvatar,
                "caption" to cleanCaption,
                "hashtags" to cleanTags,
                "category" to category.take(30).ifBlank { "سينمائي" },
                "videoUri" to videoUri.take(1000),
                "thumbnailData" to safeThumb,
                "filterId" to filterId.take(40).ifBlank { VideoFilterPreset.ORIGINAL.name },
                "playbackSpeed" to playbackSpeed.coerceIn(0.25, 4.0),
                "rotationDegrees" to rotationDegrees.coerceIn(0, 270),
                "musicTitle" to safeMusic,
                "overlayText" to safeOverlay,
                "durationMs" to durationMs.coerceIn(0L, 600_000L),
                "visibility" to if (visibility == "PRIVATE") "PRIVATE" else "PUBLIC",
                "likesCount" to 0L,
                "commentsCount" to 0L,
                "sharesCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleLike(video: VideoPost, currentlyLiked: Boolean): Result<Unit> {
        val path = "videos/${video.id}"
        return try {
            val uid = requireUserId()
            require(video.id.isNotBlank()) { "Video ID must not be blank" }

            val videoRef = db.collection("videos").document(video.id)
            val likeRef = videoRef.collection("likes").document(uid)
            val userLikedRef = db.collection("users").document(uid)
                .collection("likedVideos").document(video.id)

            val batch = db.batch()
            if (!currentlyLiked) {
                batch.set(
                    likeRef,
                    mapOf(
                        "userId" to uid,
                        "videoId" to video.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    userLikedRef,
                    mapOf(
                        "userId" to uid,
                        "videoId" to video.id,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    videoRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.delete(likeRef)
                batch.delete(userLikedRef)
                batch.update(
                    videoRef,
                    mapOf(
                        "likesCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFollow(
        targetUserId: String,
        targetName: String,
        targetHandle: String,
        currentlyFollowing: Boolean
    ): Result<Unit> {
        val path = "users/$targetUserId"
        return try {
            val uid = requireUserId()
            if (uid == targetUserId || targetUserId.isBlank()) {
                return Result.success(Unit)
            }
            val myFollowRef = db.collection("users").document(uid)
                .collection("following").document(targetUserId)
            val targetUserRef = db.collection("users").document(targetUserId)
            val myUserRef = db.collection("users").document(uid)

            val batch = db.batch()
            if (!currentlyFollowing) {
                batch.set(
                    myFollowRef,
                    mapOf(
                        "targetUserId" to targetUserId,
                        "targetDisplayName" to targetName.take(60),
                        "targetHandle" to targetHandle.take(40),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    targetUserRef,
                    mapOf(
                        "followersCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    myUserRef,
                    mapOf(
                        "followingCount" to FieldValue.increment(1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.delete(myFollowRef)
                batch.update(
                    targetUserRef,
                    mapOf(
                        "followersCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    myUserRef,
                    mapOf(
                        "followingCount" to FieldValue.increment(-1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addComment(
        video: VideoPost,
        profile: UserProfile?,
        text: String
    ): Result<Unit> {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > 400) {
            return Result.failure(IllegalArgumentException("يجب أن يكون التعليق بين 1 و 400 حرف."))
        }
        val videoRef = db.collection("videos").document(video.id)
        val commentRef = videoRef.collection("comments").document()
        return try {
            val uid = requireUserId()
            val safeName = (profile?.displayName?.takeIf { it.isNotBlank() } ?: "مستخدم واي توك").take(60)
            val safeAvatar = profile?.avatarUrl?.takeIf { it.isNotBlank() }?.take(500)

            val payload = mapOf(
                "videoId" to video.id,
                "videoCreatorId" to video.creatorId,
                "videoVisibility" to video.visibility,
                "authorId" to uid,
                "authorName" to safeName,
                "authorAvatarUrl" to safeAvatar,
                "text" to trimmed,
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            val batch = db.batch()
            batch.set(commentRef, payload)
            batch.update(
                videoRef,
                mapOf(
                    "commentsCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, commentRef.path)
            Result.failure(e)
        }
    }

    suspend fun incrementShareCount(videoId: String): Result<Unit> {
        val path = "videos/$videoId"
        return try {
            requireUserId()
            db.collection("videos").document(videoId).update(
                mapOf(
                    "sharesCount" to FieldValue.increment(1L),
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

    suspend fun updateUserProfile(
        displayName: String,
        handle: String,
        bio: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid
        val path = "users/${uid ?: "unauthenticated"}"
        return try {
            val safeUid = requireUserId()
            val cleanName = displayName.trim().take(60)
            val cleanHandle = handle.trim().take(40)
            val cleanBio = bio.trim().take(200)
            require(cleanName.isNotEmpty()) { "الاسم مطلوب" }
            require(cleanHandle.length >= 2) { "اسم المستخدم يجب أن لا يقل عن حرفين" }

            db.collection("users").document(safeUid).update(
                mapOf(
                    "displayName" to cleanName,
                    "handle" to cleanHandle,
                    "bio" to cleanBio,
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

    suspend fun updateVideoVisibility(videoId: String, newVisibility: String): Result<Unit> {
        val path = "videos/$videoId"
        return try {
            requireUserId()
            val vis = if (newVisibility == "PRIVATE") "PRIVATE" else "PUBLIC"
            db.collection("videos").document(videoId).update(
                mapOf(
                    "visibility" to vis,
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

    suspend fun deleteVideo(videoId: String): Result<Unit> {
        val path = "videos/$videoId"
        return try {
            requireUserId()
            db.collection("videos").document(videoId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private data class StarterSeed(
        val caption: String,
        val hashtags: List<String>,
        val category: String,
        val videoUri: String,
        val filterId: String,
        val musicTitle: String,
        val overlayText: String
    )
}
