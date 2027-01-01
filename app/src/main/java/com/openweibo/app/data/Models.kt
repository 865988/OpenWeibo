package com.openweibo.app.data

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
data class Session(
    val cookies: String,
    val uid: String,
    val screenName: String,
    val avatarUrl: String,
    val verified: Boolean,
    val followersCount: Long,
    val statusesCount: Long,
    val description: String,
    val xsrfToken: String = "",
    val followingCount: Long = 0L,
    val desktopCookies: String = ""
)

@Immutable
@Serializable
data class WeiboUser(
    val id: String,
    val screenName: String,
    val avatarUrl: String,
    val verified: Boolean = false,
    val verifiedReason: String = "",
    val followersCount: Long = 0L,
    val followingCount: Long = 0L,
    val statusesCount: Long = 0L,
    val description: String = "",
    val following: Boolean = false,
    val followsMe: Boolean = false,
    val coverImageUrl: String = "",
    val gender: String = "",
    val ipLocation: String = "",
    val birthday: String = "",
    val location: String = "",
    val verifiedType: Int = -1
) {
    val isMutual: Boolean
        get() = following && followsMe
}

@Immutable
@Serializable
data class WeiboImage(
    val thumbnailUrl: String,
    val originalUrl: String,
    val width: Int = 0,
    val height: Int = 0,
    val pid: String = "",
    val isGif: Boolean = false,
    val livePhotoUrl: String = ""
) {
    val isLivePhoto: Boolean
        get() = livePhotoUrl.isNotBlank()

    /**
     * Fast high-definition URL for the full-screen image viewer (2048px wide on Sina CDN),
     * typically 3-5x smaller and faster than `/large/` while visually identical on phone screens.
     * Animated GIFs always use [originalUrl].
     */
    val viewerUrl: String
        get() {
            if (isGif || originalUrl.isBlank()) return originalUrl
            return if (originalUrl.contains("sinaimg.cn/large/", ignoreCase = true)) {
                originalUrl.replaceFirst("/large/", "/mw2048/", ignoreCase = true)
            } else {
                originalUrl
            }
        }

    val hasDistinctOriginal: Boolean
        get() = !isGif && viewerUrl != originalUrl

    val aspectRatio: Float
        get() {
            if (width <= 0 || height <= 0) return 4f / 3f
            return (width.toFloat() / height.toFloat()).coerceIn(0.58f, 2.2f)
        }
}

@Immutable
@Serializable
data class VideoStream(
    val url: String,
    val label: String = "",
    val quality: Int = 0
) {
    val displayLabel: String
        get() = when {
            quality >= 2160 -> "4K"
            quality > 0 -> "${quality}P"
            label.isNotBlank() -> label.uppercase()
            else -> "AUTO"
        }

    val formatLabel: String
        get() {
            val clean = url.substringBefore('?').lowercase()
            return when {
                clean.endsWith(".m3u8") -> "HLS"
                clean.endsWith(".mp4") -> "MP4"
                clean.contains("weibocdn") || clean.contains("video.sina") -> "CDN"
                else -> "STREAM"
            }
        }

    val isHls: Boolean
        get() = formatLabel == "HLS"
}

@Immutable
@Serializable
data class VideoPreview(
    val coverUrl: String,
    val pageUrl: String,
    val streams: List<VideoStream> = emptyList(),
    val durationSeconds: Int = 0,
    val width: Int = 0,
    val height: Int = 0
) {
    val streamUrl: String
        get() = streams.firstOrNull()?.url.orEmpty()

    val aspectRatio: Float
        get() {
            if (width <= 0 || height <= 0) return 16f / 9f
            return (width.toFloat() / height.toFloat()).coerceIn(0.5f, 2.4f)
        }
}

@Immutable
@Serializable
data class WeiboLocation(
    val name: String,
    val desc: String = "",
    val containerId: String = ""
) {
    /** Clean search keyword, stripping leading city prefix like "北京·" when present. */
    val searchQuery: String
        get() {
            val trimmed = name.trim()
            val afterDot = trimmed.substringAfterLast('·').trim()
            return afterDot.ifBlank { trimmed }
        }

    /** Display label matching Share: "北京大学 · 全国高校签到第2名" or "北京·北京大学". */
    val displayLabel: String
        get() = if (desc.isNotBlank()) "$searchQuery · $desc" else name.trim()
}

@Immutable
@Serializable
data class Retweet(
    val id: String,
    val bid: String = "",
    val user: WeiboUser,
    val text: String,
    val source: String,
    val images: List<WeiboImage>,
    val video: VideoPreview?,
    val createdAtMillis: Long = 0L,
    val createdAtRaw: String = "",
    val repostsCount: Int = 0,
    val commentsCount: Int = 0,
    val likesCount: Int = 0,
    val isLongText: Boolean = false,
    val webUrl: String = "",
    val liked: Boolean = false,
    val favorited: Boolean = false,
    val location: WeiboLocation? = null
) {
    fun asPost(): WeiboPost = WeiboPost(
        id = id,
        bid = bid,
        createdAtMillis = createdAtMillis,
        createdAtRaw = createdAtRaw,
        text = text,
        source = source,
        user = user,
        images = images,
        retweet = null,
        repostsCount = repostsCount,
        commentsCount = commentsCount,
        likesCount = likesCount,
        isLongText = isLongText,
        video = video,
        webUrl = webUrl.ifBlank {
            "https://m.weibo.cn/detail/${bid.ifBlank { id }}"
        },
        liked = liked,
        favorited = favorited,
        location = location
    )
}

