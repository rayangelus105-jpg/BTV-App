package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light");

    companion object {
        fun fromRaw(raw: String?): ThemeMode =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SYSTEM
    }
}

enum class StreamQuality(val label: String, val ytQualityKey: String, val badge: String) {
    AUTO("Auto (Recommended)", "default", "Auto"),
    Q1080("1080p Full HD", "hd1080", "1080p"),
    Q720("720p HD", "hd720", "720p"),
    Q480("480p SD", "large", "480p"),
    Q360("360p Data Saver", "medium", "360p");

    companion object {
        fun fromKey(key: String?): StreamQuality =
            entries.firstOrNull { it.ytQualityKey == key || it.name == key } ?: AUTO
    }
}

enum class PlaybackSpeed(val label: String, val rate: Float) {
    X0_5("0.5x", 0.5f),
    X1_0("1.0x", 1.0f),
    X1_25("1.25x", 1.25f),
    X1_5("1.5x", 1.5f),
    X2_0("2.0x", 2.0f);
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val preferredTheme: String = ThemeMode.SYSTEM.name,
    val dynamicColorEnabled: Boolean = true,
    val autoPlayStreams: Boolean = true,
    val newsNotificationsEnabled: Boolean = true,
    val compactNewsLayout: Boolean = false,
    val channelHandle: String = "@btveverywhere",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val itemType: String = "STREAM",
    val externalId: String = "",
    val title: String = "",
    val summary: String = "",
    val thumbnailUrl: String = "",
    val publishedLabel: String = "",
    val url: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ChannelInfo(
    val handle: String = "@btveverywhere",
    val channelId: String = "",
    val title: String = "BTV Everywhere",
    val subscriberText: String = "",
    val avatarUrl: String = "",
    val bannerUrl: String = "",
    val description: String = "",
    val channelUrl: String = "https://www.youtube.com/@btveverywhere"
)

data class BtvStream(
    val videoId: String,
    val title: String,
    val channelTitle: String,
    val thumbnailUrl: String,
    val viewCountText: String,
    val durationOrLiveLabel: String,
    val isLiveNow: Boolean,
    val isUpcomingStream: Boolean,
    val publishedLabel: String,
    val watchUrl: String
)

data class BtvNewsPollOption(
    val text: String,
    val votePercentage: String = ""
)

data class BtvNewsPost(
    val postId: String,
    val authorName: String,
    val authorAvatarUrl: String,
    val contentText: String,
    val publishedLabel: String,
    val likeCountText: String,
    val commentCountText: String,
    val attachmentImageUrl: String = "",
    val attachedVideoId: String = "",
    val attachedVideoTitle: String = "",
    val attachedVideoThumbnailUrl: String = "",
    val pollOptions: List<BtvNewsPollOption> = emptyList(),
    val postUrl: String,
    val sourceCategory: NewsCategory = NewsCategory.COMMUNITY
)

enum class NewsCategory(val label: String) {
    ALL("All"),
    COMMUNITY("Channel Posts"),
    UPLOADS("Stream Updates"),
    SAVED("Saved")
}

data class LiveChatMessage(
    val id: String,
    val authorName: String,
    val authorInitials: String,
    val badgeLabel: String = "",
    val text: String,
    val timestampLabel: String,
    val isHostMessage: Boolean = false,
    val accentSeed: Int = 0
)

data class ChannelSyncPayload(
    val channelInfo: ChannelInfo,
    val streams: List<BtvStream>,
    val newsPosts: List<BtvNewsPost>,
    val liveChatMessages: List<LiveChatMessage>,
    val liveChatContinuation: String = "",
    val liveChatApiKey: String = "",
    val syncedAtMillis: Long = System.currentTimeMillis()
)
