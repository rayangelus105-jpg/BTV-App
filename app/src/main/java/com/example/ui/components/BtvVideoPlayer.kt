package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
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
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.R
import com.example.data.auth.findActivity
import com.example.data.model.BtvStream
import com.example.data.model.LiveChatMessage
import com.example.data.model.PlaybackSpeed
import com.example.data.model.StreamQuality
import com.example.ui.theme.LiveRedPulse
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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showQualitySheet by remember { mutableStateOf(false) }
    var showHud by remember { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var loadedTargetKey by remember { mutableStateOf("") }

    // Auto-hide HUD while playing
    LaunchedEffect(showHud, isPlaying, showQualitySheet) {
        if (showHud && isPlaying && !showQualitySheet) {
            delay(4200L)
            showHud = false
        }
    }

    val targetKey = remember(stream?.videoId, channelId, autoPlay) {
        "${stream?.videoId.orEmpty()}|$channelId|$autoPlay"
    }

    // Apply dynamic JS commands when state changes
    LaunchedEffect(quality, webViewRef) {
        webViewRef?.evaluateJavascript(
            "if(window.btvSetQuality){window.btvSetQuality('${quality.ytQualityKey}');}",
            null
        )
    }
    LaunchedEffect(playbackSpeed, webViewRef) {
        webViewRef?.evaluateJavascript(
            "if(window.btvSetRate){window.btvSetRate(${playbackSpeed.rate});}",
            null
        )
    }
    LaunchedEffect(isMuted, webViewRef) {
        webViewRef?.evaluateJavascript(
            "if(window.btvSetMuted){window.btvSetMuted($isMuted);}",
            null
        )
    }

    val movablePlayerSurface = remember {
        movableContentOf {
            val videoId = stream?.videoId.orEmpty()
            if (videoId.isBlank() && channelId.isBlank()) {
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
                BtvYouTubeWebView(
                    videoId = videoId,
                    channelId = channelId,
                    autoPlay = autoPlay,
                    initialQuality = quality,
                    initialMuted = isMuted,
                    onWebViewReady = { wv -> webViewRef = wv },
                    onPlaybackStateChanged = { playing -> onPlayingChanged(playing) },
                    loadedTargetKey = loadedTargetKey,
                    targetKey = targetKey,
                    onTargetLoaded = { loadedTargetKey = it }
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

            // Live Chat Overlay mimicking YouTube Live Chat
            AnimatedVisibility(
                visible = isLiveChatOverlayEnabled,
                enter = fadeIn() + slideInVertically { it / 3 },
                exit = fadeOut() + slideOutVertically { it / 3 },
                modifier = Modifier
                    .align(if (fullscreenMode) Alignment.BottomStart else Alignment.BottomStart)
                    .padding(
                        start = 12.dp,
                        end = if (fullscreenMode) 12.dp else 12.dp,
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
                        val cmd = if (next) "btvPlay()" else "btvPause()"
                        webViewRef?.evaluateJavascript("if(window.$cmd){window.$cmd();}", null)
                    },
                    onSeekDelta = { delta ->
                        webViewRef?.evaluateJavascript("if(window.btvSeekDelta){window.btvSeekDelta($delta);}", null)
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

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun BtvYouTubeWebView(
    videoId: String,
    channelId: String,
    autoPlay: Boolean,
    initialQuality: StreamQuality,
    initialMuted: Boolean,
    loadedTargetKey: String,
    targetKey: String,
    onTargetLoaded: (String) -> Unit,
    onWebViewReady: (WebView) -> Unit,
    onPlaybackStateChanged: (Boolean) -> Unit
) {
    val htmlContent = remember(videoId, channelId, autoPlay) {
        buildYouTubeEmbedHtml(
            videoId = videoId,
            channelId = channelId,
            autoPlay = autoPlay,
            initialQuality = initialQuality.ytQualityKey,
            initialMuted = initialMuted
        )
    }

    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(AndroidColor.BLACK)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                settings.loadWithOverviewMode = true
                settings.useWideViewPort = true
                settings.cacheMode = WebSettings.LOAD_DEFAULT
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val url = request?.url?.toString().orEmpty()
                        return if (url.contains("youtube.com") || url.contains("googlevideo.com")) {
                            false
                        } else {
                            true
                        }
                    }
                }
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onStateChange(stateCode: Int) {
                            post {
                                when (stateCode) {
                                    1 -> onPlaybackStateChanged(true)
                                    2, 0 -> onPlaybackStateChanged(false)
                                }
                            }
                        }
                    },
                    "AndroidBridge"
                )
                onWebViewReady(this)
                loadDataWithBaseURL(
                    "https://www.youtube.com",
                    htmlContent,
                    "text/html",
                    "utf-8",
                    null
                )
                onTargetLoaded(targetKey)
            }
        },
        update = { webView ->
            onWebViewReady(webView)
            if (loadedTargetKey != targetKey) {
                webView.loadDataWithBaseURL(
                    "https://www.youtube.com",
                    htmlContent,
                    "text/html",
                    "utf-8",
                    null
                )
                onTargetLoaded(targetKey)
            }
        }
    )
}