@Immutable
@Serializable
data class WeiboPost(
    val id: String,
    val bid: String,
    val createdAtMillis: Long,
    val createdAtRaw: String,
    val text: String,
    val source: String,
    val user: WeiboUser,
    val images: List<WeiboImage>,
    val retweet: Retweet?,
    val repostsCount: Int,
    val commentsCount: Int,
    val likesCount: Int,
    val isLongText: Boolean,
    val video: VideoPreview?,
    val webUrl: String,
    val liked: Boolean = false,
    val favorited: Boolean = false,
    val location: WeiboLocation? = null
) {
    val allImages: List<WeiboImage>
        get() = (images + retweet?.images.orEmpty()).distinctBy { it.originalUrl }

    val hasMedia: Boolean
        get() = images.isNotEmpty() || video != null || retweet?.images?.isNotEmpty() == true || retweet?.video != null
}

/**
 * Local notifications emitted after a post is edited, deleted, liked, or favorited so every
 * open timeline, profile, favorites and search list can update without a full refresh.
 */
sealed interface PostChange {
    data class Deleted(val id: String) : PostChange
    data class Edited(val post: WeiboPost) : PostChange
    data class LikeToggled(val postId: String, val liked: Boolean, val likesCount: Int) : PostChange
    data class FavoriteToggled(val postId: String, val favorited: Boolean) : PostChange
}

data class FeedPage(
    val posts: List<WeiboPost>,
    val nextCursor: String?,
    val hasMore: Boolean
)

enum class HotCategory(
    val label: String,
    val filterType: String,
    val english: String
) {
    Realtime("热搜", "realtimehot", "REALTIME"),
    Entertainment("文娱", "fun", "ENTERTAINMENT"),
    Social("社会", "social", "SOCIAL"),
    Tech("科技", "technologynav", "TECHNOLOGY"),
    Sports("体育", "sportnav", "SPORTS"),
    Life("生活", "lifenav", "LIFE"),
    Games("游戏", "gamenav", "GAMES")
}

data class HotItem(
    val rank: Int,
    val title: String,
    val heat: Long?,
    val label: String?,
    val isAd: Boolean,
    val url: String
)

data class HotPage(
    val items: List<HotItem>,
    val updatedAt: Long
)

@Immutable
data class CommentBadge(
    val name: String,
    val picUrl: String = ""
)

@Immutable
data class WeiboComment(
    val id: String,
    val text: String,
    val createdAtMillis: Long,
    val user: WeiboUser,
    val likeCount: Int = 0,
    val floorNumber: Int = 0,
    val replyCount: Int = 0,
    val source: String = "",
    val pic: WeiboImage? = null,
    val replies: List<WeiboComment> = emptyList(),
    val liked: Boolean = false,
    val badges: List<CommentBadge> = emptyList()
)

data class CommentCursor(
    val maxId: String,
    val maxIdType: String = "0"
)

data class CommentPage(
    val comments: List<WeiboComment>,
    val nextCursor: CommentCursor?,
    val total: Int,
    val hasMore: Boolean
)

@Immutable
data class WeiboRepost(
    val id: String,
    val text: String,
    val createdAtMillis: Long,
    val user: WeiboUser,
    val source: String = "微博"
)

data class RepostPage(
    val reposts: List<WeiboRepost>,
    val total: Int,
    val hasMore: Boolean
)

@Immutable
data class WeiboLike(
    val id: String,
    val user: WeiboUser,
    val createdAtMillis: Long = 0L
)

data class LikePage(
    val likes: List<WeiboLike>,
    val total: Int,
    val hasMore: Boolean
)

data class UserPage(
    val users: List<WeiboUser>,
    val total: Int,
    val nextPage: Int,
    val hasMore: Boolean
)

data class SearchPage(
    val posts: List<WeiboPost>,
    val nextPage: Int,
    val hasMore: Boolean
)

@Immutable
data class ProfileExtraInfo(
    val ipLocation: String = "",
    val birthday: String = "",
    val location: String = "",
    val gender: String = "",
    val createdAt: String = "",
    val sunshineCredit: String = "",
    val labels: List<String> = emptyList(),
    val infoItems: List<Pair<String, String>> = emptyList()
)

data class ProfilePage(
    val user: WeiboUser?,
    val posts: List<WeiboPost>,
    val nextPage: Int,
    val hasMore: Boolean,
    val nextSinceId: String? = null
)

data class SaveResult(
    val saved: Int,
    val failed: Int,
    val firstError: String? = null
)
