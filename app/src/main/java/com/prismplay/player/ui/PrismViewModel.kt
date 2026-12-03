package com.prismplay.player.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.prismplay.player.PrismPlayApplication
import com.prismplay.player.data.AspectMode
import com.prismplay.player.data.EqualizerState
import com.prismplay.player.data.LibraryFilter
import com.prismplay.player.data.LibrarySort
import com.prismplay.player.data.MediaItemRecord
import com.prismplay.player.data.MediaKind
import com.prismplay.player.data.PlayerPreferences
import com.prismplay.player.data.PlaylistRecord
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
    val allItems: List<MediaItemRecord> = emptyList(),
    val filteredItems: List<MediaItemRecord> = emptyList(),
    val continuePlayingItem: MediaItemRecord? = null,
    val searchQuery: String = "",
    val selectedFilter: LibraryFilter = LibraryFilter.ALL,
    val selectedSort: LibrarySort = LibrarySort.RECENT_ADDED,
    val videoCount: Int = 0,
    val audioCount: Int = 0,
    val streamCount: Int = 0,
    val isImporting: Boolean = false
)

class PrismViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as PrismPlayApplication
    val repository = app.mediaRepository
    val playbackManager = app.playbackManager
    val equalizerEngine = app.equalizerEngine

    private val _searchQuery = MutableStateFlow("")
    private val _selectedFilter = MutableStateFlow(LibraryFilter.ALL)
    private val _selectedSort = MutableStateFlow(LibrarySort.RECENT_ADDED)
    private val _isImporting = MutableStateFlow(false)
    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    val libraryState: StateFlow<LibraryUiState> = combine(
        repository.allMedia,
        _searchQuery,
        _selectedFilter,
        _selectedSort,
        _isImporting
    ) { items, query, filter, sort, importing ->
        val filtered = items
            .filter { item ->
                when (filter) {
                    LibraryFilter.ALL -> true
                    LibraryFilter.VIDEO -> item.kind == MediaKind.VIDEO
                    LibraryFilter.AUDIO -> item.kind == MediaKind.AUDIO
                    LibraryFilter.STREAM -> item.kind == MediaKind.STREAM
                }
            }
            .filter { item ->
                if (query.isBlank()) true
                else {
                    item.title.contains(query, ignoreCase = true) ||
                        item.artistOrSubtitle.contains(query, ignoreCase = true) ||
                        item.containerLabel.contains(query, ignoreCase = true)
                }
            }
            .let { list ->
                when (sort) {
                    LibrarySort.RECENT_ADDED -> list.sortedByDescending { it.addedAtMs }
                    LibrarySort.LAST_PLAYED -> list.sortedByDescending { it.lastPlayedAtMs }
                    LibrarySort.TITLE_ASC -> list.sortedBy { it.title.lowercase() }
                    LibrarySort.DURATION_DESC -> list.sortedByDescending { it.durationMs }
                }
            }

        val continueItem = items
            .filter { it.kind != MediaKind.STREAM && it.lastPositionMs > 2000L && it.lastPlayedAtMs > 0L }
            .maxByOrNull { it.lastPlayedAtMs }

        LibraryUiState(
            allItems = items,
            filteredItems = filtered,
            continuePlayingItem = continueItem,
            searchQuery = query,
            selectedFilter = filter,
            selectedSort = sort,
            videoCount = items.count { it.kind == MediaKind.VIDEO },
            audioCount = items.count { it.kind == MediaKind.AUDIO },
            streamCount = items.count { it.kind == MediaKind.STREAM },
            isImporting = importing
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = LibraryUiState()
    )

    val playlists: StateFlow<List<PlaylistRecord>> = repository.allPlaylists
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val preferences: StateFlow<PlayerPreferences> = repository.preferencesDataStore.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = PlayerPreferences()
        )

    val equalizerState: StateFlow<EqualizerState> = equalizerEngine.state

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setFilter(filter: LibraryFilter) {
        _selectedFilter.value = filter
    }

    fun setSort(sort: LibrarySort) {
        _selectedSort.value = sort
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun importLocalUris(uris: List<Uri>, autoPlayFirst: Boolean = false) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _isImporting.value = true
            val imported = mutableListOf<MediaItemRecord>()
            for (uri in uris) {
                runCatching { repository.importLocalUri(uri) }
                    .onSuccess { imported.add(it) }
            }
            _isImporting.value = false
            if (imported.isNotEmpty()) {
                _statusMessage.value = if (imported.size == 1) {
                    "Added ${imported.first().title}"
                } else {
                    "Added ${imported.size} media files"
                }
                if (autoPlayFirst) {
                    playbackManager.playItem(imported.first(), imported)
                }
            }
        }
    }

    fun addAndPlayStream(url: String, title: String?, playImmediately: Boolean = true) {
        val clean = url.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            val record = repository.importNetworkStream(clean, title)
            _statusMessage.value = "Added stream ${record.title}"
            if (playImmediately) {
                playbackManager.playItem(record, listOf(record))
            }
        }
    }

    fun openExternalUri(uri: Uri) {
        viewModelScope.launch {
            val scheme = uri.scheme?.lowercase().orEmpty()
            val record = if (scheme in setOf("http", "https", "rtsp", "rtmp")) {
                repository.importNetworkStream(uri.toString(), null)
            } else {
                repository.importLocalUri(uri)
            }
            playbackManager.playItem(record, listOf(record))
        }
    }

    fun playMedia(item: MediaItemRecord, contextList: List<MediaItemRecord> = libraryState.value.filteredItems) {
        val queueList = if (contextList.any { it.uriString == item.uriString }) contextList else listOf(item)
        playbackManager.playItem(item, queueList)
    }

    fun playAllFiltered(shuffle: Boolean = false) {
        val list = libraryState.value.filteredItems
        if (list.isEmpty()) return
        val ordered = if (shuffle) list.shuffled() else list
        playbackManager.playItem(ordered.first(), ordered)
    }

    fun enqueueNext(item: MediaItemRecord) {
        playbackManager.enqueueItem(item)
        _statusMessage.value = "Added to queue: ${item.title}"
    }

    fun toggleFavorite(item: MediaItemRecord) {
        viewModelScope.launch {
            repository.toggleFavorite(item)
        }
    }

    fun removeMedia(item: MediaItemRecord) {
        viewModelScope.launch {
            repository.deleteMedia(item.id)
            _statusMessage.value = "Removed ${item.title}"
        }
    }

    fun createPlaylist(name: String, initialMedia: MediaItemRecord? = null) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val id = repository.createPlaylist(name)
            if (initialMedia != null) {
                repository.addMediaToPlaylist(id, initialMedia.id)
                _statusMessage.value = "Created \"$name\" and added ${initialMedia.title}"
            } else {
                _statusMessage.value = "Created playlist \"$name\""
            }
        }
    }

    fun addMediaToPlaylist(playlistId: Long, media: MediaItemRecord, playlistName: String) {
        viewModelScope.launch {
            repository.addMediaToPlaylist(playlistId, media.id)
            _statusMessage.value = "Added to $playlistName"
        }
    }

    fun removeMediaFromPlaylist(playlistId: Long, mediaId: Long) {
        viewModelScope.launch {
            repository.removeMediaFromPlaylist(playlistId, mediaId)
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            repository.deletePlaylist(playlistId)
        }
    }

    fun playPlaylist(playlist: PlaylistRecord, shuffle: Boolean = false) {
        if (playlist.items.isEmpty()) return
        val list = if (shuffle) playlist.items.shuffled() else playlist.items
        playbackManager.playItem(list.first(), list)
    }

    // Equalizer & DSP persistence
    fun setEqEnabled(enabled: Boolean) {
        equalizerEngine.setEnabled(enabled)
        persistEqState()
    }

    fun selectEqPreset(index: Int) {
        equalizerEngine.selectPreset(index)
        persistEqState()
    }

    fun setEqBandLevel(bandIndex: Int, levelMb: Int) {
        equalizerEngine.setBandLevel(bandIndex, levelMb)
        persistEqState()
    }

    fun setBassBoost(strength: Int) {
        equalizerEngine.setBassBoost(strength)
        persistEqState()
    }

    fun setLoudnessGain(gainMb: Int) {
        equalizerEngine.setLoudnessGain(gainMb)
        persistEqState()
    }

    private fun persistEqState() {
        val state = equalizerEngine.state.value
        viewModelScope.launch {
            repository.preferencesDataStore.setEqualizerSettings(
                enabled = state.isEnabled,
                presetIndex = state.selectedPresetIndex,
                bassBoostStrength = state.bassBoostStrength,
                loudnessGainMb = state.loudnessGainMb
            )
        }
    }

    fun setDarkTheme(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesDataStore.setDarkTheme(enabled) }
    }

    fun setResumePlayback(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesDataStore.setResumePlayback(enabled) }
    }

    fun setBackgroundAudio(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesDataStore.setBackgroundAudio(enabled) }
    }

    fun setSeekIncrement(seconds: Int) {
        viewModelScope.launch { repository.preferencesDataStore.setSeekIncrementSeconds(seconds) }
    }

    fun setDefaultSpeed(speed: Float) {
        playbackManager.setSpeed(speed)
        viewModelScope.launch { repository.preferencesDataStore.setDefaultSpeed(speed) }
    }

    fun cycleAspectMode(): AspectMode {
        playbackManager.cycleAspectMode()
        return playbackManager.aspectMode.value
    }
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSeconds = ms / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}
