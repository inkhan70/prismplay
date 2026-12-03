package com.prismplay.player

import android.app.Application
import com.prismplay.player.data.MediaRepository
import com.prismplay.player.data.local.PreferencesDataStore
import com.prismplay.player.data.local.PrismDatabase
import com.prismplay.player.EqualizerEngine
import com.prismplay.player.PlaybackManager

class PrismPlayApplication : Application() {
    val database: PrismDatabase by lazy { PrismDatabase.getInstance(this) }
    val preferencesDataStore: PreferencesDataStore by lazy { PreferencesDataStore(this) }
    val mediaRepository: MediaRepository by lazy {
        MediaRepository(
            context = this,
            mediaDao = database.mediaDao(),
            playlistDao = database.playlistDao(),
            preferencesDataStore = preferencesDataStore
        )
    }
    val equalizerEngine: EqualizerEngine by lazy { EqualizerEngine() }
    val playbackManager: PlaybackManager by lazy {
        PlaybackManager(
            context = this,
            repository = mediaRepository,
            equalizerEngine = equalizerEngine
        )
    }
}
