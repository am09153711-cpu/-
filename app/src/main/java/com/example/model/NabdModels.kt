package com.example.model

import androidx.annotation.Keep
import com.example.core.AppLanguage
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val handle: String = "",
    val bio: String = "",
    val avatarUrl: String = "",
    val publicProfile: Boolean = true,
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val likesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VideoPost(
    @DocumentId val id: String = "",
    val creatorId: String = "",
    val creatorName: String = "",
    val creatorHandle: String = "",
    val creatorAvatarUrl: String = "",
    val caption: String = "",
    val hashtags: List<String> = emptyList(),
    val category: String = "سينمائي",
    val videoUri: String = "",
    val thumbnailData: String = "",
    val filterId: String = VideoFilterPreset.ORIGINAL.name,
    val playbackSpeed: Double = 1.0,
    val rotationDegrees: Int = 0,
    val musicTitle: String = "",
    val overlayText: String = "",
    val durationMs: Long = 15000L,
    val visibility: String = "PUBLIC",
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val sharesCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VideoComment(
    @DocumentId val id: String = "",
    val videoId: String = "",
    val videoCreatorId: String = "",
    val videoVisibility: String = "PUBLIC",
    val authorId: String = "",
    val authorName: String = "",
    val authorAvatarUrl: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowingRecord(
    @DocumentId val id: String = "",
    val targetUserId: String = "",
    val targetDisplayName: String = "",
    val targetHandle: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserLikedVideo(
    @DocumentId val id: String = "",
    val userId: String = "",
    val videoId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiveStream(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val hostHandle: String = "",
    val hostAvatarUrl: String = "",
    val title: String = "",
    val category: String = "سينمائي",
    val status: String = "LIVE",
    val streamUrl: String = "",
    val previewFrameData: String = "",
    val pinnedMessage: String = "",
    val micMuted: Boolean = false,
    val viewersCount: Long = 0L,
    val heartsCount: Long = 0L,
    val messagesCount: Long = 0L,
    val lastReactionEmoji: String = "❤️",
    val lastReactionSeq: Long = 0L,
    @ServerTimestamp val startedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @ServerTimestamp val endedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiveMessage(
    @DocumentId val id: String = "",
    val streamId: String = "",
    val streamHostId: String = "",
    val streamStatus: String = "LIVE",
    val authorId: String = "",
    val authorName: String = "",
    val authorAvatarUrl: String = "",
    val hostBadge: Boolean = false,
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiveViewer(
    @DocumentId val id: String = "",
    val streamId: String = "",
    val userId: String = "",
    val displayName: String = "",
    @ServerTimestamp val joinedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val recipientId: String = "",
    val actorId: String = "",
    val actorName: String = "",
    val actorAvatarUrl: String = "",
    val type: String = "LIKE",
    val targetId: String = "",
    val previewText: String = "",
    val readState: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantIds: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantAvatars: Map<String, String> = emptyMap(),
    val lastMessageText: String = "",
    val lastMessageSenderId: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val participantIds: List<String> = emptyList(),
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlockedUser(
    @DocumentId val id: String = "",
    val userId: String = "",
    val targetUserId: String = "",
    val targetDisplayName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class StudioDraft(
    val id: String,
    val sourceUri: String,
    val totalDurationMs: Long,
    val trimStartMs: Long,
    val trimEndMs: Long,
    val playbackSpeed: Float,
    val rotationDegrees: Int,
    val filterId: String,
    val overlayText: String,
    val overlayColorHex: Long,
    val stickerEmoji: String,
    val musicTrackName: String,
    val muteOriginalAudio: Boolean,
    val caption: String,
    val hashtags: String,
    val category: String,
    val savedAtMs: Long
)

enum class VideoFilterPreset(
    val arabicLabel: String,
    val englishLabel: String,
    val accentHex: Long
) {
    ORIGINAL("الأصلي", "Original", 0xFFA0A5B5),
    NEON_CYBER("نيون سايبر", "Neon Cyber", 0xFF05D9E8),
    CINEMA_WARM("سينمائي دافئ", "Warm Cinema", 0xFFFFBE0B),
    MAGENTA_PULSE("نبض وردي", "Magenta Pulse", 0xFFFF2A6D),
    NOIR_BW("أبيض وأسود", "Noir B&W", 0xFFE0E0E0),
    NIGHT_GLOW("توهج ليلي", "Night Glow", 0xFF9D4EDD);

    fun label(language: AppLanguage): String =
        if (language == AppLanguage.ARABIC) arabicLabel else englishLabel

    companion object {
        fun fromId(id: String): VideoFilterPreset =
            entries.firstOrNull { it.name == id } ?: ORIGINAL
    }
}

enum class MusicTrackPreset(
    val arabicTitle: String,
    val englishTitle: String,
    val moodLabel: String,
    val englishMoodLabel: String,
    val baseFreqHz: Double,
    val bpm: Int
) {
    NONE("الصوت الأصلي", "Original Audio", "بدون موسيقى", "No music", 0.0, 0),
    NEON_PULSE("نبض النيون", "Neon Pulse", "إلكتروني حالم", "Dreamy synth", 220.0, 118),
    DESERT_SYNTH("سراب الصحراء", "Desert Synth", "سينمائي شرقي", "Oriental cinema", 196.0, 96),
    LOFI_NIGHT("ليل المدينة", "City Night Lo-Fi", "لو-فاي هادئ", "Chill lo-fi", 164.8, 84),
    CINEMA_DRUM("إيقاع الأفق", "Horizon Beat", "حماسي سريع", "Upbeat pulse", 261.6, 128);

    fun title(language: AppLanguage): String =
        if (language == AppLanguage.ARABIC) arabicTitle else englishTitle

    fun mood(language: AppLanguage): String =
        if (language == AppLanguage.ARABIC) moodLabel else englishMoodLabel

    companion object {
        fun fromTitle(title: String): MusicTrackPreset =
            entries.firstOrNull {
                it.arabicTitle == title || it.englishTitle == title || it.name == title
            } ?: NONE
    }
}

data class VideoEditConfig(
    val sourceUri: String = "",
    val totalDurationMs: Long = 15_000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 15_000L,
    val playbackSpeed: Float = 1.0f,
    val rotationDegrees: Int = 0,
    val filterPreset: VideoFilterPreset = VideoFilterPreset.ORIGINAL,
    val overlayText: String = "",
    val overlayColorHex: Long = 0xFFFF2A6D,
    val stickerEmoji: String = "",
    val musicTrack: MusicTrackPreset = MusicTrackPreset.NONE,
    val muteOriginalAudio: Boolean = false
)

object NabdCategories {
    val all = listOf("الكل", "سينمائي", "سفر", "تقنية", "موسيقى", "كوميديا", "رياضة")
    val publishable = listOf("سينمائي", "سفر", "تقنية", "موسيقى", "كوميديا", "رياضة")
    val stickers = listOf("", "✨", "🔥", "🎬", "💫", "🎵", "⚡", "💜")

    private val englishMap = mapOf(
        "الكل" to "All",
        "سينمائي" to "Cinematic",
        "سفر" to "Travel",
        "تقنية" to "Tech",
        "موسيقى" to "Music",
        "كوميديا" to "Comedy",
        "رياضة" to "Sports"
    )

    fun displayLabel(categoryKey: String, language: AppLanguage): String =
        if (language == AppLanguage.ARABIC) {
            categoryKey
        } else {
            englishMap[categoryKey] ?: categoryKey
        }
}

data class VideoTemplate(
    val id: String,
    val arabicTitle: String,
    val englishTitle: String,
    val arabicSubtitle: String,
    val englishSubtitle: String,
    val category: String,
    val filterPreset: VideoFilterPreset,
    val playbackSpeed: Float,
    val suggestedDurationMs: Long,
    val musicTrack: MusicTrackPreset,
    val muteOriginalAudio: Boolean,
    val overlayTextArabic: String,
    val overlayTextEnglish: String,
    val overlayColorHex: Long,
    val stickerEmoji: String,
    val captionArabic: String,
    val captionEnglish: String,
    val hashtagsArabic: String,
    val hashtagsEnglish: String,
    val gradientStartHex: Long,
    val gradientEndHex: Long
) {
    fun title(language: AppLanguage): String =
        if (language == AppLanguage.ARABIC) arabicTitle else englishTitle

    fun subtitle(language: AppLanguage): String =
        if (language == AppLanguage.ARABIC) arabicSubtitle else englishSubtitle

    fun overlayText(language: AppLanguage): String =
        if (language == AppLanguage.ARABIC) overlayTextArabic else overlayTextEnglish

    fun caption(language: AppLanguage): String =
        if (language == AppLanguage.ARABIC) captionArabic else captionEnglish

    fun hashtags(language: AppLanguage): String =
        if (language == AppLanguage.ARABIC) hashtagsArabic else hashtagsEnglish
}

object NabdTemplates {
    val all: List<VideoTemplate> = listOf(
        VideoTemplate(
            id = "neon_cyber_pulse",
            arabicTitle = "نبض نيون السريع",
            englishTitle = "Neon Cyber Pulse",
            arabicSubtitle = "إيقاع سريع وألوان نيون مستقبلية",
            englishSubtitle = "Fast-paced cuts with cyber neon colors",
            category = "سينمائي",
            filterPreset = VideoFilterPreset.NEON_CYBER,
            playbackSpeed = 1.5f,
            suggestedDurationMs = 12_000L,
            musicTrack = MusicTrackPreset.NEON_PULSE,
            muteOriginalAudio = true,
            overlayTextArabic = "ليالي النيون",
            overlayTextEnglish = "Neon Nights",
            overlayColorHex = 0xFF05D9E8,
            stickerEmoji = "⚡",
            captionArabic = "أجواء النيون والإيقاع السريع ✨",
            captionEnglish = "Neon lights & fast beat vibes ✨",
            hashtagsArabic = "واي_توك نيون سايبر مونتاج",
            hashtagsEnglish = "YTok Neon Cyber Reels",
            gradientStartHex = 0xFF05D9E8,
            gradientEndHex = 0xFF9D4EDD
        ),
        VideoTemplate(
            id = "warm_travel_reel",
            arabicTitle = "رحلة سينمائية دافئة",
            englishTitle = "Warm Travel Reel",
            arabicSubtitle = "ألوان ذهبية ناعمة لفلوقات السفر",
            englishSubtitle = "Golden cinema tones for travel stories",
            category = "سفر",
            filterPreset = VideoFilterPreset.CINEMA_WARM,
            playbackSpeed = 1.0f,
            suggestedDurationMs = 15_000L,
            musicTrack = MusicTrackPreset.DESERT_SYNTH,
            muteOriginalAudio = true,
            overlayTextArabic = "لحظات لا تُنسى",
            overlayTextEnglish = "Unforgettable Moments",
            overlayColorHex = 0xFFFFBE0B,
            stickerEmoji = "🎬",
            captionArabic = "مغامرة جديدة بألوان سينمائية دافئة",
            captionEnglish = "New adventure in warm cinematic tones",
            hashtagsArabic = "سفر مغامرة فلوق سينما",
            hashtagsEnglish = "Travel Adventure Vlog Cinema",
            gradientStartHex = 0xFFFFBE0B,
            gradientEndHex = 0xFFFF2A6D
        ),
        VideoTemplate(
            id = "viral_beat_drop",
            arabicTitle = "إيقاع ترندي حماسي",
            englishTitle = "Viral Beat Drop",
            arabicSubtitle = "حركة مضاعفة 2x مع إيقاع صاخب",
            englishSubtitle = "2x energetic speed synced to a bold beat",
            category = "موسيقى",
            filterPreset = VideoFilterPreset.MAGENTA_PULSE,
            playbackSpeed = 2.0f,
            suggestedDurationMs = 10_000L,
            musicTrack = MusicTrackPreset.CINEMA_DRUM,
            muteOriginalAudio = true,
            overlayTextArabic = "طاقة بلا حدود",
            overlayTextEnglish = "Unstoppable Energy",
            overlayColorHex = 0xFFFF2A6D,
            stickerEmoji = "🔥",
            captionArabic = "على إيقاع واي توك السريع 🔥",
            captionEnglish = "Riding the high-energy beat 🔥",
            hashtagsArabic = "ترند موسيقى إيقاع واي_توك",
            hashtagsEnglish = "Trending Music Beat YTok",
            gradientStartHex = 0xFFFF2A6D,
            gradientEndHex = 0xFFFFBE0B
        ),
        VideoTemplate(
            id = "slow_mo_noir",
            arabicTitle = "مشهد درامي بطيء",
            englishTitle = "Slow-Mo Noir",
            arabicSubtitle = "أبيض وأسود كلاسيكي بحركة بطيئة 0.5x",
            englishSubtitle = "Classic monochrome at dreamy 0.5x slow-mo",
            category = "سينمائي",
            filterPreset = VideoFilterPreset.NOIR_BW,
            playbackSpeed = 0.5f,
            suggestedDurationMs = 15_000L,
            musicTrack = MusicTrackPreset.LOFI_NIGHT,
            muteOriginalAudio = true,
            overlayTextArabic = "تفاصيل اللحظة",
            overlayTextEnglish = "Every Detail Counts",
            overlayColorHex = 0xFFFFFFFF,
            stickerEmoji = "💫",
            captionArabic = "لقطة بالأبيض والأسود بحركة بطيئة",
            captionEnglish = "Monochrome slow-motion cinema frame",
            hashtagsArabic = "سينما دراما أبيض_وأسود",
            hashtagsEnglish = "Cinema Noir SlowMo Art",
            gradientStartHex = 0xFF6B7280,
            gradientEndHex = 0xFF1F2937
        ),
        VideoTemplate(
            id = "tech_spotlight",
            arabicTitle = "مراجعة تقنية سريعة",
            englishTitle = "Tech Spotlight",
            arabicSubtitle = "يحافظ على صوتك مع لمسة تقنية أنيقة",
            englishSubtitle = "Keeps your voice crisp with clean neon framing",
            category = "تقنية",
            filterPreset = VideoFilterPreset.NEON_CYBER,
            playbackSpeed = 1.0f,
            suggestedDurationMs = 20_000L,
            musicTrack = MusicTrackPreset.NONE,
            muteOriginalAudio = false,
            overlayTextArabic = "مراجعة سريعة",
            overlayTextEnglish = "Quick Review",
            overlayColorHex = 0xFF05D9E8,
            stickerEmoji = "✨",
            captionArabic = "نظرة سريعة على أحدث التقنيات",
            captionEnglish = "A quick look at the latest tech",
            hashtagsArabic = "تقنية مراجعة شروحات",
            hashtagsEnglish = "Tech Review Gadget Tips",
            gradientStartHex = 0xFF00B4D8,
            gradientEndHex = 0xFF03045E
        ),
        VideoTemplate(
            id = "night_glow_vibe",
            arabicTitle = "توهج سهرة ليلية",
            englishTitle = "Night Glow Vibe",
            arabicSubtitle = "توهج بنفسجي وموسيقى إلكترونية حالمة",
            englishSubtitle = "Violet night glow with dreamy synth music",
            category = "موسيقى",
            filterPreset = VideoFilterPreset.NIGHT_GLOW,
            playbackSpeed = 1.0f,
            suggestedDurationMs = 15_000L,
            musicTrack = MusicTrackPreset.NEON_PULSE,
            muteOriginalAudio = true,
            overlayTextArabic = "أجواء المساء",
            overlayTextEnglish = "Late Night Vibes",
            overlayColorHex = 0xFF9D4EDD,
            stickerEmoji = "💜",
            captionArabic = "توهج ليلي وموسيقى حالمة",
            captionEnglish = "Midnight glow & dreamy synth soundtrack",
            hashtagsArabic = "ليل موسيقى أجواء واي_توك",
            hashtagsEnglish = "NightVibes Chill Music YTok",
            gradientStartHex = 0xFF9D4EDD,
            gradientEndHex = 0xFF05D9E8
        ),
        VideoTemplate(
            id = "sports_action_cut",
            arabicTitle = "لقطة رياضية سريعة",
            englishTitle = "Sports Action Cut",
            arabicSubtitle = "سرعة 1.5x وإيقاع حماسي لأقوى اللقطات",
            englishSubtitle = "1.5x dynamic speed for peak action highlights",
            category = "رياضة",
            filterPreset = VideoFilterPreset.MAGENTA_PULSE,
            playbackSpeed = 1.5f,
            suggestedDurationMs = 10_000L,
            musicTrack = MusicTrackPreset.CINEMA_DRUM,
            muteOriginalAudio = true,
            overlayTextArabic = "أقوى لحظة",
            overlayTextEnglish = "Peak Moment",
            overlayColorHex = 0xFFFFBE0B,
            stickerEmoji = "⚡",
            captionArabic = "حماس وأداء عالي في ثوانٍ",
            captionEnglish = "High energy & peak action in seconds",
            hashtagsArabic = "رياضة حماس لياقة تحدي",
            hashtagsEnglish = "Sports Action Fitness Highlights",
            gradientStartHex = 0xFFFF5400,
            gradientEndHex = 0xFFFF0054
        ),
        VideoTemplate(
            id = "fun_daily_story",
            arabicTitle = "لحظة عفوية ممتعة",
            englishTitle = "Fun Daily Story",
            arabicSubtitle = "الصوت والألوان الأصلية مع إطار ملصق مرح",
            englishSubtitle = "Original audio & natural look with playful sticker",
            category = "كوميديا",
            filterPreset = VideoFilterPreset.ORIGINAL,
            playbackSpeed = 1.0f,
            suggestedDurationMs = 15_000L,
            musicTrack = MusicTrackPreset.NONE,
            muteOriginalAudio = false,
            overlayTextArabic = "موقف اليوم",
            overlayTextEnglish = "Today's Moment",
            overlayColorHex = 0xFFFF2A6D,
            stickerEmoji = "🎵",
            captionArabic = "لحظة عفوية تستاهل المشاركة",
            captionEnglish = "A candid moment worth sharing",
            hashtagsArabic = "كوميديا يوميات ضحك واي_توك",
            hashtagsEnglish = "Comedy Daily Story Fun",
            gradientStartHex = 0xFFFF2A6D,
            gradientEndHex = 0xFF9D4EDD
        )
    )
}

