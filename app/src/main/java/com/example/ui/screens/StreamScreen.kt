package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SignalWifiOff
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.BtvStream
import com.example.data.model.ChannelInfo
import com.example.data.model.ChannelSyncPayload
import com.example.data.model.LiveChatMessage
import com.example.data.model.PlaybackSpeed
import com.example.data.model.StreamQuality
import com.example.data.model.UiState
import com.example.ui.components.BtvAdvancedPlayer
import com.example.ui.components.LiveBadgePill
import com.example.ui.theme.LiveRedPulse

@Composable
fun StreamScreen(
    syncState: UiState<ChannelSyncPayload>,
    filteredStreams: List<BtvStream>,
    selectedStream: BtvStream?,
    isPlayerWindowOpen: Boolean,
    searchQuery: String,
    quality: StreamQuality,
    playbackSpeed: PlaybackSpeed,
    isFullscreen: Boolean,
    isLiveChatEnabled: Boolean,
    isMuted: Boolean,
    isPlaying: Boolean,
    autoPlay: Boolean,
    isRefreshing: Boolean,
    liveChatMessages: List<LiveChatMessage>,
    savedIds: Set<String>,
    onRefresh: () -> Unit,
    onClearSearch: () -> Unit,
    onSelectStream: (BtvStream) -> Unit,
    onClosePlayerWindow: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onExitFullscreen: () -> Unit,
    onToggleLiveChat: () -> Unit,
    onToggleMute: () -> Unit,
    onPlayingChanged: (Boolean) -> Unit,
    onSelectQuality: (StreamQuality) -> Unit,
    onSelectSpeed: (PlaybackSpeed) -> Unit,
    onSendChatMessage: (String) -> Unit,
    onToggleSaveStream: (BtvStream) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    when (syncState) {
        is UiState.Loading -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Text(
                        text = "Connecting to @btveverywhere streams…",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
        }

        is UiState.Error -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .padding(24.dp)
                        .fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SignalWifiOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = "Unable to sync @btveverywhere",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = syncState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onRefresh,
                                shape = CircleShape,
                                modifier = Modifier.testTag("stream_retry_button")
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Retry Sync")
                            }
                            OutlinedButton(
                                onClick = {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/@btveverywhere"))
                                    )
                                },
                                shape = CircleShape
                            ) {
                                Text("Open YouTube")
                            }
                        }
                    }
                }
            }
        }

        is UiState.Success -> {
            val payload = syncState.data
            val activeStream = selectedStream
            val liveStreams = payload.streams.filter { it.isLiveNow || it.isUpcomingStream }
            val recentStreams = filteredStreams
            val isSearching = searchQuery.isNotBlank()

            LazyColumn(
                modifier = modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 112.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Channel identity pill header
                item(key = "channel_strip") {
                    ChannelHeaderStrip(
                        channelInfo = payload.channelInfo,
                        liveCount = liveStreams.count { it.isLiveNow },
                        isRefreshing = isRefreshing,
                        onRefresh = onRefresh
                    )
                }

                // Featured / Up Next Horizontal Carousel + Videos List
                if (recentStreams.isNotEmpty()) {
                    if (!isSearching) {
                        item(key = "carousel_header") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (liveStreams.isNotEmpty()) "Live & Featured Streams" else "Channel Broadcasts",
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        text = "${recentStreams.size} synced",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        item(key = "streams_carousel") {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(recentStreams.take(8), key = { "car_${it.videoId}" }) { stream ->
                                    ExpressiveStreamCarouselCard(
                                        stream = stream,
                                        isSelected = isPlayerWindowOpen && stream.videoId == activeStream?.videoId,
                                        onClick = { onSelectStream(stream) }
                                    )
                                }
                            }
                        }
                    }

                    item(key = "all_streams_header") {
                        Text(
                            text = if (isSearching) {
                                "Matching Videos (${recentStreams.size})"
                            } else {
                                "All Streams from @btveverywhere"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    items(recentStreams, key = { "list_${it.videoId}" }) { stream ->
                        StreamQueueRowCard(
                            stream = stream,
                            isSelected = isPlayerWindowOpen && stream.videoId == activeStream?.videoId,
                            isSaved = savedIds.contains(stream.videoId),
                            onSelect = { onSelectStream(stream) },
                            onToggleSave = { onToggleSaveStream(stream) }
                        )
                    }
                } else {
                    item(key = "empty_streams") {
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Icon(
                                    imageVector = if (isSearching) Icons.Filled.Search else Icons.Filled.LiveTv,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = if (isSearching) "No matching videos" else "No Active Streams Found",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = if (isSearching) {
                                        "No videos matched \"${searchQuery.trim()}\". Try another search term or clear the search box."
                                    } else {
                                        "${payload.channelInfo.handle} is currently offline or has no public streams listed. Tap Refresh to check again or open the channel on YouTube."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    if (isSearching) {
                                        FilledTonalButton(onClick = onClearSearch, shape = CircleShape) {
                                            Text("Clear Search")
                                        }
                                    } else {
                                        FilledTonalButton(onClick = onRefresh, shape = CircleShape) {
                                            Text("Sync Streams")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(payload.channelInfo.channelUrl))
                                                )
                                            },
                                            shape = CircleShape
                                        ) {
                                            Text("YouTube Channel")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (isPlayerWindowOpen && activeStream != null) {
                BtvAdvancedPlayer(
                    stream = activeStream,
                    channelId = payload.channelInfo.channelId,
                    quality = quality,
                    playbackSpeed = playbackSpeed,
                    isFullscreen = isFullscreen,
                    isLiveChatOverlayEnabled = isLiveChatEnabled,
                    isMuted = isMuted,
                    isPlaying = isPlaying,
                    autoPlay = autoPlay,
                    chatMessages = liveChatMessages,
                    onToggleFullscreen = onToggleFullscreen,
                    onExitFullscreen = onExitFullscreen,
                    onToggleLiveChat = onToggleLiveChat,
                    onToggleMute = onToggleMute,
                    onPlayingChanged = onPlayingChanged,
                    onSelectQuality = onSelectQuality,
                    onSelectSpeed = onSelectSpeed,
                    onSendChatMessage = onSendChatMessage,
                    isCenteredWindow = true,
                    isSaved = savedIds.contains(activeStream.videoId),
                    onCloseWindow = onClosePlayerWindow,
                    onToggleSave = { onToggleSaveStream(activeStream) },
                    onShare = {
                        val url = activeStream.watchUrl
                        val title = activeStream.title
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, title)
                            putExtra(Intent.EXTRA_TEXT, "$title — $url")
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share BTV Stream"))
                    }
                )
            }
        }
    }
}

@Composable
private fun ChannelHeaderStrip(
    channelInfo: ChannelInfo,
    liveCount: Int,
    isRefreshing: Boolean,
    onRefresh: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                if (channelInfo.avatarUrl.isNotBlank()) {
                    AsyncImage(
                        model = channelInfo.avatarUrl,
                        contentDescription = "BTV channel avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.btv_launcher_fg),
                        contentDescription = "BTV channel emblem",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = channelInfo.title,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (liveCount > 0) {
                            Spacer(modifier = Modifier.width(8.dp))
                            LiveBadgePill(isLive = true, label = "$liveCount LIVE")
                        }
                    }
                    Text(
                        text = buildString {
                            append(channelInfo.handle)
                            if (channelInfo.subscriberText.isNotBlank()) {
                                append(" • ")
                                append(channelInfo.subscriberText)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onRefresh,
                enabled = !isRefreshing,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("stream_refresh_button")
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Refresh streams"
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveStreamDetailsCard(
    stream: BtvStream?,
    channelInfo: ChannelInfo,
    quality: StreamQuality,
    isLiveChatEnabled: Boolean,
    isSaved: Boolean,
    onToggleChat: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onToggleSave: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stream?.title ?: "${channelInfo.title} Live Broadcast",
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            val subtitle = listOfNotNull(
                stream?.viewCountText?.takeIf { it.isNotBlank() },
                stream?.publishedLabel?.takeIf { it.isNotBlank() },
                "Quality: ${quality.badge}"
            ).joinToString(" • ")

            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Expressive Pill Action Bar
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                item {
                    FilledTonalButton(
                        onClick = onToggleChat,
                        shape = CircleShape,
                        modifier = Modifier.testTag("stream_action_chat")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Forum,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (isLiveChatEnabled) "Chat On" else "Chat Off")
                    }
                }
                item {
                    FilledTonalButton(
                        onClick = onToggleSave,
                        shape = CircleShape,
                        modifier = Modifier.testTag("stream_action_save")
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (isSaved) "Saved" else "Save")
                    }
                }
                item {
                    FilledTonalButton(
                        onClick = onToggleFullscreen,
                        shape = CircleShape
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Theater")
                    }
                }
                item {
                    OutlinedButton(
                        onClick = onShare,
                        shape = CircleShape
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Share")
                    }
                }
                item {
                    OutlinedButton(
                        onClick = onOpenExternal,
                        shape = CircleShape
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("YouTube")
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpressiveStreamCarouselCard(
    stream: BtvStream,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "carouselBorder"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = if (isSelected) BorderStroke(2.dp, borderColor) else null,
        modifier = Modifier
            .width(236.dp)
            .testTag("stream_carousel_card_${stream.videoId}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
            ) {
                AsyncImage(
                    model = stream.thumbnailUrl,
                    contentDescription = stream.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))
                            )
                        )
                )
                LiveBadgePill(
                    isLive = stream.isLiveNow,
                    label = stream.durationOrLiveLabel,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                )
                if (isSelected) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = "Playing",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stream.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = listOfNotNull(
                    stream.viewCountText.takeIf { it.isNotBlank() },
                    stream.publishedLabel.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun StreamQueueRowCard(
    stream: BtvStream,
    isSelected: Boolean,
    isSaved: Boolean,
    onSelect: () -> Unit,
    onToggleSave: () -> Unit
) {
    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(22.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(124.dp)
                    .height(72.dp)
                    .clip(RoundedCornerShape(14.dp))
            ) {
                AsyncImage(
                    model = stream.thumbnailUrl,
                    contentDescription = stream.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (stream.isLiveNow) LiveRedPulse else Color.Black.copy(alpha = 0.78f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(5.dp)
                ) {
                    Text(
                        text = stream.durationOrLiveLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stream.title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = listOfNotNull(
                    stream.viewCountText.takeIf { it.isNotBlank() },
                    stream.publishedLabel.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = onToggleSave,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                    contentDescription = if (isSaved) "Remove saved stream" else "Save stream",
                    tint = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