private fun buildYouTubeEmbedHtml(
    videoId: String,
    channelId: String,
    autoPlay: Boolean,
    initialQuality: String,
    initialMuted: Boolean
): String {
    val playerVars = if (videoId.isNotBlank()) {
        """
        videoId: '$videoId',
        """.trimIndent()
    } else {
        """
        playerVars: {
            listType: 'user_uploads',
            autoplay: ${if (autoPlay) 1 else 0},
            playsinline: 1,
            controls: 0,
            modestbranding: 1,
            rel: 0
        },
        """.trimIndent()
    }
    val embedSrc = if (videoId.isNotBlank()) {
        "https://www.youtube.com/embed/$videoId?enablejsapi=1&playsinline=1&autoplay=${if (autoPlay) 1 else 0}&controls=0&modestbranding=1&rel=0&origin=https://www.youtube.com"
    } else {
        "https://www.youtube.com/embed/live_stream?channel=$channelId&enablejsapi=1&playsinline=1&autoplay=${if (autoPlay) 1 else 0}&controls=0&modestbranding=1&rel=0&origin=https://www.youtube.com"
    }

    return """
        <!DOCTYPE html>
        <html>
        <head>
          <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
          <style>
            * { margin: 0; padding: 0; box-sizing: border-box; }
            html, body { width: 100%; height: 100%; background: #000; overflow: hidden; }
            #player { width: 100%; height: 100%; border: 0; }
          </style>
        </head>
        <body>
          <iframe id="player"
            src="$embedSrc"
            allow="autoplay; encrypted-media; picture-in-picture"
            allowfullscreen>
          </iframe>
          <script src="https://www.youtube.com/iframe_api"></script>
          <script>
            var ytPlayer = null;
            var pendingQuality = '$initialQuality';
            var pendingMuted = $initialMuted;

            function onYouTubeIframeAPIReady() {
              ytPlayer = new YT.Player('player', {
                $playerVars
                events: {
                  'onReady': function(event) {
                    if (pendingMuted) event.target.mute();
                    if (pendingQuality && pendingQuality !== 'default') {
                      event.target.setPlaybackQuality(pendingQuality);
                    }
                  },
                  'onStateChange': function(event) {
                    if (window.AndroidBridge && window.AndroidBridge.onStateChange) {
                      window.AndroidBridge.onStateChange(event.data);
                    }
                  }
                }
              });
            }

            window.btvPlay = function() {
              if (ytPlayer && ytPlayer.playVideo) ytPlayer.playVideo();
            };
            window.btvPause = function() {
              if (ytPlayer && ytPlayer.pauseVideo) ytPlayer.pauseVideo();
            };
            window.btvSetMuted = function(muted) {
              pendingMuted = muted;
              if (!ytPlayer) return;
              if (muted && ytPlayer.mute) ytPlayer.mute();
              else if (!muted && ytPlayer.unMute) ytPlayer.unMute();
            };
            window.btvSetQuality = function(q) {
              pendingQuality = q;
              if (ytPlayer && ytPlayer.setPlaybackQuality) ytPlayer.setPlaybackQuality(q);
            };
            window.btvSetRate = function(rate) {
              if (ytPlayer && ytPlayer.setPlaybackRate) ytPlayer.setPlaybackRate(rate);
            };
            window.btvSeekDelta = function(delta) {
              if (ytPlayer && ytPlayer.getCurrentTime && ytPlayer.seekTo) {
                var target = Math.max(0, ytPlayer.getCurrentTime() + delta);
                ytPlayer.seekTo(target, true);
              }
            };
          </script>
        </body>
        </html>
    """.trimIndent()
}
