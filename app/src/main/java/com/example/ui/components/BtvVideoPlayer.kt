package com.example.ui.components

import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.util.Log
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.auth.findActivity
import com.example.data.model.BtvStream
import com.example.data.model.LiveChatMessage
import com.example.data.model.PlaybackSpeed
import com.example.data.model.StreamQuality
import com.example.ui.theme.LiveRedPulse
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.PlayerConstants
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.YouTubePlayer
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.listeners.AbstractYouTubePlayerListener
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.options.IFramePlayerOptions
import com.pierfrancescosoffritti.androidyoutubeplayer.core.player.views.YouTubePlayerView
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BtvAdvancedPlayer(
    stream: BtvStream?,
    channelId: String,
    quality: StreamQuality,
    playbackSpeed: PlaybackSpeed,
    isFullscreen: Boolean,
    isLiveChatOverlayEnabled: Boolean,
    isMuted: Boolean,
    isPlaying: Boolean,
    autoPlay: Boolean,
    chatMessages: List<LiveChatMessage>,
    onToggleFullscreen: () -> Unit,
    onExitFullscreen: () -> Unit,
    onToggleLiveChat: () -> Unit,
    onToggleMute: () -> Unit,
    onPlayingChanged: (Boolean) -> Unit,
    onSelectQuality: (StreamQuality) -> Unit,
    onSelectSpeed: (PlaybackSpeed) -> Unit,
    onSendChatMessage: (String) -> Unit,
    isCenteredWindow: Boolean = false,
    isSaved: Boolean = false,
    onCloseWindow: (() -> Unit)? = null,
    onToggleSave: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showQualitySheet by remember { mutableStateOf(false) }
    var showHud by remember { mutableStateOf(true) }
    var youTubePlayerRef by remember { mutableStateOf<YouTubePlayer?>(null) }
    var currentPositionSec by remember { mutableFloatStateOf(0f) }
    var loadedVideoKey by remember { mutableStateOf("") }
    var playerErrorMessage by remember { mutableStateOf<String?>(null) }

    // Auto-hide HUD while playing
    LaunchedEffect(showHud, isPlaying, showQualitySheet) {
        if (showHud && isPlaying && !showQualitySheet) {
            delay(4200L)
            showHud = false
        }
    }

    val currentVideoId = stream?.videoId.orEmpty()
    val targetVideoKey = remember(currentVideoId, autoPlay) {
        "$currentVideoId|$autoPlay"
    }

    // Apply playback speed and mute state dynamically through SDK
    LaunchedEffect(playbackSpeed, youTubePlayerRef) {
        youTubePlayerRef?.setPlaybackRate(playbackSpeed.toYtRate())
    }
    LaunchedEffect(isMuted, youTubePlayerRef) {
        val player = youTubePlayerRef ?: return@LaunchedEffect
        if (isMuted) player.mute() else player.unMute()
    }
    LaunchedEffect(targetVideoKey, youTubePlayerRef) {
        val player = youTubePlayerRef ?: return@LaunchedEffect
        if (currentVideoId.isNotBlank() && loadedVideoKey != targetVideoKey) {
            playerErrorMessage = null
            currentPositionSec = 0f
            if (autoPlay) {
                player.loadVideo(currentVideoId, 0f)
            } else {
                player.cueVideo(currentVideoId, 0f)
            }
            loadedVideoKey = targetVideoKey
        }
    }

    val movablePlayerSurface = remember {
        movableContentOf {
            if (currentVideoId.isBlank()) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_btv_banner),
                        contentDescription = "BTV Channel Backdrop",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.45f))
                    )
                }
            } else {
                BtvYouTubeSdkPlayer(
                    videoId = currentVideoId,
                    autoPlay = autoPlay,
                    initialMuted = isMuted,
                    initialSpeed = playbackSpeed,
                    onPlayerReady = { player ->
                        youTubePlayerRef = player
                        loadedVideoKey = targetVideoKey
                    },
                    onPlaybackStateChanged = { playing ->
                        if (playing) playerErrorMessage = null
                        onPlayingChanged(playing)
                    },
                    onCurrentSecondChanged = { sec -> currentPositionSec = sec },
                    onErrorChanged = { errMsg -> playerErrorMessage = errMsg }
                )
            }
        }
    }

    val playerViewportContent: @Composable (Boolean) -> Unit = { fullscreenMode ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    showHud = !showHud
                }
        ) {
            movablePlayerSurface()

            if (playerErrorMessage != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.82f))
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = playerErrorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    playerErrorMessage = null
                                    if (currentVideoId.isNotBlank()) {
                                        youTubePlayerRef?.loadVideo(currentVideoId, 0f)
                                    }
                                },
                                shape = CircleShape
                            ) {
                                Text("Retry")
                            }
                            OutlinedButton(
                                onClick = {
                                    val url = stream?.watchUrl
                                        ?: "https://www.youtube.com/@btveverywhere"
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                },
                                shape = CircleShape
                            ) {
                                Text("Open YouTube", color = Color.White)
                            }
                        }
                    }
                }
            }

            // Live Chat Overlay mimicking YouTube Live Chat
            AnimatedVisibility(
                visible = isLiveChatOverlayEnabled,
                enter = fadeIn() + slideInVertically { it / 3 },
                exit = fadeOut() + slideOutVertically { it / 3 },
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(
                        start = 12.dp,
                        end = 12.dp,
                        bottom = if (showHud) 68.dp else 12.dp
                    )
                    .widthIn(max = if (fullscreenMode) 380.dp else 320.dp)
            ) {
                LiveChatOverlayPanel(
                    messages = chatMessages,
                    isLiveStream = stream?.isLiveNow == true,
                    compactMode = !fullscreenMode,
                    onSendMessage = onSendChatMessage,
                    onClose = onToggleLiveChat
                )
            }

            // Expressive Controls Overlay HUD
            AnimatedVisibility(
                visible = showHud,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(240)),
                modifier = Modifier.fillMaxSize()
            ) {
                PlayerHudOverlay(
                    stream = stream,
                    quality = quality,
                    isPlaying = isPlaying,
                    isMuted = isMuted,
                    isLiveChatEnabled = isLiveChatOverlayEnabled,
                    isFullscreen = fullscreenMode,
                    onPlayPause = {
                        val next = !isPlaying
                        onPlayingChanged(next)
                        if (next) youTubePlayerRef?.play() else youTubePlayerRef?.pause()
                    },
                    onSeekDelta = { delta ->
                        val target = (currentPositionSec + delta).coerceAtLeast(0f)
                        youTubePlayerRef?.seekTo(target)
                    },
                    onToggleMute = onToggleMute,
                    onToggleLiveChat = onToggleLiveChat,
                    onOpenQualitySheet = { showQualitySheet = true },
                    onToggleFullscreen = {
                        if (fullscreenMode) onExitFullscreen() else onToggleFullscreen()
                    }
                )
            }
        }
    }

    if (isFullscreen) {
        FullscreenPlayerDialog(
            onDismiss = onExitFullscreen
        ) {
            playerViewportContent(true)
        }
    } else if (isCenteredWindow) {
        Dialog(
            onDismissRequest = { onCloseWindow?.invoke() },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            BackHandler(onBack = { onCloseWindow?.invoke() })
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        onCloseWindow?.invoke()
                    }
                    .padding(horizontal = 16.dp, vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(30.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    tonalElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                        .testTag("centered_player_window")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                LiveBadgePill(
                                    isLive = stream?.isLiveNow == true,
                                    label = stream?.durationOrLiveLabel ?: "BTV"
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stream?.title ?: "@btveverywhere Broadcast",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onCloseWindow?.invoke() },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("close_player_window")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Close video player window"
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9.2f),
                            shape = RoundedCornerShape(22.dp),
                            color = Color.Black,
                            tonalElevation = 4.dp
                        ) {
                            playerViewportContent(false)
                        }

                        val meta = listOfNotNull(
                            stream?.viewCountText?.takeIf { it.isNotBlank() },
                            stream?.publishedLabel?.takeIf { it.isNotBlank() },
                            "Quality: ${quality.badge}"
                        ).joinToString(" • ")

                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                        }

                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            item {
                                FilledTonalButton(
                                    onClick = onToggleLiveChat,
                                    shape = CircleShape,
                                    modifier = Modifier.testTag("stream_action_chat")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Forum,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isLiveChatOverlayEnabled) "Chat On" else "Chat Off")
                                }
                            }
                            if (onToggleSave != null) {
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
                            }
                            item {
                                FilledTonalButton(
                                    onClick = onToggleFullscreen,
                                    shape = CircleShape
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Fullscreen,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Fullscreen")
                                }
                            }
                            if (onShare != null) {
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
                            }
                            item {
                                OutlinedButton(
                                    onClick = {
                                        val url = stream?.watchUrl ?: "https://www.youtube.com/@btveverywhere"
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    },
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
        }
    } else {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9.2f),
            shape = RoundedCornerShape(28.dp),
            color = Color.Black,
            tonalElevation = 6.dp
        ) {
            playerViewportContent(false)
        }
    }

    if (showQualitySheet) {
        ModalBottomSheet(
            onDismissRequest = { showQualitySheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
        ) {
            StreamSettingsSheetContent(
                selectedQuality = quality,
                selectedSpeed = playbackSpeed,
                streamUrl = stream?.watchUrl ?: "https://www.youtube.com/@btveverywhere",
                onSelectQuality = { q ->
                    onSelectQuality(q)
                    showQualitySheet = false
                },
                onSelectSpeed = { s ->
                    onSelectSpeed(s)
                    showQualitySheet = false
                },
                onOpenExternal = { url ->
                    showQualitySheet = false
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            )
        }
    }
}

@Composable
private fun FullscreenPlayerDialog(
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    DisposableEffect(activity) {
        val originalOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        onDispose {
            activity?.requestedOrientation = originalOrientation
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler(onBack = onDismiss)
        val view = LocalView.current
        DisposableEffect(view) {
            val window = activity?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
            onDispose {
                controller?.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            content()
        }
    }
}

@Composable
private fun PlayerHudOverlay(
    stream: BtvStream?,
    quality: StreamQuality,
    isPlaying: Boolean,
    isMuted: Boolean,
    isLiveChatEnabled: Boolean,
    isFullscreen: Boolean,
    onPlayPause: () -> Unit,
    onSeekDelta: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onToggleLiveChat: () -> Unit,
    onOpenQualitySheet: () -> Unit,
    onToggleFullscreen: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.72f),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.80f)
                    )
                )
            )
            .padding(12.dp)
    ) {
        // Top HUD Row
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                LiveBadgePill(
                    isLive = stream?.isLiveNow == true,
                    label = stream?.durationOrLiveLabel ?: "BTV"
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stream?.title ?: "@btveverywhere Live",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Live Chat Overlay Toggle Chip
                Surface(
                    onClick = onToggleLiveChat,
                    shape = CircleShape,
                    color = if (isLiveChatEnabled) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.9f)
                    } else {
                        Color.White.copy(alpha = 0.16f)
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("player_chat_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Forum,
                            contentDescription = "Toggle live chat overlay",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Chat",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }

                // Quality Settings Pill
                Surface(
                    onClick = onOpenQualitySheet,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.18f),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("player_quality_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "Stream quality and speed settings",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = quality.badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
            }
        }

        // Bottom HUD Row
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilledTonalIconButton(
                    onClick = onPlayPause,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("player_play_pause")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause stream" else "Play stream"
                    )
                }

                if (stream?.isLiveNow != true) {
                    IconButton(
                        onClick = { onSeekDelta(-10) },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Replay10,
                            contentDescription = "Rewind 10 seconds",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = { onSeekDelta(10) },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Forward10,
                            contentDescription = "Forward 10 seconds",
                            tint = Color.White
                        )
                    }
                }

                IconButton(
                    onClick = onToggleMute,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("player_mute_button")
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = if (isMuted) "Unmute stream" else "Mute stream",
                        tint = Color.White
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!stream?.viewCountText.isNullOrBlank()) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = stream?.viewCountText.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            maxLines = 1
                        )
                    }
                }

                FilledTonalIconButton(
                    onClick = onToggleFullscreen,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = Color.White.copy(alpha = 0.18f),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .size(44.dp)
                        .testTag("player_fullscreen_button")
                ) {
                    Icon(
                        imageVector = if (isFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                        contentDescription = if (isFullscreen) "Exit fullscreen" else "Enter fullscreen"
                    )
                }
            }
        }
    }
}

