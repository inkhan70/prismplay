package com.prismplay.player.ui.screens

import android.app.Activity
import android.content.Context
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPictureAlt
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import androidx.media3.ui.compose.ContentFrame
import com.prismplay.player.R
import com.prismplay.player.data.AspectMode
import com.prismplay.player.data.DecoderStats
import com.prismplay.player.data.MediaItemRecord
import com.prismplay.player.data.MediaKind
import com.prismplay.player.ui.components.FormatBadge
import com.prismplay.player.ui.components.MediaArtworkThumbnail
import com.prismplay.player.ui.formatDuration
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun PlayerScreen(
    player: Player?,
    currentItem: MediaItemRecord?,
    queue: List<MediaItemRecord>,
    currentQueueIndex: Int,
    isPlaying: Boolean,
    isBuffering: Boolean,
    positionMs: Long,
    durationMs: Long,
    playbackSpeed: Float,
    repeatMode: Int,
    shuffleEnabled: Boolean,
    aspectMode: AspectMode,
    decoderStats: DecoderStats,
    playerError: String?,
    seekIncrementSeconds: Int,
    sleepTimerRemainingMs: Long?,
    isInPictureInPicture: Boolean,
    isLandscapeFullscreen: Boolean,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleAspectMode: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onEnterPip: () -> Unit,
    onOpenEqualizerTab: () -> Unit,
    onPickExternalSubtitle: () -> Unit,
    onSelectSleepTimer: (Int?) -> Unit,
    onPlayQueueIndex: (Int) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showTrackSheet by remember { mutableStateOf(false) }
    var showInspectorSheet by remember { mutableStateOf(false) }
    var showSpeedSheet by remember { mutableStateOf(false) }

    var gestureHudText by remember { mutableStateOf<String?>(null) }
    var gestureHudIsBrightness by remember { mutableStateOf(false) }
    var seekBurstLabel by remember { mutableStateOf<String?>(null) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubPositionMs by remember { mutableFloatStateOf(0f) }

    val isAudioOnly = currentItem?.kind == MediaKind.AUDIO && decoderStats.videoMime.isBlank()

    LaunchedEffect(controlsVisible, isPlaying, isAudioOnly, showTrackSheet, showInspectorSheet, showSpeedSheet) {
        if (controlsVisible && isPlaying && !isAudioOnly && !showTrackSheet && !showInspectorSheet && !showSpeedSheet) {
            delay(3500L)
            controlsVisible = false
        }
    }

    LaunchedEffect(seekBurstLabel) {
        if (seekBurstLabel != null) {
            delay(750L)
            seekBurstLabel = null
        }
    }

    LaunchedEffect(gestureHudText) {
        if (gestureHudText != null) {
            delay(900L)
            gestureHudText = null
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF05070B))
    ) {
        val showSideQueue = maxWidth >= 780.dp && isAudioOnly && queue.size > 1 && !isInPictureInPicture

        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(if (showSideQueue) 0.64f else 1f)
                    .fillMaxHeight()
                    .pointerInput(isLocked, isAudioOnly, seekIncrementSeconds) {
                        detectTapGestures(
                            onTap = {
                                if (isLocked) {
                                    controlsVisible = !controlsVisible
                                } else if (!isAudioOnly) {
                                    controlsVisible = !controlsVisible
                                }
                            },
                            onDoubleTap = { offset ->
                                if (!isLocked && !isAudioOnly) {
                                    val isRightHalf = offset.x > size.width / 2f
                                    val deltaSec = if (isRightHalf) seekIncrementSeconds else -seekIncrementSeconds
                                    onSeekBy(deltaSec * 1000L)
                                    seekBurstLabel = if (deltaSec > 0) "+${deltaSec}s" else "${deltaSec}s"
                                }
                            }
                        )
                    }
                    .pointerInput(isLocked, isAudioOnly) {
                        if (!isLocked && !isAudioOnly) {
                            detectVerticalDragGestures { change, dragAmount ->
                                change.consume()
                                val isLeft = change.position.x < size.width / 2f
                                val deltaFraction = -dragAmount / size.height.coerceAtLeast(1)
                                if (isLeft) {
                                    val activity = context as? Activity
                                    val lp = activity?.window?.attributes
                                    if (lp != null) {
                                        val currentB = if (lp.screenBrightness < 0f) 0.5f else lp.screenBrightness
                                        val nextB = (currentB + deltaFraction * 1.4f).coerceIn(0.02f, 1.0f)
                                        lp.screenBrightness = nextB
                                        activity.window.attributes = lp
                                        gestureHudIsBrightness = true
                                        gestureHudText = "${(nextB * 100).roundToInt()}%"
                                    }
                                } else {
                                    val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                                    val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                    val step = (deltaFraction * maxVol * 1.6f).roundToInt()
                                    if (step != 0) {
                                        val nextVol = (curVol + step).coerceIn(0, maxVol)
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                                        gestureHudIsBrightness = false
                                        gestureHudText = "${((nextVol.toFloat() / maxVol) * 100).roundToInt()}%"
                                    } else {
                                        gestureHudIsBrightness = false
                                        gestureHudText = "${((curVol.toFloat() / maxVol) * 100).roundToInt()}%"
                                    }
                                }
                            }
                        }
                    }
            ) {
                // Stage: Video ContentFrame OR Audio Studio Stage
                if (isAudioOnly && currentItem != null) {
                    AudioStudioStage(
                        item = currentItem,
                        isPlaying = isPlaying,
                        stats = decoderStats,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val contentScale = when (aspectMode) {
                        AspectMode.FIT -> ContentScale.Fit
                        AspectMode.CROP -> ContentScale.Crop
                        AspectMode.STRETCH -> ContentScale.FillBounds
                    }
                    ContentFrame(
                        player = player,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = contentScale,
                        keepContentOnReset = true
                    )
                }

                // Buffering Spinner
                if (isBuffering && !isInPictureInPicture) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(52.dp)
                            .align(Alignment.Center)
                    )
                }

                // Seek Double-Tap Burst Pill
                seekBurstLabel?.let { burst ->
                    Surface(
                        color = Color.Black.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(bottom = 110.dp)
                    ) {
                        Text(
                            text = burst,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                        )
                    }
                }

                // Gesture Brightness / Volume HUD
                gestureHudText?.let { hudValue ->
                    Surface(
                        color = Color.Black.copy(alpha = 0.75f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .padding(top = 64.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (gestureHudIsBrightness) Icons.Filled.BrightnessHigh else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = hudValue,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }
                }

                // Error Banner
                if (playerError != null && !isInPictureInPicture) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(24.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Playback Error",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Text(
                                text = playerError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            TextButton(onClick = onClearError) {
                                Text("Dismiss")
                            }
                        }
                    }
                }

                // Controls Overlay
                if (!isInPictureInPicture) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = controlsVisible || isAudioOnly,
                        enter = fadeIn(tween(180)),
                        exit = fadeOut(tween(220)),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (isLocked) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .windowInsetsPadding(WindowInsets.safeDrawing)
                                    .padding(16.dp)
                            ) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) {
                                    IconButton(
                                        onClick = { isLocked = false },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Lock,
                                            contentDescription = stringResource(R.string.cd_lock_controls),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        } else {
                            PlayerControlsOverlay(
                                currentItem = currentItem,
                                isAudioOnly = isAudioOnly,
                                isPlaying = isPlaying,
                                positionMs = if (isScrubbing) scrubPositionMs.toLong() else positionMs,
                                durationMs = durationMs,
                                playbackSpeed = playbackSpeed,
                                repeatMode = repeatMode,
                                shuffleEnabled = shuffleEnabled,
                                aspectMode = aspectMode,
                                seekIncrementSeconds = seekIncrementSeconds,
                                isLandscapeFullscreen = isLandscapeFullscreen,
                                onBack = onBack,
                                onTogglePlayPause = onTogglePlayPause,
                                onSeekPreview = { pos ->
                                    isScrubbing = true
                                    scrubPositionMs = pos
                                },
                                onSeekCommit = {
                                    isScrubbing = false
                                    onSeekTo(scrubPositionMs.toLong())
                                },
                                onSeekBy = onSeekBy,
                                onSkipNext = onSkipNext,
                                onSkipPrevious = onSkipPrevious,
                                onCycleRepeat = onCycleRepeat,
                                onToggleShuffle = onToggleShuffle,
                                onCycleAspectMode = onCycleAspectMode,
                                onToggleFullscreen = onToggleFullscreen,
                                onEnterPip = onEnterPip,
                                onLock = { isLocked = true },
                                onOpenTracks = { showTrackSheet = true },
                                onOpenInspector = { showInspectorSheet = true },
                                onOpenSpeed = { showSpeedSheet = true },
                                onOpenEqualizer = onOpenEqualizerTab
                            )
                        }
                    }
                }
            }

            // Side Queue on wide screens in Audio Studio Mode
            if (showSideQueue) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .weight(0.36f)
                        .fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "UP NEXT (${queue.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(10.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            itemsIndexed(queue) { idx, item ->
                                val active = idx == currentQueueIndex
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                    else MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onPlayQueueIndex(idx) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        MediaArtworkThumbnail(item = item, modifier = Modifier.size(40.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${item.containerLabel} · ${formatDuration(item.durationMs)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTrackSheet) {
        TracksAndSubtitlesSheet(
            player = player,
            onPickExternalSubtitle = {
                showTrackSheet = false
                onPickExternalSubtitle()
            },
            onDismiss = { showTrackSheet = false }
        )
    }

    if (showInspectorSheet && currentItem != null) {
        CodecInspectorSheet(
            item = currentItem,
            stats = decoderStats,
            onDismiss = { showInspectorSheet = false }
        )
    }

    if (showSpeedSheet) {
        SpeedAndTimerSheet(
            currentSpeed = playbackSpeed,
            sleepTimerRemainingMs = sleepTimerRemainingMs,
            onSelectSpeed = onSelectSpeed,
            onSelectSleepTimer = onSelectSleepTimer,
            onDismiss = { showSpeedSheet = false }
        )
    }
}

@Composable
private fun AudioStudioStage(
    item: MediaItemRecord,
    isPlaying: Boolean,
    stats: DecoderStats,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "audio_disc")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "disc_rotation"
    )
    val wavePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Box(
        modifier = modifier
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A1020),
                        Color(0xFF06080E),
                        Color(0xFF090B12)
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier.padding(bottom = 96.dp, top = 48.dp, start = 24.dp, end = 24.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(220.dp)
                    .clip(CircleShape)
                    .border(
                        width = 2.dp,
                        brush = Brush.sweepGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.secondary,
                                MaterialTheme.colorScheme.tertiary,
                                MaterialTheme.colorScheme.primary
                            )
                        ),
                        shape = CircleShape
                    )
                    .padding(8.dp)
                    .rotate(if (isPlaying) rotation else 0f),
                contentAlignment = Alignment.Center
            ) {
                MediaArtworkThumbnail(
                    item = item,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }

            // Live Visualizer Bars
            val barColor = MaterialTheme.colorScheme.primary
            val barAccent = MaterialTheme.colorScheme.secondary
            Canvas(
                modifier = Modifier
                    .width(220.dp)
                    .height(38.dp)
            ) {
                val barCount = 24
                val gap = 4.dp.toPx()
                val barWidth = (size.width - gap * (barCount - 1)) / barCount
                for (i in 0 until barCount) {
                    val norm = if (isPlaying) {
                        0.28f + 0.65f * ((sin(wavePhase + i * 0.55f) + 1f) / 2f)
                    } else {
                        0.15f
                    }
                    val barHeight = size.height * norm
                    val top = (size.height - barHeight) / 2f
                    drawRoundRect(
                        color = if (i % 3 == 0) barAccent else barColor,
                        topLeft = Offset(i * (barWidth + gap), top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }
            }

            if (stats.audioMime.isNotBlank()) {
                val info = buildString {
                    append(stats.audioMime.substringAfter('/').uppercase())
                    if (stats.audioSampleRateHz > 0) append(" · ${"%.1f".format(stats.audioSampleRateHz / 1000f)} kHz")
                    if (stats.audioChannels > 0) append(" · ${stats.audioChannels}CH")
                    if (stats.audioBitrateKbps > 0) append(" · ${stats.audioBitrateKbps} kbps")
                }
                FormatBadge(label = info, accent = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun PlayerControlsOverlay(
    currentItem: MediaItemRecord?,
    isAudioOnly: Boolean,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    playbackSpeed: Float,
    repeatMode: Int,
    shuffleEnabled: Boolean,
    aspectMode: AspectMode,
    seekIncrementSeconds: Int,
    isLandscapeFullscreen: Boolean,
    onBack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekPreview: (Float) -> Unit,
    onSeekCommit: () -> Unit,
    onSeekBy: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleAspectMode: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onEnterPip: () -> Unit,
    onLock: () -> Unit,
    onOpenTracks: () -> Unit,
    onOpenInspector: () -> Unit,
    onOpenSpeed: () -> Unit,
    onOpenEqualizer: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(
                if (isAudioOnly) Modifier
                else Modifier.background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.72f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.84f)
                        )
                    )
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        // Top Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("player_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = Color.White
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = currentItem?.title ?: "PrismPlay",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                currentItem?.let {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FormatBadge(label = it.containerLabel)
                        if (it.resolutionLabel.isNotEmpty()) {
                            FormatBadge(label = it.resolutionLabel, accent = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }
            IconButton(
                onClick = onOpenTracks,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("player_tracks_button")
            ) {
                Icon(Icons.Filled.Subtitles, contentDescription = stringResource(R.string.cd_tracks), tint = Color.White)
            }
            IconButton(
                onClick = onOpenInspector,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("player_inspector_button")
            ) {
                Icon(Icons.Filled.Info, contentDescription = stringResource(R.string.cd_codec_info), tint = Color.White)
            }
            if (!isAudioOnly) {
                IconButton(
                    onClick = onEnterPip,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.PictureInPictureAlt, contentDescription = stringResource(R.string.cd_pip), tint = Color.White)
                }
                IconButton(
                    onClick = onLock,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.LockOpen, contentDescription = stringResource(R.string.cd_lock_controls), tint = Color.White)
                }
            }
        }

        // Center Transport Controls (for Video; Audio places them cleanly in bottom section too)
        if (!isAudioOnly) {
            Row(
                modifier = Modifier.align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onSkipPrevious,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.SkipPrevious, contentDescription = stringResource(R.string.cd_previous_track), tint = Color.White, modifier = Modifier.size(32.dp))
                }
                IconButton(
                    onClick = { onSeekBy(-seekIncrementSeconds * 1000L) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.Replay10, contentDescription = stringResource(R.string.cd_seek_back), tint = Color.White, modifier = Modifier.size(34.dp))
                }
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                        .clickable(onClick = onTogglePlayPause)
                        .testTag("player_play_pause_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(38.dp)
                    )
                }
                IconButton(
                    onClick = { onSeekBy(seekIncrementSeconds * 1000L) },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.Forward10, contentDescription = stringResource(R.string.cd_seek_forward), tint = Color.White, modifier = Modifier.size(34.dp))
                }
                IconButton(
                    onClick = onSkipNext,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(Icons.Filled.SkipNext, contentDescription = stringResource(R.string.cd_next_track), tint = Color.White, modifier = Modifier.size(32.dp))
                }
            }
        }

        // Bottom Controls & Scrubber
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (isAudioOnly) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onToggleShuffle, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(
                            imageVector = Icons.Filled.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (shuffleEnabled) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.7f)
                        )
                    }
                    IconButton(onClick = onSkipPrevious, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Filled.SkipPrevious, contentDescription = stringResource(R.string.cd_previous_track), tint = Color.White, modifier = Modifier.size(32.dp))
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable(onClick = onTogglePlayPause)
                            .testTag("player_play_pause_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = stringResource(R.string.cd_play_pause),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    IconButton(onClick = onSkipNext, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Filled.SkipNext, contentDescription = stringResource(R.string.cd_next_track), tint = Color.White, modifier = Modifier.size(32.dp))
                    }
                    IconButton(onClick = onCycleRepeat, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(
                            imageVector = if (repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                            contentDescription = "Repeat",
                            tint = if (repeatMode != Player.REPEAT_MODE_OFF) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.7f)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatDuration(positionMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )
                Slider(
                    value = if (durationMs > 0L) positionMs.toFloat().coerceIn(0f, durationMs.toFloat()) else 0f,
                    onValueChange = onSeekPreview,
                    onValueChangeFinished = onSeekCommit,
                    valueRange = 0f..(durationMs.takeIf { it > 0L }?.toFloat() ?: 1f),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = Color.White.copy(alpha = 0.28f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                        .testTag("player_seek_slider")
                )
                Text(
                    text = if (durationMs > 0L) formatDuration(durationMs) else "LIVE",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White
                )
            }

            // Secondary bottom bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = onOpenSpeed,
                        modifier = Modifier.testTag("player_speed_button")
                    ) {
                        Icon(Icons.Filled.Speed, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("${"%.2f".format(playbackSpeed).trimEnd('0').trimEnd('.')}x", color = Color.White)
                    }
                    TextButton(onClick = onOpenEqualizer) {
                        Icon(Icons.Filled.Equalizer, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("EQ", color = Color.White)
                    }
                }

                if (!isAudioOnly) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = onCycleAspectMode) {
                            Icon(Icons.Filled.AspectRatio, contentDescription = stringResource(R.string.cd_aspect_ratio), tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(aspectMode.label, color = Color.White)
                        }
                        IconButton(
                            onClick = onToggleFullscreen,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = if (isLandscapeFullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                                contentDescription = stringResource(R.string.cd_fullscreen),
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}
