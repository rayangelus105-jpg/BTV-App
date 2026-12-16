package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import com.example.data.auth.authStateFlow
import com.example.data.model.BtvStream
import com.example.data.model.ChannelSyncPayload
import com.example.data.model.UiState
import com.example.data.preferences.LocalPreferencesStore
import com.example.data.remote.YouTubeChannelSyncService
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import com.example.data.auth.onGoogleSignInClicked
import com.example.data.repository.BtvAccountRepository
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.GuestSettingsScreen
import com.example.ui.screens.NewsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StreamScreen
import com.example.ui.theme.BtvTheme
import com.example.ui.viewmodel.BtvMainViewModel
import com.example.ui.viewmodel.GuestBtvViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import androidx.credentials.CredentialManager
import androidx.compose.runtime.rememberCoroutineScope

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val localPrefs = remember { LocalPreferencesStore(applicationContext) }
            val prefs by localPrefs.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = com.example.data.preferences.LocalAppPreferences()
            )
            BtvTheme(
                themeMode = prefs.themeMode,
                dynamicColor = prefs.dynamicColorEnabled
            ) {
                BtvRootApp(localPrefs = localPrefs)
            }
        }
    }
}

@Composable
private fun BtvRootApp(localPrefs: LocalPreferencesStore) {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(
        initialValue = auth.currentUser
    )
    var isGuestMode by rememberSaveable { mutableStateOf(false) }
    val user = currentUser

    LaunchedEffect(user) {
        if (user != null) {
            isGuestMode = false
        }
    }

    when {
        user != null -> {
            key(user.uid) {
                BtvAuthenticatedApp(
                    currentUserId = user.uid,
                    localPrefs = localPrefs
                )
            }
        }
        isGuestMode -> {
            BtvGuestApp(
                localPrefs = localPrefs,
                onBackToSignIn = { isGuestMode = false }
            )
        }
        else -> {
            AuthScreen(
                onAuthSuccess = {
                    isGuestMode = false
                },
                onContinueWithoutAccount = {
                    isGuestMode = true
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BtvAuthenticatedApp(
    currentUserId: String,
    localPrefs: LocalPreferencesStore
) {
    val context = LocalContext.current
    val viewModel: BtvMainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                BtvMainViewModel(
                    currentUserId = currentUserId,
                    accountRepository = BtvAccountRepository(db),
                    localPrefs = localPrefs,
                    syncService = YouTubeChannelSyncService()
                )
            }
        }
    )

    val syncState by viewModel.channelSyncState.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val playerState by viewModel.playerState.collectAsStateWithLifecycle()
    val liveChatMessages by viewModel.liveChatMessages.collectAsStateWithLifecycle()
    val filteredStreams by viewModel.filteredStreams.collectAsStateWithLifecycle()
    val filteredNews by viewModel.filteredNewsPosts.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedNewsCategory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val savedIds by viewModel.savedExternalIds.collectAsStateWithLifecycle()
    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val savedItemsState by viewModel.savedItemsState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

    // 2 tabs: Index 0 = Stream, Index 1 = News
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissBanner()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val userPhoto = Firebase.auth.currentUser?.photoUrl?.toString().orEmpty()
        val hasLiveNow = (syncState as? UiState.Success<ChannelSyncPayload>)
            ?.data?.streams?.any { it.isLiveNow } == true

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        HeaderSearchField(
                            query = searchQuery,
                            onQueryChange = viewModel::updateSearchQuery,
                            placeholder = "Search videos or posts…",
                            showLiveBadge = hasLiveNow,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 6.dp)
                                .testTag("header_search_input")
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = { showSettings = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("open_settings_button")
                        ) {
                            if (userPhoto.isNotBlank()) {
                                AsyncImage(
                                    model = userPhoto,
                                    contentDescription = "Account and settings",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = "Account and settings"
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    ExpressiveNavigationBar(
                        selectedIndex = selectedTabIndex,
                        onSelectTab = { selectedTabIndex = it }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.weight(1f))
                        NavigationRailItem(
                            selected = selectedTabIndex == 0,
                            onClick = { selectedTabIndex = 0 },
                            icon = {
                                Icon(
                                    imageVector = if (selectedTabIndex == 0) Icons.Filled.LiveTv else Icons.Outlined.LiveTv,
                                    contentDescription = "Stream tab"
                                )
                            },
                            label = { Text("Stream") },
                            modifier = Modifier.testTag("tab_stream")
                        )
                        NavigationRailItem(
                            selected = selectedTabIndex == 1,
                            onClick = { selectedTabIndex = 1 },
                            icon = {
                                Icon(
                                    imageVector = if (selectedTabIndex == 1) Icons.Filled.Newspaper else Icons.Outlined.Newspaper,
                                    contentDescription = "News tab"
                                )
                            },
                            label = { Text("News") },
                            modifier = Modifier.testTag("tab_news")
                        )
                        Spacer(Modifier.weight(1f))
                    }
                }

                Crossfade(
                    targetState = selectedTabIndex,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "tabCrossfade",
                    modifier = Modifier.weight(1f)
                ) { tab ->
                    when (tab) {
                        0 -> StreamScreen(
                            syncState = syncState,
                            filteredStreams = filteredStreams,
                            selectedStream = playerState.selectedStream,
                            isPlayerWindowOpen = playerState.isPlayerWindowOpen,
                            searchQuery = searchQuery,
                            quality = playerState.quality,
                            playbackSpeed = playerState.playbackSpeed,
                            isFullscreen = playerState.isFullscreen,
                            isLiveChatEnabled = playerState.isLiveChatOverlayEnabled,
                            isMuted = playerState.isMuted,
                            isPlaying = playerState.isPlaying,
                            autoPlay = prefs.autoPlayStreams,
                            isRefreshing = isRefreshing,
                            liveChatMessages = liveChatMessages,
                            savedIds = savedIds,
                            onRefresh = { viewModel.refreshChannel(isManual = true) },
                            onClearSearch = { viewModel.updateSearchQuery("") },
                            onSelectStream = viewModel::selectStream,
                            onClosePlayerWindow = viewModel::closePlayerWindow,
                            onToggleFullscreen = { viewModel.toggleFullscreen(true) },
                            onExitFullscreen = { viewModel.toggleFullscreen(false) },
                            onToggleLiveChat = viewModel::toggleLiveChatOverlay,
                            onToggleMute = viewModel::toggleMute,
                            onPlayingChanged = viewModel::setPlaying,
                            onSelectQuality = viewModel::setStreamQuality,
                            onSelectSpeed = viewModel::setPlaybackSpeed,
                            onSendChatMessage = viewModel::sendUserChatMessage,
                            onToggleSaveStream = viewModel::toggleSaveStream
                        )

                        else -> NewsScreen(
                            syncState = syncState,
                            filteredPosts = filteredNews,
                            selectedCategory = selectedCategory,
                            compactLayout = prefs.compactNewsLayout,
                            isRefreshing = isRefreshing,
                            savedIds = savedIds,
                            searchQuery = searchQuery,
                            onClearSearch = { viewModel.updateSearchQuery("") },
                            onSelectCategory = viewModel::selectNewsCategory,
                            onRefresh = { viewModel.refreshChannel(isManual = true) },
                            onToggleSavePost = viewModel::toggleSavePost,
                            onWatchAttachedVideo = { videoId ->
                                val payload = (syncState as? UiState.Success<ChannelSyncPayload>)?.data
                                val streams = payload?.streams.orEmpty()
                                val target = streams.firstOrNull { it.videoId == videoId }
                                    ?: payload?.newsPosts?.firstOrNull { it.attachedVideoId == videoId }?.let { post ->
                                        BtvStream(
                                            videoId = videoId,
                                            title = post.attachedVideoTitle.ifBlank { "BTV Broadcast" },
                                            channelTitle = post.authorName.ifBlank { "BTV Everywhere" },
                                            thumbnailUrl = post.attachedVideoThumbnailUrl,
                                            viewCountText = "",
                                            durationOrLiveLabel = "VIDEO",
                                            isLiveNow = false,
                                            isUpcomingStream = false,
                                            publishedLabel = post.publishedLabel,
                                            watchUrl = "https://www.youtube.com/watch?v=$videoId"
                                        )
                                    }
                                if (target != null) {
                                    viewModel.selectStream(target)
                                    selectedTabIndex = 0
                                }
                            }
                        )
                    }
                }
            }
        }
        }

        AnimatedVisibility(
            visible = showSettings,
            enter = slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) + fadeIn(animationSpec = tween(300)),
            exit = slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) + fadeOut(animationSpec = tween(300)),
            modifier = Modifier.fillMaxSize()
        ) {
            SettingsScreen(
                userProfileState = userProfileState,
                savedItemsState = savedItemsState,
                preferences = prefs,
                onBack = { showSettings = false },
                onUpdateTheme = viewModel::updateThemeMode,
                onUpdateDynamicColor = viewModel::updateDynamicColor,
                onUpdateAutoPlay = viewModel::updateAutoPlay,
                onUpdateNewsAlerts = viewModel::updateNewsAlerts,
                onUpdateCompactNews = viewModel::updateCompactNews,
                onUpdateQuality = viewModel::setStreamQuality,
                onUpdateDisplayName = viewModel::updateDisplayName,
                onClearSavedLibrary = viewModel::clearSavedLibrary,
                onForceChannelSync = { viewModel.refreshChannel(isManual = true) },
                onAccountActionMessage = { /* surfaced via state/snackbar */ }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BtvGuestApp(
    localPrefs: LocalPreferencesStore,
    onBackToSignIn: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: GuestBtvViewModel = viewModel(
        key = "guest_news_only",
        factory = viewModelFactory {
            initializer {
                GuestBtvViewModel(
                    localPrefs = localPrefs,
                    syncService = YouTubeChannelSyncService()
                )
            }
        }
    )

    val syncState by viewModel.channelSyncState.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val filteredNews by viewModel.filteredNewsPosts.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedNewsCategory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()

    var showSettings by rememberSaveable { mutableStateOf(false) }
    var lockedPromptReason by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    Box(modifier = Modifier.fillMaxSize()) {
        BackHandler(enabled = !showSettings, onBack = onBackToSignIn)

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        HeaderSearchField(
                            query = searchQuery,
                            onQueryChange = viewModel::updateSearchQuery,
                            placeholder = "Search posts…",
                            showLiveBadge = false,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 4.dp)
                                .testTag("guest_header_search_input")
                        )
                    },
                    actions = {
                        TextButton(
                            onClick = onBackToSignIn,
                            modifier = Modifier.testTag("guest_top_sign_in_button")
                        ) {
                            Text("Sign In")
                        }
                        IconButton(
                            onClick = { showSettings = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("open_guest_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Settings,
                                contentDescription = "Guest settings"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            bottomBar = {
                if (!useRail) {
                    ExpressiveNavigationBar(
                        selectedIndex = 1,
                        isStreamLocked = true,
                        onSelectTab = { index ->
                            if (index == 0) {
                                lockedPromptReason =
                                    "The Stream tab, live chat overlay, and quality controls require signing in with a Google account."
                            }
                        }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.weight(1f))
                        NavigationRailItem(
                            selected = false,
                            onClick = {
                                lockedPromptReason =
                                    "The Stream tab, live chat overlay, and quality controls require signing in with a Google account."
                            },
                            icon = {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = "Stream tab locked"
                                )
                            },
                            label = { Text("Stream") },
                            modifier = Modifier.testTag("tab_stream_locked")
                        )
                        NavigationRailItem(
                            selected = true,
                            onClick = {},
                            icon = {
                                Icon(
                                    imageVector = Icons.Filled.Newspaper,
                                    contentDescription = "News tab"
                                )
                            },
                            label = { Text("News") },
                            modifier = Modifier.testTag("tab_news")
                        )
                        Spacer(Modifier.weight(1f))
                    }
                }

                NewsScreen(
                    syncState = syncState,
                    filteredPosts = filteredNews,
                    selectedCategory = selectedCategory,
                    compactLayout = prefs.compactNewsLayout,
                    isRefreshing = isRefreshing,
                    savedIds = emptySet(),
                    searchQuery = searchQuery,
                    onClearSearch = { viewModel.updateSearchQuery("") },
                    onSelectCategory = viewModel::selectNewsCategory,
                    onRefresh = { viewModel.refreshNews(isManual = true) },
                    onToggleSavePost = {
                        lockedPromptReason = "Sign in with Google to bookmark posts and sync them across devices."
                    },
                    onWatchAttachedVideo = {
                        lockedPromptReason = "Sign in with Google to watch @btveverywhere streams in the Stream tab."
                    },
                    showSavedFilter = false,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        }

        if (lockedPromptReason != null) {
        AlertDialog(
            onDismissRequest = { lockedPromptReason = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            title = { Text("Sign In Required") },
            text = { Text(lockedPromptReason.orEmpty()) },
            confirmButton = {
                Button(
                    onClick = {
                        lockedPromptReason = null
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = { /* AuthStateListener switches to BtvAuthenticatedApp */ },
                            onAuthError = { err -> lockedPromptReason = err },
                            scope = scope
                        )
                    }
                ) {
                    Text("Sign in with Google")
                }
            },
            dismissButton = {
                TextButton(onClick = { lockedPromptReason = null }) {
                    Text("Keep Reading News")
                }
            }
        )
    }

        AnimatedVisibility(
            visible = showSettings,
            enter = slideInHorizontally(initialOffsetX = { it }, animationSpec = tween(300)) + fadeIn(animationSpec = tween(300)),
            exit = slideOutHorizontally(targetOffsetX = { it }, animationSpec = tween(300)) + fadeOut(animationSpec = tween(300)),
            modifier = Modifier.fillMaxSize()
        ) {
            GuestSettingsScreen(
                preferences = prefs,
                onBack = { showSettings = false },
                onUpdateTheme = viewModel::updateThemeMode,
                onUpdateDynamicColor = viewModel::updateDynamicColor,
                onUpdateCompactNews = viewModel::updateCompactNews,
                onAuthSuccess = { showSettings = false },
                onAuthError = { msg ->
                    lockedPromptReason = msg
                }
            )
        }
    }
}

@Composable
private fun ExpressiveNavigationBar(
    selectedIndex: Int,
    onSelectTab: (Int) -> Unit,
    isStreamLocked: Boolean = false
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 3.dp
    ) {
        NavigationBarItem(
            selected = !isStreamLocked && selectedIndex == 0,
            onClick = { onSelectTab(0) },
            icon = {
                Icon(
                    imageVector = when {
                        isStreamLocked -> Icons.Filled.Lock
                        selectedIndex == 0 -> Icons.Filled.LiveTv
                        else -> Icons.Outlined.LiveTv
                    },
                    contentDescription = if (isStreamLocked) "Stream tab locked" else "Stream tab"
                )
            },
            label = {
                Text(
                    text = "Stream",
                    style = MaterialTheme.typography.labelMedium
                )
            },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                unselectedIconColor = if (isStreamLocked) {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                unselectedTextColor = if (isStreamLocked) {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            ),
            modifier = Modifier.testTag(if (isStreamLocked) "tab_stream_locked" else "tab_stream")
        )

        NavigationBarItem(
            selected = selectedIndex == 1,
            onClick = { onSelectTab(1) },
            icon = {
                Icon(
                    imageVector = if (selectedIndex == 1) Icons.Filled.Newspaper else Icons.Outlined.Newspaper,
                    contentDescription = "News tab"
                )
            },
            label = {
                Text(
                    text = "News",
                    style = MaterialTheme.typography.labelMedium
                )
            },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primaryContainer
            ),
            modifier = Modifier.testTag("tab_news")
        )
    }
}

@Composable
private fun HeaderSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    showLiveBadge: Boolean,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp,
        modifier = modifier.heightIn(min = 42.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = R.drawable.btv_launcher_fg),
                contentDescription = "BTV emblem",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = { focusManager.clearFocus() }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Clear search",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            } else if (showLiveBadge) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = "LIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}
