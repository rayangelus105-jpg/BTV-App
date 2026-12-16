package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BtvNewsPost
import com.example.data.model.BtvStream
import com.example.data.model.ChannelInfo
import com.example.data.model.ChannelSyncPayload
import com.example.data.model.LiveChatMessage
import com.example.data.model.NewsCategory
import com.example.data.model.PlaybackSpeed
import com.example.data.model.SavedItem
import com.example.data.model.StreamQuality
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.preferences.LocalAppPreferences
import com.example.data.preferences.LocalPreferencesStore
import com.example.data.remote.YouTubeChannelSyncService
import com.example.data.repository.BtvAccountRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlayerUiState(
    val selectedStream: BtvStream? = null,
    val isPlayerWindowOpen: Boolean = false,
    val quality: StreamQuality = StreamQuality.AUTO,
    val playbackSpeed: PlaybackSpeed = PlaybackSpeed.X1_0,
    val isFullscreen: Boolean = false,
    val isLiveChatOverlayEnabled: Boolean = true,
    val isMuted: Boolean = false,
    val isPlaying: Boolean = true,
    val playerStatusMessage: String = "Ready"
)

class BtvMainViewModel(
    private val currentUserId: String,
    private val accountRepository: BtvAccountRepository,
    private val localPrefs: LocalPreferencesStore,
    private val syncService: YouTubeChannelSyncService = YouTubeChannelSyncService()
) : ViewModel() {

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        accountRepository.observeUserProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { profile ->
                if (profile != null) {
                    localPrefs.syncFromCloud(
                        themeMode = ThemeMode.fromRaw(profile.preferredTheme),
                        dynamicColorEnabled = profile.dynamicColorEnabled,
                        autoPlayStreams = profile.autoPlayStreams,
                        compactNewsLayout = profile.compactNewsLayout,
                        newsNotificationsEnabled = profile.newsNotificationsEnabled
                    )
                }
                UiState.Success(profile)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing profile", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load account profile"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val savedItemsState: StateFlow<UiState<List<SavedItem>>> =
        accountRepository.observeSavedItems(currentUserId)
            .map<List<SavedItem>, UiState<List<SavedItem>>> { items ->
                UiState.Success(items)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing saved items", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load saved library"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val preferences: StateFlow<LocalAppPreferences> = localPrefs.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = LocalAppPreferences()
        )

    private val _channelSyncState = MutableStateFlow<UiState<ChannelSyncPayload>>(UiState.Loading)
    val channelSyncState: StateFlow<UiState<ChannelSyncPayload>> = _channelSyncState.asStateFlow()

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _selectedNewsCategory = MutableStateFlow(NewsCategory.ALL)
    val selectedNewsCategory: StateFlow<NewsCategory> = _selectedNewsCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _playerState = MutableStateFlow(PlayerUiState())
    val playerState: StateFlow<PlayerUiState> = _playerState.asStateFlow()

    private val _liveChatMessages = MutableStateFlow<List<LiveChatMessage>>(emptyList())
    val liveChatMessages: StateFlow<List<LiveChatMessage>> = _liveChatMessages.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    val savedExternalIds: StateFlow<Set<String>> = savedItemsState
        .map { state ->
            when (state) {
                is UiState.Success -> state.data.map { it.externalId }.toSet()
                else -> emptySet()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptySet())

    val filteredStreams: StateFlow<List<BtvStream>> = combine(
        _channelSyncState,
        _searchQuery
    ) { syncState, query ->
        val streams = (syncState as? UiState.Success)?.data?.streams ?: emptyList()
        val normalized = query.trim()
        if (normalized.isEmpty()) {
            streams
        } else {
            streams.filter { stream ->
                stream.title.contains(normalized, ignoreCase = true) ||
                    stream.durationOrLiveLabel.contains(normalized, ignoreCase = true) ||
                    stream.publishedLabel.contains(normalized, ignoreCase = true)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val filteredNewsPosts: StateFlow<List<BtvNewsPost>> = combine(
        _channelSyncState,
        _selectedNewsCategory,
        savedExternalIds,
        _searchQuery
    ) { syncState, category, savedIds, query ->
        val posts = (syncState as? UiState.Success)?.data?.newsPosts ?: emptyList()
        val byCategory = when (category) {
            NewsCategory.ALL -> posts
            NewsCategory.COMMUNITY -> posts.filter { it.sourceCategory == NewsCategory.COMMUNITY }
            NewsCategory.UPLOADS -> posts.filter { it.sourceCategory == NewsCategory.UPLOADS }
            NewsCategory.SAVED -> posts.filter { savedIds.contains(it.postId) }
        }
        val normalized = query.trim()
        if (normalized.isEmpty()) {
            byCategory
        } else {
            byCategory.filter { post ->
                post.contentText.contains(normalized, ignoreCase = true) ||
                    post.attachedVideoTitle.contains(normalized, ignoreCase = true) ||
                    post.authorName.contains(normalized, ignoreCase = true) ||
                    post.sourceCategory.label.contains(normalized, ignoreCase = true)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private var chatPollingJob: Job? = null

    init {
        viewModelScope.launch {
            Firebase.auth.currentUser?.let { user ->
                accountRepository.ensureUserProfile(user)
            }
        }
        viewModelScope.launch {
            localPrefs.preferencesFlow.collect { prefs ->
                _playerState.value = _playerState.value.copy(
                    quality = prefs.defaultQuality
                )
            }
        }
        refreshChannel(isManual = false)
    }

    fun refreshChannel(isManual: Boolean = true) {
        viewModelScope.launch {
            if (isManual) _isRefreshing.value = true else _channelSyncState.value = UiState.Loading
            val result = syncService.syncChannel("@btveverywhere")
            result.onSuccess { payload ->
                _channelSyncState.value = UiState.Success(payload)
                val currentSelected = _playerState.value.selectedStream
                val nextStream = payload.streams.firstOrNull { it.videoId == currentSelected?.videoId }
                    ?: payload.streams.firstOrNull()
                _playerState.value = _playerState.value.copy(selectedStream = nextStream)

                if (payload.liveChatMessages.isNotEmpty()) {
                    _liveChatMessages.value = payload.liveChatMessages
                }
                startLiveChatPolling(payload.liveChatApiKey, payload.liveChatContinuation)
            }.onFailure { err ->
                if (_channelSyncState.value !is UiState.Success) {
                    _channelSyncState.value = UiState.Error(
                        err.localizedMessage ?: "Could not sync @btveverywhere right now"
                    )
                } else {
                    _statusBanner.value = "Sync failed: ${err.localizedMessage ?: "Check connection"}"
                }
            }
            _isRefreshing.value = false
        }
    }

    private fun startLiveChatPolling(apiKey: String, initialContinuation: String) {
        chatPollingJob?.cancel()
        if (apiKey.isBlank() || initialContinuation.isBlank()) return
        chatPollingJob = viewModelScope.launch {
            var continuation = initialContinuation
            while (isActive && continuation.isNotBlank()) {
                delay(6500L)
                val (newMessages, nextCont) = syncService.fetchLiveChatMessages(apiKey, continuation)
                if (newMessages.isNotEmpty()) {
                    val existingIds = _liveChatMessages.value.map { it.id }.toSet()
                    val merged = (_liveChatMessages.value + newMessages.filterNot { it.id in existingIds })
                        .takeLast(60)
                    _liveChatMessages.value = merged
                }
                if (nextCont.isBlank()) break
                continuation = nextCont
            }
        }
    }

    fun selectStream(stream: BtvStream) {
        _playerState.value = _playerState.value.copy(
            selectedStream = stream,
            isPlayerWindowOpen = true,
            isPlaying = true
        )
        if (stream.isLiveNow) {
            viewModelScope.launch {
                val (apiKey, cont) = syncService.fetchLiveChatMetadata(stream.videoId)
                if (apiKey.isNotBlank() && cont.isNotBlank()) {
                    val (msgs, nextCont) = syncService.fetchLiveChatMessages(apiKey, cont)
                    if (msgs.isNotEmpty()) _liveChatMessages.value = msgs
                    startLiveChatPolling(apiKey, nextCont.ifBlank { cont })
                }
            }
        }
    }

    fun closePlayerWindow() {
        _playerState.value = _playerState.value.copy(
            isPlayerWindowOpen = false,
            isFullscreen = false,
            isPlaying = false
        )
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setStreamQuality(quality: StreamQuality) {
        _playerState.value = _playerState.value.copy(quality = quality)
        viewModelScope.launch { localPrefs.updateDefaultQuality(quality) }
    }

    fun setPlaybackSpeed(speed: PlaybackSpeed) {
        _playerState.value = _playerState.value.copy(playbackSpeed = speed)
    }

    fun toggleFullscreen(fullscreen: Boolean? = null) {
        val target = fullscreen ?: !_playerState.value.isFullscreen
        _playerState.value = _playerState.value.copy(isFullscreen = target)
    }

    fun toggleLiveChatOverlay() {
        _playerState.value = _playerState.value.copy(
            isLiveChatOverlayEnabled = !_playerState.value.isLiveChatOverlayEnabled
        )
    }

    fun toggleMute() {
        _playerState.value = _playerState.value.copy(isMuted = !_playerState.value.isMuted)
    }

    fun setPlaying(playing: Boolean) {
        _playerState.value = _playerState.value.copy(isPlaying = playing)
    }

    fun sendUserChatMessage(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        val user = Firebase.auth.currentUser
        val author = (user?.displayName?.takeIf { it.isNotBlank() } ?: "You").take(40)
        val msg = LiveChatMessage(
            id = "local_${System.currentTimeMillis()}",
            authorName = author,
            authorInitials = author.take(2).uppercase(),
            badgeLabel = "You",
            text = trimmed.take(200),
            timestampLabel = "Now",
            isHostMessage = false,
            accentSeed = kotlin.math.abs(author.hashCode())
        )
        _liveChatMessages.value = (_liveChatMessages.value + msg).takeLast(60)
    }

    fun selectNewsCategory(category: NewsCategory) {
        _selectedNewsCategory.value = category
    }

    fun toggleSaveStream(stream: BtvStream) {
        val currentlySaved = savedExternalIds.value.contains(stream.videoId)
        viewModelScope.launch {
            val result = accountRepository.toggleSaveItem(
                userId = currentUserId,
                itemType = "STREAM",
                externalId = stream.videoId,
                title = stream.title,
                summary = listOfNotNull(
                    stream.durationOrLiveLabel.takeIf { it.isNotBlank() },
                    stream.viewCountText.takeIf { it.isNotBlank() },
                    stream.publishedLabel.takeIf { it.isNotBlank() }
                ).joinToString(" • "),
                thumbnailUrl = stream.thumbnailUrl,
                publishedLabel = stream.publishedLabel,
                url = stream.watchUrl,
                currentlySaved = currentlySaved
            )
            result.onSuccess { saved ->
                _statusBanner.value = if (saved) "Saved stream to your BTV account" else "Removed stream from saved"
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to update saved item"
            }
        }
    }

    fun toggleSavePost(post: BtvNewsPost) {
        val currentlySaved = savedExternalIds.value.contains(post.postId)
        viewModelScope.launch {
            val result = accountRepository.toggleSaveItem(
                userId = currentUserId,
                itemType = "NEWS",
                externalId = post.postId,
                title = post.attachedVideoTitle.ifBlank { post.contentText.take(80) }.ifBlank { "BTV Channel Post" },
                summary = post.contentText,
                thumbnailUrl = post.attachmentImageUrl.ifBlank { post.attachedVideoThumbnailUrl },
                publishedLabel = post.publishedLabel,
                url = post.postUrl,
                currentlySaved = currentlySaved
            )
            result.onSuccess { saved ->
                _statusBanner.value = if (saved) "Saved post to your BTV account" else "Removed post from saved"
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to update saved post"
            }
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            localPrefs.updateTheme(mode)
            accountRepository.updateProfilePreferences(currentUserId, preferredTheme = mode)
        }
    }

    fun updateDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.updateDynamicColor(enabled)
            accountRepository.updateProfilePreferences(currentUserId, dynamicColorEnabled = enabled)
        }
    }

    fun updateAutoPlay(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.updateAutoPlay(enabled)
            accountRepository.updateProfilePreferences(currentUserId, autoPlayStreams = enabled)
        }
    }

    fun updateCompactNews(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.updateCompactNews(enabled)
            accountRepository.updateProfilePreferences(currentUserId, compactNewsLayout = enabled)
        }
    }

    fun updateNewsAlerts(enabled: Boolean) {
        viewModelScope.launch {
            localPrefs.updateNewsAlerts(enabled)
            accountRepository.updateProfilePreferences(currentUserId, newsNotificationsEnabled = enabled)
        }
    }

    fun updateDisplayName(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            accountRepository.updateProfilePreferences(currentUserId, displayName = trimmed)
                .onSuccess { _statusBanner.value = "Display name updated" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to update profile" }
        }
    }

    fun clearSavedLibrary() {
        viewModelScope.launch {
            accountRepository.clearAllSavedItems(currentUserId)
                .onSuccess { _statusBanner.value = "Cleared saved bookmarks from cloud" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to clear saved items" }
        }
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    override fun onCleared() {
        super.onCleared()
        chatPollingJob?.cancel()
    }

    private companion object {
        const val TAG = "BtvMainVM"
    }
}
