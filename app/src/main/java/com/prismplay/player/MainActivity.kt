package com.prismplay.player

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.prismplay.player.data.MediaItemRecord
import com.prismplay.player.data.MediaKind
import com.prismplay.player.ui.PrismViewModel
import com.prismplay.player.ui.components.AddStreamDialog
import com.prismplay.player.ui.components.AddToPlaylistSheet
import com.prismplay.player.ui.components.MiniPlayerBar
import com.prismplay.player.ui.screens.LibraryScreen
import com.prismplay.player.ui.screens.PlayerScreen
import com.prismplay.player.ui.screens.PlaylistsScreen
import com.prismplay.player.ui.screens.StudioScreen
import com.prismplay.player.ui.theme.PrismPlayTheme
import kotlinx.serialization.Serializable

@Serializable object LibraryRoute
@Serializable object PlaylistsRoute
@Serializable object StudioRoute
@Serializable object PlayerRoute

class MainActivity : ComponentActivity() {
    private val viewModel: PrismViewModel by viewModels()
    private var isInPipState by mutableStateOf(false)
    private var pendingExternalIntentUri by mutableStateOf<android.net.Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val preferences by viewModel.preferences.collectAsStateWithLifecycle()
            PrismPlayTheme(
                darkTheme = preferences.darkTheme,
                dynamicColor = preferences.dynamicColor
            ) {
                PrismPlayRootApp(
                    viewModel = viewModel,
                    isInPip = isInPipState,
                    externalUriToOpen = pendingExternalIntentUri,
                    onExternalUriConsumed = { pendingExternalIntentUri = null },
                    onEnterPip = { tryEnterPip() },
                    onToggleLandscapeFullscreen = { enterLandscape ->
                        requestedOrientation = if (enterLandscape) {
                            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        } else {
                            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                        }
                    },
                    onUpdateImmersiveBars = { immersive ->
                        updateSystemBars(immersive)
                    }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        (application as PrismPlayApplication).playbackManager.reconnectIfActive()
    }

    override fun onStop() {
        super.onStop()
        val app = application as PrismPlayApplication
        val bgEnabled = viewModel.preferences.value.backgroundAudioEnabled
        if (!isChangingConfigurations) {
            app.playbackManager.pauseIfVideoForBackground(bgEnabled)
        }
    }

    override fun onDestroy() {
        if (!isChangingConfigurations) {
            (application as PrismPlayApplication).playbackManager.disconnect()
        }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipState = isInPictureInPictureMode
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->
                pendingExternalIntentUri = uri
            }
        }
    }

    private fun tryEnterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(Rational(16, 9))
                .build()
            enterPictureInPictureMode(params)
        }
    }

    private fun updateSystemBars(immersive: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (immersive) {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}

@Composable
private fun PrismPlayRootApp(
    viewModel: PrismViewModel,
    isInPip: Boolean,
    externalUriToOpen: android.net.Uri?,
    onExternalUriConsumed: () -> Unit,
    onEnterPip: () -> Unit,
    onToggleLandscapeFullscreen: (Boolean) -> Unit,
    onUpdateImmersiveBars: (Boolean) -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination
    val isOnPlayerRoute = currentDest?.hasRoute<PlayerRoute>() == true

    val libraryState by viewModel.libraryState.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val equalizerState by viewModel.equalizerState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val playback = viewModel.playbackManager
    val player by playback.player.collectAsStateWithLifecycle()
    val currentItem by playback.currentRecord.collectAsStateWithLifecycle()
    val queue by playback.queue.collectAsStateWithLifecycle()
    val currentQueueIndex by playback.currentQueueIndex.collectAsStateWithLifecycle()
    val isPlaying by playback.isPlaying.collectAsStateWithLifecycle()
    val isBuffering by playback.isBuffering.collectAsStateWithLifecycle()
    val positionMs by playback.positionMs.collectAsStateWithLifecycle()
    val durationMs by playback.durationMs.collectAsStateWithLifecycle()
    val playbackSpeed by playback.playbackSpeed.collectAsStateWithLifecycle()
    val repeatMode by playback.repeatMode.collectAsStateWithLifecycle()
    val shuffleEnabled by playback.shuffleEnabled.collectAsStateWithLifecycle()
    val aspectMode by playback.aspectMode.collectAsStateWithLifecycle()
    val decoderStats by playback.decoderStats.collectAsStateWithLifecycle()
    val playerError by playback.playerError.collectAsStateWithLifecycle()
    val sleepTimerRemainingMs by playback.sleepTimerRemainingMs.collectAsStateWithLifecycle()

    var showStreamDialog by remember { mutableStateOf(false) }
    var playlistTargetMedia by remember { mutableStateOf<MediaItemRecord?>(null) }
    var isLandscapeFullscreen by remember { mutableStateOf(false) }
    var askedNotificationPermission by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val context = androidx.compose.ui.platform.LocalContext.current

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { /* Graceful handling whether granted or denied */ }
    )

    val openDocumentsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris ->
            if (uris.isNotEmpty()) {
                viewModel.importLocalUris(uris, autoPlayFirst = false)
            }
        }
    )

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(),
        onResult = { uris ->
            if (uris.isNotEmpty()) {
                viewModel.importLocalUris(uris, autoPlayFirst = false)
            }
        }
    )

    val subtitlePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri ->
            uri?.let { playback.attachExternalSubtitle(it) }
        }
    )

    // Handle external ACTION_VIEW URI
    LaunchedEffect(externalUriToOpen) {
        if (externalUriToOpen != null) {
            viewModel.openExternalUri(externalUriToOpen)
            onExternalUriConsumed()
            if (!isOnPlayerRoute) {
                navController.navigate(PlayerRoute) { launchSingleTop = true }
            }
        }
    }

    // Request POST_NOTIFICATIONS politely once playback begins on Android 13+
    LaunchedEffect(isPlaying) {
        if (isPlaying && !askedNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            askedNotificationPermission = true
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Immersive system bars for video playback
    LaunchedEffect(isOnPlayerRoute, currentItem?.kind) {
        val isVideoPlayer = isOnPlayerRoute && currentItem?.kind != MediaKind.AUDIO
        onUpdateImmersiveBars(isVideoPlayer)
        if (!isOnPlayerRoute && isLandscapeFullscreen) {
            isLandscapeFullscreen = false
            onToggleLandscapeFullscreen(false)
        }
    }

    DisposableEffect(Unit) {
        onDispose { onUpdateImmersiveBars(false) }
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val openPlayerScreen: () -> Unit = {
        if (!isOnPlayerRoute) {
            navController.navigate(PlayerRoute) { launchSingleTop = true }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 680.dp && !isOnPlayerRoute

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!isOnPlayerRoute && !useNavRail) {
                    Column(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                        currentItem?.let { activeItem ->
                            MiniPlayerBar(
                                currentItem = activeItem,
                                isPlaying = isPlaying,
                                positionMs = positionMs,
                                durationMs = durationMs,
                                onTogglePlayPause = { playback.togglePlayPause() },
                                onNext = { playback.skipNext() },
                                onClick = openPlayerScreen
                            )
                        }
                        NavigationBar {
                            NavigationBarItem(
                                selected = currentDest?.hasRoute<LibraryRoute>() == true,
                                onClick = {
                                    navController.navigate(LibraryRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (currentDest?.hasRoute<LibraryRoute>() == true) Icons.Filled.VideoLibrary else Icons.Outlined.VideoLibrary,
                                        contentDescription = null
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_library)) },
                                modifier = Modifier.testTag("nav_library")
                            )
                            NavigationBarItem(
                                selected = currentDest?.hasRoute<PlaylistsRoute>() == true,
                                onClick = {
                                    navController.navigate(PlaylistsRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (currentDest?.hasRoute<PlaylistsRoute>() == true) Icons.AutoMirrored.Filled.QueueMusic else Icons.AutoMirrored.Outlined.QueueMusic,
                                        contentDescription = null
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_playlists)) },
                                modifier = Modifier.testTag("nav_playlists")
                            )
                            NavigationBarItem(
                                selected = currentDest?.hasRoute<StudioRoute>() == true,
                                onClick = {
                                    navController.navigate(StudioRoute) {
                                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (currentDest?.hasRoute<StudioRoute>() == true) Icons.Filled.Equalizer else Icons.Outlined.Equalizer,
                                        contentDescription = null
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_studio)) },
                                modifier = Modifier.testTag("nav_studio")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavRail) {
                    NavigationRail(
                        modifier = Modifier.padding(top = innerPadding.calculateTopPadding())
                    ) {
                        NavigationRailItem(
                            selected = currentDest?.hasRoute<LibraryRoute>() == true,
                            onClick = {
                                navController.navigate(LibraryRoute) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(Icons.Filled.VideoLibrary, contentDescription = null) },
                            label = { Text(stringResource(R.string.tab_library)) }
                        )
                        NavigationRailItem(
                            selected = currentDest?.hasRoute<PlaylistsRoute>() == true,
                            onClick = {
                                navController.navigate(PlaylistsRoute) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
                            label = { Text(stringResource(R.string.tab_playlists)) }
                        )
                        NavigationRailItem(
                            selected = currentDest?.hasRoute<StudioRoute>() == true,
                            onClick = {
                                navController.navigate(StudioRoute) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(Icons.Filled.Equalizer, contentDescription = null) },
                            label = { Text(stringResource(R.string.tab_studio)) }
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (isOnPlayerRoute) Modifier
                                else Modifier.padding(innerPadding)
                            )
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = LibraryRoute,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable<LibraryRoute> {
                                LibraryScreen(
                                    uiState = libraryState,
                                    onSearchChange = viewModel::setSearchQuery,
                                    onFilterChange = viewModel::setFilter,
                                    onSortChange = viewModel::setSort,
                                    onPickDocuments = {
                                        openDocumentsLauncher.launch(
                                            arrayOf("video/*", "audio/*", "application/octet-stream")
                                        )
                                    },
                                    onPickVideoGallery = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                        )
                                    },
                                    onOpenStreamDialog = { showStreamDialog = true },
                                    onPlayItem = { item ->
                                        viewModel.playMedia(item)
                                        openPlayerScreen()
                                    },
                                    onPlayAll = { shuffle ->
                                        viewModel.playAllFiltered(shuffle)
                                        openPlayerScreen()
                                    },
                                    onEnqueueNext = viewModel::enqueueNext,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    onAddToPlaylist = { playlistTargetMedia = it },
                                    onDeleteMedia = viewModel::removeMedia
                                )
                            }

                            composable<PlaylistsRoute> {
                                PlaylistsScreen(
                                    queue = queue,
                                    currentQueueIndex = currentQueueIndex,
                                    playlists = playlists,
                                    onPlayQueueIndex = { idx ->
                                        playback.playQueueIndex(idx)
                                        openPlayerScreen()
                                    },
                                    onRemoveFromQueue = playback::removeFromQueue,
                                    onCreatePlaylist = { name -> viewModel.createPlaylist(name) },
                                    onPlayPlaylist = { pl, shuffle ->
                                        viewModel.playPlaylist(pl, shuffle)
                                        openPlayerScreen()
                                    },
                                    onRemoveFromPlaylist = viewModel::removeMediaFromPlaylist,
                                    onDeletePlaylist = viewModel::deletePlaylist
                                )
                            }

                            composable<StudioRoute> {
                                StudioScreen(
                                    eqState = equalizerState,
                                    preferences = preferences,
                                    sleepTimerRemainingMs = sleepTimerRemainingMs,
                                    onToggleEq = viewModel::setEqEnabled,
                                    onSelectEqPreset = viewModel::selectEqPreset,
                                    onBandLevelChange = viewModel::setEqBandLevel,
                                    onBassBoostChange = viewModel::setBassBoost,
                                    onLoudnessChange = viewModel::setLoudnessGain,
                                    onSetDarkTheme = viewModel::setDarkTheme,
                                    onSetResumePlayback = viewModel::setResumePlayback,
                                    onSetBackgroundAudio = viewModel::setBackgroundAudio,
                                    onSetSeekIncrement = viewModel::setSeekIncrement,
                                    onSetDefaultSpeed = viewModel::setDefaultSpeed,
                                    onSetSleepTimer = playback::setSleepTimer
                                )
                            }

                            composable<PlayerRoute> {
                                PlayerScreen(
                                    player = player,
                                    currentItem = currentItem,
                                    queue = queue,
                                    currentQueueIndex = currentQueueIndex,
                                    isPlaying = isPlaying,
                                    isBuffering = isBuffering,
                                    positionMs = positionMs,
                                    durationMs = durationMs,
                                    playbackSpeed = playbackSpeed,
                                    repeatMode = repeatMode,
                                    shuffleEnabled = shuffleEnabled,
                                    aspectMode = aspectMode,
                                    decoderStats = decoderStats,
                                    playerError = playerError,
                                    seekIncrementSeconds = preferences.seekIncrementSeconds,
                                    sleepTimerRemainingMs = sleepTimerRemainingMs,
                                    isInPictureInPicture = isInPip,
                                    isLandscapeFullscreen = isLandscapeFullscreen,
                                    onBack = {
                                        if (isLandscapeFullscreen) {
                                            isLandscapeFullscreen = false
                                            onToggleLandscapeFullscreen(false)
                                        }
                                        navController.popBackStack()
                                    },
                                    onTogglePlayPause = playback::togglePlayPause,
                                    onSeekTo = playback::seekTo,
                                    onSeekBy = playback::seekBy,
                                    onSkipNext = playback::skipNext,
                                    onSkipPrevious = playback::skipPrevious,
                                    onSelectSpeed = playback::setSpeed,
                                    onCycleRepeat = playback::cycleRepeatMode,
                                    onToggleShuffle = playback::toggleShuffle,
                                    onCycleAspectMode = playback::cycleAspectMode,
                                    onToggleFullscreen = {
                                        val next = !isLandscapeFullscreen
                                        isLandscapeFullscreen = next
                                        onToggleLandscapeFullscreen(next)
                                    },
                                    onEnterPip = onEnterPip,
                                    onOpenEqualizerTab = {
                                        navController.navigate(StudioRoute) {
                                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                            launchSingleTop = true
                                        }
                                    },
                                    onPickExternalSubtitle = {
                                        subtitlePickerLauncher.launch(
                                            arrayOf("application/x-subrip", "text/vtt", "text/plain", "application/ttml+xml", "*/*")
                                        )
                                    },
                                    onSelectSleepTimer = playback::setSleepTimer,
                                    onPlayQueueIndex = playback::playQueueIndex,
                                    onClearError = playback::clearError
                                )
                            }
                        }
                    }

                    if (useNavRail && currentItem != null) {
                        Box(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                            MiniPlayerBar(
                                currentItem = currentItem!!,
                                isPlaying = isPlaying,
                                positionMs = positionMs,
                                durationMs = durationMs,
                                onTogglePlayPause = { playback.togglePlayPause() },
                                onNext = { playback.skipNext() },
                                onClick = openPlayerScreen
                            )
                        }
                    }
                }
            }
        }
    }

    if (showStreamDialog) {
        AddStreamDialog(
            onDismiss = { showStreamDialog = false },
            onConfirm = { url, title ->
                showStreamDialog = false
                viewModel.addAndPlayStream(url, title, playImmediately = true)
                openPlayerScreen()
            }
        )
    }

    playlistTargetMedia?.let { media ->
        AddToPlaylistSheet(
            media = media,
            playlists = playlists,
            onSelectPlaylist = { pl -> viewModel.addMediaToPlaylist(pl.id, media, pl.name) },
            onCreatePlaylist = { name -> viewModel.createPlaylist(name, initialMedia = media) },
            onDismiss = { playlistTargetMedia = null }
        )
    }
}
