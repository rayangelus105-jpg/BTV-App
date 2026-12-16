package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.BtvNewsPost
import com.example.data.model.ChannelSyncPayload
import com.example.data.model.NewsCategory
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.data.preferences.LocalAppPreferences
import com.example.data.preferences.LocalPreferencesStore
import com.example.data.remote.YouTubeChannelSyncService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class GuestBtvViewModel(
    private val localPrefs: LocalPreferencesStore,
    private val syncService: YouTubeChannelSyncService = YouTubeChannelSyncService()
) : ViewModel() {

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

    val filteredNewsPosts: StateFlow<List<BtvNewsPost>> = combine(
        _channelSyncState,
        _selectedNewsCategory,
        _searchQuery
    ) { syncState, category, query ->
        val posts = (syncState as? UiState.Success)?.data?.newsPosts ?: emptyList()
        val byCategory = when (category) {
            NewsCategory.ALL -> posts
            NewsCategory.COMMUNITY -> posts.filter { it.sourceCategory == NewsCategory.COMMUNITY }
            NewsCategory.UPLOADS -> posts.filter { it.sourceCategory == NewsCategory.UPLOADS }
            NewsCategory.SAVED -> emptyList()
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

    init {
        refreshNews(isManual = false)
    }

    fun refreshNews(isManual: Boolean = true) {
        viewModelScope.launch {
            if (isManual) _isRefreshing.value = true else _channelSyncState.value = UiState.Loading
            val result = syncService.syncChannel("@btveverywhere")
            result.onSuccess { payload ->
                _channelSyncState.value = UiState.Success(payload)
            }.onFailure { err ->
                if (_channelSyncState.value !is UiState.Success) {
                    _channelSyncState.value = UiState.Error(
                        err.localizedMessage ?: "Unable to sync @btveverywhere news"
                    )
                }
            }
            _isRefreshing.value = false
        }
    }

    fun selectNewsCategory(category: NewsCategory) {
        _selectedNewsCategory.value = category
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch { localPrefs.updateTheme(mode) }
    }

    fun updateDynamicColor(enabled: Boolean) {
        viewModelScope.launch { localPrefs.updateDynamicColor(enabled) }
    }

    fun updateCompactNews(enabled: Boolean) {
        viewModelScope.launch { localPrefs.updateCompactNews(enabled) }
    }
}