@Composable
fun LiveBadgePill(
    isLive: Boolean,
    label: String,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "livePulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dotAlpha"
    )

    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = if (isLive) LiveRedPulse else Color.White.copy(alpha = 0.22f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isLive) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .alpha(dotAlpha)
                        .clip(CircleShape)
                        .background(Color.White)
                )
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
                text = label.ifBlank { "STREAM" },
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun LiveChatOverlayPanel(
    messages: List<LiveChatMessage>,
    isLiveStream: Boolean,
    compactMode: Boolean,
    onSendMessage: (String) -> Unit,
    onClose: () -> Unit
) {
    var draftMessage by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xCC0D101E),
        modifier = Modifier
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.14f),
                shape = RoundedCornerShape(22.dp)
            )
    ) {
        Column(
            modifier = Modifier.padding(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (isLiveStream) LiveRedPulse else MaterialTheme.colorScheme.secondary)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isLiveStream) "Live Chat" else "Stream Chat",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Hide live chat overlay",
                        tint = Color.White.copy(alpha = 0.75f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            if (messages.isEmpty()) {
                Text(
                    text = if (isLiveStream) {
                        "Connected to live chat. Say hello below!"
                    } else {
                        "Live chat activates during live broadcasts. Drop a reaction or note below."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.padding(vertical = 6.dp)
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = if (compactMode) 110.dp else 180.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    items(messages, key = { it.id }) { msg ->
                        LiveChatRow(message = msg)
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Quick emoji reactions + composer
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(listOf("🔥", "👏", "📺", "❤️", "⚡")) { emoji ->
                    Surface(
                        onClick = { onSendMessage(emoji) },
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = emoji,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = draftMessage,
                    onValueChange = { draftMessage = it },
                    placeholder = {
                        Text(
                            text = "Chat on BTV…",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.55f)
                        )
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(color = Color.White),
                    shape = CircleShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                        cursorColor = MaterialTheme.colorScheme.primary
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (draftMessage.isNotBlank()) {
                                onSendMessage(draftMessage)
                                draftMessage = ""
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .testTag("live_chat_input")
                )
                Spacer(modifier = Modifier.width(6.dp))
                FilledTonalIconButton(
                    onClick = {
                        if (draftMessage.isNotBlank()) {
                            onSendMessage(draftMessage)
                            draftMessage = ""
                        }
                    },
                    enabled = draftMessage.isNotBlank(),
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("live_chat_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send chat message",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveChatRow(message: LiveChatMessage) {
    val badgeColors = listOf(
        Color(0xFFFF5470),
        Color(0xFF6366F1),
        Color(0xFF14B8A6),
        Color(0xFFF59E0B),
        Color(0xFFEC4899)
    )
    val avatarColor = badgeColors[message.accentSeed % badgeColors.size]

    Row(
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
                .clip(CircleShape)
                .background(avatarColor)
        ) {
            Text(
                text = message.authorInitials,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.width(7.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = message.authorName,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (message.isHostMessage) Color(0xFFFFCA62) else Color.White.copy(alpha = 0.78f),
                    fontWeight = FontWeight.Bold
                )
                if (message.badgeLabel.isNotBlank()) {
                    Spacer(modifier = Modifier.width(5.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = if (message.isHostMessage) {
                            Color(0xFFFFCA62).copy(alpha = 0.25f)
                        } else {
                            Color.White.copy(alpha = 0.16f)
                        }
                    ) {
                        Text(
                            text = message.badgeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = message.timestampLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                    color = Color.White.copy(alpha = 0.45f)
                )
            }
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White
            )
        }
    }
}

@Composable
private fun StreamSettingsSheetContent(
    selectedQuality: StreamQuality,
    selectedSpeed: PlaybackSpeed,
    streamUrl: String,
    onSelectQuality: (StreamQuality) -> Unit,
    onSelectSpeed: (PlaybackSpeed) -> Unit,
    onOpenExternal: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 28.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Filled.HighQuality,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "Stream Quality & Playback",
                style = MaterialTheme.typography.headlineSmall
            )
        }
        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "VIDEO RESOLUTION",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(8.dp))

        StreamQuality.entries.forEach { q ->
            val selected = q == selectedQuality
            Surface(
                onClick = { onSelectQuality(q) },
                shape = RoundedCornerShape(16.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 3.dp)
                    .testTag("quality_option_${q.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = q.label,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(14.dp))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.Speed,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "PLAYBACK SPEED",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(8.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            items(PlaybackSpeed.entries) { speed ->
                val isSelected = speed == selectedSpeed
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelectSpeed(speed) },
                    label = { Text(speed.label) },
                    shape = CircleShape,
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        TextButton(
            onClick = { onOpenExternal(streamUrl) },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Open stream in YouTube app")
        }
    }
}

@Composable
private fun BtvYouTubeSdkPlayer(
    videoId: String,
    autoPlay: Boolean,
    initialMuted: Boolean,
    initialSpeed: PlaybackSpeed,
    onPlayerReady: (YouTubePlayer) -> Unit,
    onPlaybackStateChanged: (Boolean) -> Unit,
    onCurrentSecondChanged: (Float) -> Unit,
    onErrorChanged: (String?) -> Unit
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestVideoId by rememberUpdatedState(videoId)
    val latestAutoPlay by rememberUpdatedState(autoPlay)
    val latestMuted by rememberUpdatedState(initialMuted)
    val latestSpeed by rememberUpdatedState(initialSpeed)

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            YouTubePlayerView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                enableAutomaticInitialization = false
                matchParent()
                lifecycleOwner.lifecycle.addObserver(this)

                // android-youtube-player 13.1.0 requires IFramePlayerOptions.Builder(context)
                // with an origin matching the app package to satisfy YouTube embedder verification
                // and prevent Error 152-4 / Error 153 (REQUEST_MISSING_HTTP_REFERER).
                val options = IFramePlayerOptions.Builder(ctx)
                    .controls(0)
                    .rel(0)
                    .ivLoadPolicy(3)
                    .autoplay(if (latestAutoPlay) 1 else 0)
                    .mute(if (latestMuted) 1 else 0)
                    .origin("https://${ctx.packageName}")
                    .build()

                val listener = object : AbstractYouTubePlayerListener() {
                    override fun onReady(youTubePlayer: YouTubePlayer) {
                        onErrorChanged(null)
                        if (latestMuted) youTubePlayer.mute() else youTubePlayer.unMute()
                        youTubePlayer.setPlaybackRate(latestSpeed.toYtRate())
                        if (latestVideoId.isNotBlank()) {
                            if (latestAutoPlay) {
                                youTubePlayer.loadVideo(latestVideoId, 0f)
                            } else {
                                youTubePlayer.cueVideo(latestVideoId, 0f)
                            }
                        }
                        onPlayerReady(youTubePlayer)
                    }

                    override fun onStateChange(
                        youTubePlayer: YouTubePlayer,
                        state: PlayerConstants.PlayerState
                    ) {
                        when (state) {
                            PlayerConstants.PlayerState.PLAYING -> {
                                onErrorChanged(null)
                                onPlaybackStateChanged(true)
                            }
                            PlayerConstants.PlayerState.PAUSED,
                            PlayerConstants.PlayerState.ENDED -> onPlaybackStateChanged(false)
                            else -> Unit
                        }
                    }

                    override fun onCurrentSecond(youTubePlayer: YouTubePlayer, second: Float) {
                        onCurrentSecondChanged(second)
                    }

                    override fun onError(
                        youTubePlayer: YouTubePlayer,
                        error: PlayerConstants.PlayerError
                    ) {
                        Log.e("BtvYouTubeSdkPlayer", "YouTube Player SDK Error: $error")
                        val message = when (error) {
                            PlayerConstants.PlayerError.REQUEST_MISSING_HTTP_REFERER ->
                                "Player origin verification failed (152-4 / 153). Tap Retry or watch in YouTube."
                            PlayerConstants.PlayerError.VIDEO_NOT_PLAYABLE_IN_EMBEDDED_PLAYER ->
                                "This video disables in-app embedding. Open it directly in YouTube."
                            PlayerConstants.PlayerError.VIDEO_NOT_FOUND ->
                                "Broadcast unavailable or removed."
                            PlayerConstants.PlayerError.INVALID_PARAMETER_IN_REQUEST ->
                                "Invalid stream ID."
                            else ->
                                "Stream playback error ($error). Tap Retry or open in YouTube."
                        }
                        onPlaybackStateChanged(false)
                        onErrorChanged(message)
                    }
                }

                initialize(listener, true, options)
            }
        },
        onRelease = { playerView ->
            lifecycleOwner.lifecycle.removeObserver(playerView)
            playerView.release()
        }
    )
}

private fun PlaybackSpeed.toYtRate(): PlayerConstants.PlaybackRate = when (this) {
    PlaybackSpeed.X0_5 -> PlayerConstants.PlaybackRate.RATE_0_5
    PlaybackSpeed.X1_0 -> PlayerConstants.PlaybackRate.RATE_1
    PlaybackSpeed.X1_25 -> PlayerConstants.PlaybackRate.RATE_1_25
    PlaybackSpeed.X1_5 -> PlayerConstants.PlaybackRate.RATE_1_5
    PlaybackSpeed.X2_0 -> PlayerConstants.PlaybackRate.RATE_2
}
