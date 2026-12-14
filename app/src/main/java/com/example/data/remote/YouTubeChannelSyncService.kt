package com.example.data.remote

import android.util.Log
import android.util.Xml
import com.example.data.model.BtvNewsPollOption
import com.example.data.model.BtvNewsPost
import com.example.data.model.BtvStream
import com.example.data.model.ChannelInfo
import com.example.data.model.ChannelSyncPayload
import com.example.data.model.LiveChatMessage
import com.example.data.model.NewsCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.util.concurrent.TimeUnit

class YouTubeChannelSyncService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun syncChannel(channelHandle: String = "@btveverywhere"): Result<ChannelSyncPayload> =
        withContext(Dispatchers.IO) {
            try {
                val normalizedHandle = if (channelHandle.startsWith("@")) {
                    channelHandle
                } else {
                    "@$channelHandle"
                }
                val baseUrl = "https://www.youtube.com/$normalizedHandle"

                val (streamsHtml, videosHtml, postsHtml) = coroutineScope {
                    val streamsDef = async { fetchHtml("$baseUrl/streams") }
                    val videosDef = async { fetchHtml("$baseUrl/videos") }
                    val postsDef = async { fetchHtml("$baseUrl/posts") }
                    Triple(streamsDef.await(), videosDef.await(), postsDef.await())
                }

                val primaryHtml = streamsHtml ?: videosHtml ?: postsHtml
                if (primaryHtml == null) {
                    return@withContext Result.failure(
                        IllegalStateException("Unable to reach YouTube channel $normalizedHandle. Check your internet connection.")
                    )
                }

                val streamsJson = streamsHtml?.let { extractInitialData(it) }
                val videosJson = videosHtml?.let { extractInitialData(it) }
                val postsJson = postsHtml?.let { extractInitialData(it) }

                val channelInfo = parseChannelInfo(
                    handle = normalizedHandle,
                    html = primaryHtml,
                    initialData = streamsJson ?: videosJson ?: postsJson
                )

                val rssVideos = if (channelInfo.channelId.isNotBlank()) {
                    fetchRssEntries(channelInfo.channelId, channelInfo.title)
                } else {
                    emptyList()
                }

                val parsedStreams = mutableListOf<BtvStream>()
                streamsJson?.let { parsedStreams += extractStreamsFromJson(it, channelInfo.title) }
                videosJson?.let { json ->
                    val videos = extractStreamsFromJson(json, channelInfo.title)
                    videos.forEach { v ->
                        if (parsedStreams.none { it.videoId == v.videoId }) {
                            parsedStreams += v
                        }
                    }
                }
                rssVideos.forEach { rss ->
                    if (parsedStreams.none { it.videoId == rss.videoId }) {
                        parsedStreams += rss
                    }
                }

                val sortedStreams = parsedStreams
                    .distinctBy { it.videoId }
                    .sortedWith(
                        compareByDescending<BtvStream> { it.isLiveNow }
                            .thenByDescending { it.isUpcomingStream }
                    )

                val communityPosts = postsJson?.let {
                    extractCommunityPosts(it, channelInfo)
                }?.toMutableList() ?: mutableListOf()

                // Also add channel video/stream upload announcements as stream updates in News
                sortedStreams.take(10).forEach { stream ->
                    val announcementId = "upload_${stream.videoId}"
                    if (communityPosts.none { it.attachedVideoId == stream.videoId || it.postId == announcementId }) {
                        communityPosts += BtvNewsPost(
                            postId = announcementId,
                            authorName = channelInfo.title,
                            authorAvatarUrl = channelInfo.avatarUrl,
                            contentText = if (stream.isLiveNow) {
                                "LIVE NOW on ${channelInfo.handle}: ${stream.title}"
                            } else if (stream.isUpcomingStream) {
                                "Scheduled Stream on ${channelInfo.handle}: ${stream.title}"
                            } else {
                                "Broadcast Archive on ${channelInfo.handle}: ${stream.title}"
                            },
                            publishedLabel = stream.publishedLabel.ifBlank { stream.durationOrLiveLabel },
                            likeCountText = stream.viewCountText,
                            commentCountText = "",
                            attachmentImageUrl = "",
                            attachedVideoId = stream.videoId,
                            attachedVideoTitle = stream.title,
                            attachedVideoThumbnailUrl = stream.thumbnailUrl,
                            postUrl = stream.watchUrl,
                            sourceCategory = NewsCategory.UPLOADS
                        )
                    }
                }

                // If active live stream exists, attempt to fetch its live chat continuation
                val activeLive = sortedStreams.firstOrNull { it.isLiveNow } ?: sortedStreams.firstOrNull()
                var chatMessages = emptyList<LiveChatMessage>()
                var continuation = ""
                var apiKey = ""
                if (activeLive != null && activeLive.isLiveNow) {
                    val chatInit = fetchLiveChatMetadata(activeLive.videoId)
                    apiKey = chatInit.first
                    continuation = chatInit.second
                    if (apiKey.isNotBlank() && continuation.isNotBlank()) {
                        val chatResult = fetchLiveChatMessages(apiKey, continuation)
                        chatMessages = chatResult.first
                        continuation = chatResult.second.ifBlank { continuation }
                    }
                }

                Result.success(
                    ChannelSyncPayload(
                        channelInfo = channelInfo,
                        streams = sortedStreams,
                        newsPosts = communityPosts,
                        liveChatMessages = chatMessages,
                        liveChatContinuation = continuation,
                        liveChatApiKey = apiKey,
                        syncedAtMillis = System.currentTimeMillis()
                    )
                )
            } catch (e: Exception) {
                Log.e(TAG, "Failed to sync @btveverywhere", e)
                Result.failure(e)
            }
        }

    suspend fun fetchLiveChatMetadata(videoId: String): Pair<String, String> = withContext(Dispatchers.IO) {
        try {
            val html = fetchHtml("https://www.youtube.com/watch?v=$videoId") ?: return@withContext "" to ""
            val apiKey = Regex("\"INNERTUBE_API_KEY\":\"([^\"]+)\"").find(html)?.groupValues?.getOrNull(1).orEmpty()
            val json = extractInitialData(html) ?: return@withContext apiKey to ""
            val continuation = findFirstStringValue(json, "continuation") ?: ""
            apiKey to continuation
        } catch (e: Exception) {
            Log.w(TAG, "Unable to parse live chat metadata", e)
            "" to ""
        }
    }

    suspend fun fetchLiveChatMessages(
        apiKey: String,
        continuation: String
    ): Pair<List<LiveChatMessage>, String> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank() || continuation.isBlank()) return@withContext emptyList<LiveChatMessage>() to ""
        try {
            val bodyJson = JSONObject().apply {
                put("context", JSONObject().apply {
                    put("client", JSONObject().apply {
                        put("clientName", "WEB")
                        put("clientVersion", "2.20250101.00.00")
                    })
                })
                put("continuation", continuation)
            }
            val request = Request.Builder()
                .url("https://www.youtube.com/youtubei/v1/live_chat/get_live_chat?key=$apiKey")
                .post(bodyJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                .header("User-Agent", DESKTOP_USER_AGENT)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext emptyList<LiveChatMessage>() to ""
                val raw = response.body?.string() ?: return@withContext emptyList<LiveChatMessage>() to ""
                val root = JSONObject(raw)
                val liveChat = root
                    .optJSONObject("continuationContents")
                    ?.optJSONObject("liveChatContinuation")
                    ?: return@withContext emptyList<LiveChatMessage>() to ""

                val nextCont = liveChat.optJSONArray("continuations")
                    ?.optJSONObject(0)
                    ?.let { cont ->
                        cont.optJSONObject("invalidationContinuationData")?.optString("continuation")
                            ?: cont.optJSONObject("timedContinuationData")?.optString("continuation")
                            ?: cont.optJSONObject("reloadContinuationData")?.optString("continuation")
                    }
                    .orEmpty()

                val actions = liveChat.optJSONArray("actions") ?: JSONArray()
                val messages = mutableListOf<LiveChatMessage>()
                for (i in 0 until actions.length()) {
                    val renderer = actions.optJSONObject(i)
                        ?.optJSONObject("addChatItemAction")
                        ?.optJSONObject("item")
                        ?.optJSONObject("liveChatTextMessageRenderer")
                        ?: continue

                    val id = renderer.optString("id", "msg_$i")
                    val author = renderer.optJSONObject("authorName")?.optString("simpleText").orEmpty()
                        .ifBlank { "Viewer" }
                    val text = extractRunsText(renderer.optJSONObject("message"))
                    val time = renderer.optJSONObject("timestampText")?.optString("simpleText").orEmpty()
                        .ifBlank { "Live" }
                    val badges = renderer.optJSONArray("authorBadges")
                    val badgeLabel = badges?.optJSONObject(0)
                        ?.optJSONObject("liveChatAuthorBadgeRenderer")
                        ?.optString("tooltip")
                        .orEmpty()
                    val isHost = badgeLabel.contains("Owner", ignoreCase = true) ||
                        badgeLabel.contains("Moderator", ignoreCase = true)

                    if (text.isNotBlank()) {
                        messages += LiveChatMessage(
                            id = id,
                            authorName = author,
                            authorInitials = author.take(2).uppercase(),
                            badgeLabel = badgeLabel,
                            text = text,
                            timestampLabel = time,
                            isHostMessage = isHost,
                            accentSeed = kotlin.math.abs(author.hashCode())
                        )
                    }
                }
                messages.takeLast(40) to nextCont
            }
        } catch (e: Exception) {
            Log.w(TAG, "Live chat polling error", e)
            emptyList<LiveChatMessage>() to ""
        }
    }

    private fun fetchHtml(url: String): String? {
        return try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", DESKTOP_USER_AGENT)
                .header("Accept-Language", "en-US,en;q=0.9")
                .header("Cookie", "CONSENT=YES+cb.20210328-17-p0.en+FX+634")
                .build()
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) response.body?.string() else null
            }
        } catch (e: Exception) {
            Log.w(TAG, "HTTP fetch failed for $url: ${e.message}")
            null
        }
    }

    private fun extractInitialData(html: String): JSONObject? {
        val markers = listOf(
            "var ytInitialData = ",
            "window[\"ytInitialData\"] = ",
            "ytInitialData = "
        )
        for (marker in markers) {
            val startMarkerIdx = html.indexOf(marker)
            if (startMarkerIdx == -1) continue
            val jsonStart = html.indexOf('{', startMarkerIdx + marker.length)
            if (jsonStart == -1) continue
            val jsonStr = sliceBalancedJson(html, jsonStart) ?: continue
            try {
                return JSONObject(jsonStr)
            } catch (_: Exception) {
                // try next marker
            }
        }
        return null
    }

    private fun sliceBalancedJson(source: String, startIndex: Int): String? {
        var depth = 0
        var inString = false
        var escaped = false
        for (i in startIndex until source.length) {
            val c = source[i]
            if (escaped) {
                escaped = false
                continue
            }
            if (c == '\\' && inString) {
                escaped = true
                continue
            }
            if (c == '"') {
                inString = !inString
                continue
            }
            if (!inString) {
                if (c == '{') depth++
                else if (c == '}') {
                    depth--
                    if (depth == 0) {
                        return source.substring(startIndex, i + 1)
                    }
                }
            }
        }
        return null
    }

    private fun parseChannelInfo(
        handle: String,
        html: String,
        initialData: JSONObject?
    ): ChannelInfo {
        val metaRenderer = initialData?.let { findObjectsByKey(it, "channelMetadataRenderer").firstOrNull() }
        val channelId = metaRenderer?.optString("externalId").orEmpty()
            .ifBlank {
                Regex("\"externalId\":\"(UC[a-zA-Z0-9_-]+)\"").find(html)?.groupValues?.getOrNull(1).orEmpty()
            }
            .ifBlank {
                Regex("channel_id=(UC[a-zA-Z0-9_-]+)").find(html)?.groupValues?.getOrNull(1).orEmpty()
            }

        val title = metaRenderer?.optString("title").orEmpty()
            .ifBlank {
                Regex("<meta property=\"og:title\" content=\"([^\"]+)\"").find(html)?.groupValues?.getOrNull(1).orEmpty()
            }
            .ifBlank { "BTV Everywhere" }

        val description = metaRenderer?.optString("description").orEmpty()
        val avatarUrl = metaRenderer?.optJSONObject("avatar")
            ?.optJSONArray("thumbnails")
            ?.let { arr -> arr.optJSONObject(arr.length() - 1)?.optString("url") }
            .orEmpty()
            .ifBlank {
                Regex("<meta property=\"og:image\" content=\"([^\"]+)\"").find(html)?.groupValues?.getOrNull(1).orEmpty()
            }

        val headerRenderer = initialData?.let {
            findObjectsByKey(it, "c4TabbedHeaderRenderer").firstOrNull()
                ?: findObjectsByKey(it, "pageHeaderViewModel").firstOrNull()
        }
        val subscriberText = headerRenderer?.optJSONObject("subscriberCountText")?.optString("simpleText").orEmpty()
        val bannerUrl = headerRenderer?.optJSONObject("banner")
            ?.optJSONArray("thumbnails")
            ?.let { arr -> arr.optJSONObject(arr.length() - 1)?.optString("url") }
            .orEmpty()

        return ChannelInfo(
            handle = handle,
            channelId = channelId,
            title = title,
            subscriberText = subscriberText,
            avatarUrl = avatarUrl,
            bannerUrl = bannerUrl,
            description = description,
            channelUrl = "https://www.youtube.com/$handle"
        )
    }

    private fun extractStreamsFromJson(root: JSONObject, channelTitle: String): List<BtvStream> {
        val results = mutableListOf<BtvStream>()
        val videoRenderers = findObjectsByKey(root, "videoRenderer") +
            findObjectsByKey(root, "gridVideoRenderer")

        for (vr in videoRenderers) {
            val videoId = vr.optString("videoId")
            if (videoId.isBlank()) continue

            val title = extractRunsText(vr.optJSONObject("title"))
                .ifBlank { vr.optJSONObject("title")?.optString("simpleText").orEmpty() }
            if (title.isBlank()) continue

            val thumbUrl = vr.optJSONObject("thumbnail")
                ?.optJSONArray("thumbnails")
                ?.let { arr -> arr.optJSONObject(arr.length() - 1)?.optString("url") }
                .orEmpty()
                .ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" }

            val viewCountText = vr.optJSONObject("viewCountText")?.optString("simpleText")
                ?.ifBlank { extractRunsText(vr.optJSONObject("viewCountText")) }
                .orEmpty()
                .ifBlank { extractRunsText(vr.optJSONObject("shortViewCountText")) }

            val publishedLabel = vr.optJSONObject("publishedTimeText")?.optString("simpleText").orEmpty()
            val lengthText = vr.optJSONObject("lengthText")?.optString("simpleText").orEmpty()

            val badgesJson = vr.optJSONArray("badges")?.toString().orEmpty() +
                vr.optJSONArray("thumbnailOverlays")?.toString().orEmpty()
            val isLive = badgesJson.contains("\"LIVE\"") ||
                badgesJson.contains("\"style\":\"LIVE\"") ||
                viewCountText.contains("watching", ignoreCase = true)
            val isUpcoming = vr.has("upcomingEventData") ||
                badgesJson.contains("UPCOMING", ignoreCase = true)

            val durationOrLive = when {
                isLive -> "LIVE"
                isUpcoming -> "UPCOMING"
                lengthText.isNotBlank() -> lengthText
                else -> "STREAM"
            }

            results += BtvStream(
                videoId = videoId,
                title = title,
                channelTitle = channelTitle,
                thumbnailUrl = thumbUrl,
                viewCountText = viewCountText,
                durationOrLiveLabel = durationOrLive,
                isLiveNow = isLive,
                isUpcomingStream = isUpcoming,
                publishedLabel = publishedLabel,
                watchUrl = "https://www.youtube.com/watch?v=$videoId"
            )
        }
        return results
    }

    private fun extractCommunityPosts(root: JSONObject, channelInfo: ChannelInfo): List<BtvNewsPost> {
        val posts = mutableListOf<BtvNewsPost>()
        val renderers = findObjectsByKey(root, "backstagePostRenderer") +
            findObjectsByKey(root, "postRenderer")

        for (pr in renderers) {
            val postId = pr.optString("postId").ifBlank { continue }
            val contentText = extractRunsText(pr.optJSONObject("contentText"))
            val published = extractRunsText(pr.optJSONObject("publishedTimeText"))
                .ifBlank { pr.optJSONObject("publishedTimeText")?.optString("simpleText").orEmpty() }

            val authorName = extractRunsText(pr.optJSONObject("authorText"))
                .ifBlank { channelInfo.title }
            val authorAvatar = pr.optJSONObject("authorThumbnail")
                ?.optJSONArray("thumbnails")
                ?.let { arr -> arr.optJSONObject(arr.length() - 1)?.optString("url") }
                .orEmpty()
                .ifBlank { channelInfo.avatarUrl }

            val likeCount = pr.optJSONObject("voteCount")?.optString("simpleText")
                ?.ifBlank { extractRunsText(pr.optJSONObject("voteCount")) }
                .orEmpty()

            val commentCount = pr.optJSONObject("actionButtons")
                ?.optJSONObject("commentActionButtonsRenderer")
                ?.optJSONObject("replyButton")
                ?.optJSONObject("buttonRenderer")
                ?.optJSONObject("text")
                ?.optString("simpleText")
                .orEmpty()

            var attachmentImageUrl = ""
            var attachedVideoId = ""
            var attachedVideoTitle = ""
            var attachedVideoThumb = ""
            val pollOptions = mutableListOf<BtvNewsPollOption>()

            val attachment = pr.optJSONObject("backstageAttachment")
            if (attachment != null) {
                attachment.optJSONObject("backstageImageRenderer")?.let { img ->
                    attachmentImageUrl = img.optJSONObject("image")
                        ?.optJSONArray("thumbnails")
                        ?.let { arr -> arr.optJSONObject(arr.length() - 1)?.optString("url") }
                        .orEmpty()
                }
                attachment.optJSONObject("postMultiImageRenderer")?.optJSONArray("images")?.let { imgs ->
                    attachmentImageUrl = imgs.optJSONObject(0)
                        ?.optJSONObject("backstageImageRenderer")
                        ?.optJSONObject("image")
                        ?.optJSONArray("thumbnails")
                        ?.let { arr -> arr.optJSONObject(arr.length() - 1)?.optString("url") }
                        .orEmpty()
                }
                attachment.optJSONObject("videoRenderer")?.let { vr ->
                    attachedVideoId = vr.optString("videoId")
                    attachedVideoTitle = extractRunsText(vr.optJSONObject("title"))
                    attachedVideoThumb = vr.optJSONObject("thumbnail")
                        ?.optJSONArray("thumbnails")
                        ?.let { arr -> arr.optJSONObject(arr.length() - 1)?.optString("url") }
                        .orEmpty()
                        .ifBlank {
                            if (attachedVideoId.isNotBlank()) "https://i.ytimg.com/vi/$attachedVideoId/hqdefault.jpg" else ""
                        }
                }
                attachment.optJSONObject("pollRenderer")?.optJSONArray("choices")?.let { choices ->
                    for (i in 0 until choices.length()) {
                        val c = choices.optJSONObject(i) ?: continue
                        val optText = extractRunsText(c.optJSONObject("text"))
                        val pct = c.optString("votePercentageIfSelected")
                            .ifBlank { c.optString("votePercentage") }
                        if (optText.isNotBlank()) {
                            pollOptions += BtvNewsPollOption(text = optText, votePercentage = pct)
                        }
                    }
                }
            }

            if (contentText.isNotBlank() || attachedVideoId.isNotBlank() || attachmentImageUrl.isNotBlank()) {
                posts += BtvNewsPost(
                    postId = postId,
                    authorName = authorName,
                    authorAvatarUrl = authorAvatar,
                    contentText = contentText,
                    publishedLabel = published.ifBlank { "Recent" },
                    likeCountText = likeCount,
                    commentCountText = commentCount,
                    attachmentImageUrl = attachmentImageUrl,
                    attachedVideoId = attachedVideoId,
                    attachedVideoTitle = attachedVideoTitle,
                    attachedVideoThumbnailUrl = attachedVideoThumb,
                    pollOptions = pollOptions,
                    postUrl = "https://www.youtube.com/post/$postId",
                    sourceCategory = NewsCategory.COMMUNITY
                )
            }
        }
        return posts
    }

    private fun fetchRssEntries(channelId: String, channelTitle: String): List<BtvStream> {
        val xml = fetchHtml("https://www.youtube.com/feeds/videos.xml?channel_id=$channelId")
            ?: return emptyList()
        val streams = mutableListOf<BtvStream>()
        try {
            val parser = Xml.newPullParser()
            parser.setInput(StringReader(xml))
            var eventType = parser.eventType
            var insideEntry = false
            var currentTag = ""
            var videoId = ""
            var title = ""
            var published = ""
            var thumb = ""

            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG -> {
                        currentTag = parser.name
                        if (currentTag == "entry") {
                            insideEntry = true
                            videoId = ""
                            title = ""
                            published = ""
                            thumb = ""
                        } else if (insideEntry && currentTag == "thumbnail") {
                            thumb = parser.getAttributeValue(null, "url").orEmpty()
                        }
                    }
                    XmlPullParser.TEXT -> {
                        if (insideEntry) {
                            when (currentTag) {
                                "videoId" -> videoId += parser.text
                                "title" -> title += parser.text
                                "published" -> published += parser.text
                            }
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        if (parser.name == "entry" && insideEntry) {
                            insideEntry = false
                            if (videoId.isNotBlank() && title.isNotBlank()) {
                                streams += BtvStream(
                                    videoId = videoId.trim(),
                                    title = title.trim(),
                                    channelTitle = channelTitle,
                                    thumbnailUrl = thumb.ifBlank { "https://i.ytimg.com/vi/${videoId.trim()}/hqdefault.jpg" },
                                    viewCountText = "",
                                    durationOrLiveLabel = "VIDEO",
                                    isLiveNow = false,
                                    isUpcomingStream = false,
                                    publishedLabel = published.take(10),
                                    watchUrl = "https://www.youtube.com/watch?v=${videoId.trim()}"
                                )
                            }
                        }
                        currentTag = ""
                    }
                }
                eventType = parser.next()
            }
        } catch (e: Exception) {
            Log.w(TAG, "RSS parse warning: ${e.message}")
        }
        return streams
    }

    private fun extractRunsText(obj: JSONObject?): String {
        if (obj == null) return ""
        val simple = obj.optString("simpleText")
        if (simple.isNotBlank()) return simple
        val runs = obj.optJSONArray("runs") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until runs.length()) {
            sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
        }
        return sb.toString()
    }

    private fun findObjectsByKey(node: Any, targetKey: String): List<JSONObject> {
        val found = mutableListOf<JSONObject>()
        when (node) {
            is JSONObject -> {
                val keys = node.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val child = node.opt(key) ?: continue
                    if (key == targetKey && child is JSONObject) {
                        found += child
                    }
                    found += findObjectsByKey(child, targetKey)
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val child = node.opt(i) ?: continue
                    found += findObjectsByKey(child, targetKey)
                }
            }
        }
        return found
    }

    private fun findFirstStringValue(node: Any, targetKey: String): String? {
        when (node) {
            is JSONObject -> {
                if (node.has(targetKey)) {
                    val v = node.optString(targetKey)
                    if (v.isNotBlank()) return v
                }
                val keys = node.keys()
                while (keys.hasNext()) {
                    val child = node.opt(keys.next()) ?: continue
                    val match = findFirstStringValue(child, targetKey)
                    if (match != null) return match
                }
            }
            is JSONArray -> {
                for (i in 0 until node.length()) {
                    val child = node.opt(i) ?: continue
                    val match = findFirstStringValue(child, targetKey)
                    if (match != null) return match
                }
            }
        }
        return null
    }

    private companion object {
        const val TAG = "YouTubeChannelSync"
        const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }
}
