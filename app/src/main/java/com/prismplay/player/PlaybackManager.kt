package com.prismplay.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.prismplay.player.data.AspectMode
import com.prismplay.player.data.DecoderStats
import com.prismplay.player.data.MediaItemRecord
import com.prismplay.player.data.MediaKind
import com.prismplay.player.data.MediaRepository
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

class PlaybackManager(
    private val context: Context,
    private val repository: MediaRepository,
    val equalizerEngine: EqualizerEngine
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controllerFuture: ListenableFuture<MediaController>? = null

    private val _player = MutableStateFlow<Player?>(null)
    val player: StateFlow<Player?> = _player.asStateFlow()

    private val _currentRecord = MutableStateFlow<MediaItemRecord?>(null)
    val currentRecord: StateFlow<MediaItemRecord?> = _currentRecord.asStateFlow()

    private val _queue = MutableStateFlow<List<MediaItemRecord>>(emptyList())
    val queue: StateFlow<List<MediaItemRecord>> = _queue.asStateFlow()

    private val _currentQueueIndex = MutableStateFlow(0)
    val currentQueueIndex: StateFlow<Int> = _currentQueueIndex.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _bufferedPositionMs = MutableStateFlow(0L)
    val bufferedPositionMs: StateFlow<Long> = _bufferedPositionMs.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val repeatMode: StateFlow<Int> = _repeatMode.asStateFlow()

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    private val _aspectMode = MutableStateFlow(AspectMode.FIT)
    val aspectMode: StateFlow<AspectMode> = _aspectMode.asStateFlow()

    private val _decoderStats = MutableStateFlow(DecoderStats())
    val decoderStats: StateFlow<DecoderStats> = _decoderStats.asStateFlow()

    private val _playerError = MutableStateFlow<String?>(null)
    val playerError: StateFlow<String?> = _playerError.asStateFlow()

    private val _sleepTimerRemainingMs = MutableStateFlow<Long?>(null)
    val sleepTimerRemainingMs: StateFlow<Long?> = _sleepTimerRemainingMs.asStateFlow()

    private var positionTickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var lastSavedAtMs: Long = 0L
    private var hasStartedSession: Boolean = false

    init {
        scope.launch {
            val prefs = repository.preferencesDataStore.preferencesFlow.first()
            equalizerEngine.applyInitialPreferences(
                enabled = prefs.eqEnabled,
                presetIndex = prefs.eqPresetIndex,
                bassStrength = prefs.bassBoostStrength,
                loudnessGainMb = prefs.loudnessGainMb
            )
            _playbackSpeed.value = prefs.defaultSpeed
        }
    }

    fun reconnectIfActive() {
        if (hasStartedSession || _currentRecord.value != null) {
            connect()
        }
    }

    fun connect() {
        hasStartedSession = true
        if (controllerFuture != null) return
        val sessionToken = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener({
            val controller = runCatching { future.get() }.getOrNull() ?: return@addListener
            _player.value = controller
            attachPlayerListener(controller)
            syncStateFromPlayer(controller)
            startPositionTicker()
        }, ContextCompat.getMainExecutor(context))
    }

    fun disconnect() {
        saveCurrentPositionNow()
        positionTickerJob?.cancel()
        controllerFuture?.let {
            MediaController.releaseFuture(it)
            controllerFuture = null
        }
        _player.value = null
    }

    fun playItem(item: MediaItemRecord, playlistContext: List<MediaItemRecord> = listOf(item)) {
        val list = if (playlistContext.isEmpty()) listOf(item) else playlistContext
        val startIdx = list.indexOfFirst { it.uriString == item.uriString }.coerceAtLeast(0)
        _queue.value = list
        _currentQueueIndex.value = startIdx
        _currentRecord.value = list[startIdx]
        _playerError.value = null

        scope.launch {
            val prefs = repository.preferencesDataStore.preferencesFlow.first()
            val p = ensureControllerOrWait() ?: return@launch
            val mediaItems = list.map { buildMedia3Item(it) }
            val startPos = if (prefs.resumePlayback && item.kind != MediaKind.STREAM && item.lastPositionMs in 2000L until (item.durationMs - 4000L).coerceAtLeast(2000L)) {
                item.lastPositionMs
            } else {
                0L
            }
            p.setMediaItems(mediaItems, startIdx, startPos)
            p.playbackParameters = PlaybackParameters(_playbackSpeed.value)
            p.prepare()
            p.play()
        }
    }

    fun enqueueItem(item: MediaItemRecord) {
        val p = _player.value
        if (p == null || _queue.value.isEmpty()) {
            playItem(item)
            return
        }
        _queue.value = _queue.value + item
        p.addMediaItem(buildMedia3Item(item))
    }

    fun playQueueIndex(index: Int) {
        val p = _player.value ?: return
        if (index in 0 until p.mediaItemCount) {
            p.seekToDefaultPosition(index)
            p.play()
        }
    }

    fun removeFromQueue(index: Int) {
        val p = _player.value ?: return
        val currentList = _queue.value.toMutableList()
        if (index !in currentList.indices) return
        currentList.removeAt(index)
        _queue.value = currentList
        p.removeMediaItem(index)
        if (currentList.isEmpty()) {
            _currentRecord.value = null
        }
    }

    fun togglePlayPause() {
        val p = _player.value ?: return
        if (p.playbackState == Player.STATE_ENDED) {
            p.seekTo(0)
            p.play()
        } else if (p.isPlaying) {
            p.pause()
        } else {
            p.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val p = _player.value ?: return
        p.seekTo(positionMs.coerceAtLeast(0L))
        _positionMs.value = p.currentPosition.coerceAtLeast(0L)
    }

    fun seekBy(deltaMs: Long) {
        val p = _player.value ?: return
        val dur = p.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
        val target = (p.currentPosition + deltaMs).coerceIn(0L, dur)
        p.seekTo(target)
        _positionMs.value = target
    }

    fun skipNext() {
        val p = _player.value ?: return
        if (p.hasNextMediaItem()) p.seekToNextMediaItem()
    }

    fun skipPrevious() {
        val p = _player.value ?: return
        if (p.currentPosition > 4000L) {
            p.seekTo(0L)
        } else if (p.hasPreviousMediaItem()) {
            p.seekToPreviousMediaItem()
        } else {
            p.seekTo(0L)
        }
    }

    fun setSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 2.5f)
        _playbackSpeed.value = clamped
        _player.value?.playbackParameters = PlaybackParameters(clamped)
    }

    fun cycleRepeatMode() {
        val p = _player.value ?: return
        val next = when (p.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        p.repeatMode = next
        _repeatMode.value = next
    }

    fun toggleShuffle() {
        val p = _player.value ?: return
        val next = !p.shuffleModeEnabled
        p.shuffleModeEnabled = next
        _shuffleEnabled.value = next
    }

    fun cycleAspectMode() {
        val values = AspectMode.entries
        val next = values[(_aspectMode.value.ordinal + 1) % values.size]
        _aspectMode.value = next
    }

    fun setAspectMode(mode: AspectMode) {
        _aspectMode.value = mode
    }

    fun attachExternalSubtitle(subtitleUri: Uri) {
        val current = _currentRecord.value ?: return
        val p = _player.value ?: return
        val pos = p.currentPosition
        val wasPlaying = p.isPlaying
        scope.launch {
            repository.attachSubtitle(current.uriString, subtitleUri)
            val updated = current.copy(subtitleUriString = subtitleUri.toString())
            _currentRecord.value = updated
            val idx = _queue.value.indexOfFirst { it.uriString == current.uriString }
            if (idx >= 0) {
                val mutable = _queue.value.toMutableList()
                mutable[idx] = updated
                _queue.value = mutable
                p.replaceMediaItem(idx, buildMedia3Item(updated))
                p.seekTo(idx, pos)
                p.prepare()
                if (wasPlaying) p.play()
            }
        }
    }

    fun setSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (minutes == null || minutes <= 0) {
            _sleepTimerRemainingMs.value = null
            return
        }
        val endTime = System.currentTimeMillis() + minutes * 60_000L
        sleepTimerJob = scope.launch {
            while (isActive) {
                val remaining = endTime - System.currentTimeMillis()
                if (remaining <= 0L) {
                    _sleepTimerRemainingMs.value = null
                    _player.value?.pause()
                    break
                }
                _sleepTimerRemainingMs.value = remaining
                delay(1000L)
            }
        }
    }

    fun clearError() {
        _playerError.value = null
    }

    fun pauseIfVideoForBackground(backgroundAudioEnabled: Boolean) {
        val current = _currentRecord.value ?: return
        if (!backgroundAudioEnabled && current.kind == MediaKind.VIDEO) {
            _player.value?.pause()
        }
        saveCurrentPositionNow()
    }

    private suspend fun ensureControllerOrWait(): Player? {
        _player.value?.let { return it }
        connect()
        repeat(30) {
            _player.value?.let { return it }
            delay(100L)
        }
        return _player.value
    }

    private fun attachPlayerListener(p: Player) {
        p.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _isPlaying.value = isPlaying
                if (!isPlaying) saveCurrentPositionNow()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                _isBuffering.value = playbackState == Player.STATE_BUFFERING
                _durationMs.value = p.duration.coerceAtLeast(0L)
                if (playbackState == Player.STATE_ENDED) {
                    saveCurrentPositionNow(forceZeroIfEnded = true)
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                saveCurrentPositionNow()
                val idx = p.currentMediaItemIndex
                _currentQueueIndex.value = idx
                val queueList = _queue.value
                if (idx in queueList.indices) {
                    _currentRecord.value = queueList[idx]
                } else if (mediaItem != null) {
                    val uri = mediaItem.localConfiguration?.uri?.toString()
                    if (uri != null) {
                        scope.launch {
                            _currentRecord.value = repository.getByUri(uri)
                        }
                    }
                }
                _playerError.value = null
                _durationMs.value = p.duration.coerceAtLeast(0L)
                _positionMs.value = p.currentPosition.coerceAtLeast(0L)
            }

            override fun onTracksChanged(tracks: Tracks) {
                extractDecoderStats(tracks)
            }

            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    _decoderStats.value = _decoderStats.value.copy(
                        videoResolution = "${videoSize.width}×${videoSize.height}"
                    )
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                _playerError.value = error.localizedMessage ?: "Unable to play this media format (${error.errorCodeName})."
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                _repeatMode.value = repeatMode
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                _shuffleEnabled.value = shuffleModeEnabled
            }
        })
    }

    private fun syncStateFromPlayer(p: Player) {
        _isPlaying.value = p.isPlaying
        _isBuffering.value = p.playbackState == Player.STATE_BUFFERING
        _durationMs.value = p.duration.coerceAtLeast(0L)
        _positionMs.value = p.currentPosition.coerceAtLeast(0L)
        _bufferedPositionMs.value = p.bufferedPosition.coerceAtLeast(0L)
        _repeatMode.value = p.repeatMode
        _shuffleEnabled.value = p.shuffleModeEnabled
        _playbackSpeed.value = p.playbackParameters.speed
        extractDecoderStats(p.currentTracks)
    }

    private fun startPositionTicker() {
        positionTickerJob?.cancel()
        positionTickerJob = scope.launch {
            while (isActive) {
                val p = _player.value
                if (p != null) {
                    _positionMs.value = p.currentPosition.coerceAtLeast(0L)
                    _durationMs.value = p.duration.coerceAtLeast(0L)
                    _bufferedPositionMs.value = p.bufferedPosition.coerceAtLeast(0L)
                    val now = System.currentTimeMillis()
                    if (p.isPlaying && now - lastSavedAtMs > 5000L) {
                        lastSavedAtMs = now
                        saveCurrentPositionNow()
                    }
                }
                delay(250L)
            }
        }
    }

    private fun saveCurrentPositionNow(forceZeroIfEnded: Boolean = false) {
        val p = _player.value ?: return
        val record = _currentRecord.value ?: return
        if (record.kind == MediaKind.STREAM) return
        val pos = if (forceZeroIfEnded) 0L else p.currentPosition.coerceAtLeast(0L)
        val dur = p.duration.coerceAtLeast(record.durationMs)
        scope.launch {
            repository.savePlaybackProgress(record.uriString, pos, dur)
            _currentRecord.value = record.copy(lastPositionMs = pos, durationMs = dur)
        }
    }

    private fun extractDecoderStats(tracks: Tracks) {
        var videoMime = ""
        var videoRes = ""
        var fps = 0f
        var videoBitrate = 0
        var audioMime = ""
        var sampleRate = 0
        var channels = 0
        var audioBitrate = 0

        for (group in tracks.groups) {
            if (!group.isSelected) continue
            for (i in 0 until group.length) {
                if (!group.isTrackSelected(i)) continue
                val fmt = group.getTrackFormat(i)
                when (group.type) {
                    C.TRACK_TYPE_VIDEO -> {
                        videoMime = fmt.sampleMimeType.orEmpty()
                        if (fmt.width > 0 && fmt.height > 0) {
                            videoRes = "${fmt.width}×${fmt.height}"
                        }
                        if (fmt.frameRate > 0f) fps = fmt.frameRate
                        if (fmt.bitrate > 0) videoBitrate = fmt.bitrate / 1000
                    }
                    C.TRACK_TYPE_AUDIO -> {
                        audioMime = fmt.sampleMimeType.orEmpty()
                        if (fmt.sampleRate > 0) sampleRate = fmt.sampleRate
                        if (fmt.channelCount > 0) channels = fmt.channelCount
                        if (fmt.bitrate > 0) audioBitrate = fmt.bitrate / 1000
                    }
                }
            }
        }
        _decoderStats.value = DecoderStats(
            videoMime = videoMime,
            videoResolution = videoRes,
            frameRate = fps,
            videoBitrateKbps = videoBitrate,
            audioMime = audioMime,
            audioSampleRateHz = sampleRate,
            audioChannels = channels,
            audioBitrateKbps = audioBitrate
        )
    }

    private fun buildMedia3Item(record: MediaItemRecord): MediaItem {
        val artworkUri = record.thumbnailPath?.let { path ->
            val file = File(path)
            if (file.exists()) Uri.fromFile(file) else null
        }

        val metadata = MediaMetadata.Builder()
            .setTitle(record.title)
            .setArtist(record.artistOrSubtitle)
            .apply {
                if (artworkUri != null) setArtworkUri(artworkUri)
            }
            .build()

        val builder = MediaItem.Builder()
            .setMediaId(record.uriString)
            .setUri(Uri.parse(record.uriString))
            .setMediaMetadata(metadata)

        if (record.mimeType.isNotBlank() && record.kind == MediaKind.STREAM) {
            builder.setMimeType(record.mimeType)
        }

        record.subtitleUriString?.let { subUriStr ->
            val subUri = Uri.parse(subUriStr)
            val subMime = inferSubtitleMime(subUriStr)
            val subConfig = MediaItem.SubtitleConfiguration.Builder(subUri)
                .setMimeType(subMime)
                .setLanguage("und")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            builder.setSubtitleConfigurations(listOf(subConfig))
        }

        return builder.build()
    }

    private fun inferSubtitleMime(uriStr: String): String {
        val lower = uriStr.lowercase()
        return when {
            lower.endsWith(".vtt") -> MimeTypes.TEXT_VTT
            lower.endsWith(".ass") || lower.endsWith(".ssa") -> MimeTypes.TEXT_SSA
            lower.endsWith(".ttml") || lower.endsWith(".xml") -> MimeTypes.APPLICATION_TTML
            else -> MimeTypes.APPLICATION_SUBRIP
        }
    }
}
