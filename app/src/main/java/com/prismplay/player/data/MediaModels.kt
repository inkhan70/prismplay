package com.prismplay.player.data

enum class MediaKind {
    VIDEO,
    AUDIO,
    STREAM
}

enum class LibraryFilter {
    ALL,
    VIDEO,
    AUDIO,
    STREAM
}

enum class LibrarySort {
    RECENT_ADDED,
    LAST_PLAYED,
    TITLE_ASC,
    DURATION_DESC
}

enum class AspectMode(val label: String) {
    FIT("Fit"),
    CROP("Fill"),
    STRETCH("Stretch")
}

data class MediaItemRecord(
    val id: Long = 0,
    val uriString: String,
    val title: String,
    val artistOrSubtitle: String = "",
    val kind: MediaKind,
    val mimeType: String = "",
    val containerLabel: String = "MEDIA",
    val durationMs: Long = 0L,
    val lastPositionMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val thumbnailPath: String? = null,
    val subtitleUriString: String? = null,
    val isFavorite: Boolean = false,
    val addedAtMs: Long = System.currentTimeMillis(),
    val lastPlayedAtMs: Long = 0L
) {
    val resolutionLabel: String
        get() = when {
            height >= 2160 -> "4K UHD"
            height >= 1440 -> "2K QHD"
            height >= 1080 -> "1080p"
            height >= 720 -> "720p"
            height > 0 -> "${width}×${height}"
            else -> ""
        }

    val resumeProgress: Float
        get() = if (durationMs > 0L && lastPositionMs > 0L) {
            (lastPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        } else 0f
}

data class PlaylistRecord(
    val id: Long = 0,
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis(),
    val items: List<MediaItemRecord> = emptyList()
)

data class DecoderStats(
    val videoMime: String = "",
    val videoResolution: String = "",
    val frameRate: Float = 0f,
    val videoBitrateKbps: Int = 0,
    val audioMime: String = "",
    val audioSampleRateHz: Int = 0,
    val audioChannels: Int = 0,
    val audioBitrateKbps: Int = 0
)

data class EqBandUi(
    val index: Int,
    val centerFreqHz: Int,
    val levelMillibels: Int,
    val minMillibels: Int,
    val maxMillibels: Int
)

data class EqualizerState(
    val isSupported: Boolean = false,
    val isEnabled: Boolean = false,
    val presetNames: List<String> = emptyList(),
    val selectedPresetIndex: Int = -1,
    val bands: List<EqBandUi> = emptyList(),
    val bassBoostStrength: Int = 0, // 0..1000
    val loudnessGainMb: Int = 0     // 0..1500 mB
)

data class PlayerPreferences(
    val darkTheme: Boolean = true,
    val dynamicColor: Boolean = false,
    val resumePlayback: Boolean = true,
    val backgroundAudioEnabled: Boolean = true,
    val preferSoftwareFallback: Boolean = true,
    val seekIncrementSeconds: Int = 10,
    val defaultSpeed: Float = 1.0f,
    val eqEnabled: Boolean = false,
    val eqPresetIndex: Int = -1,
    val bassBoostStrength: Int = 0,
    val loudnessGainMb: Int = 0
)

data class FormatSupportGroup(
    val category: String,
    val items: List<String>,
    val description: String
)

object SupportedFormatCatalog {
    val groups: List<FormatSupportGroup> = listOf(
        FormatSupportGroup(
            category = "Video Codecs",
            items = listOf("H.264 / AVC", "HEVC / H.265", "AV1", "VP9", "VP8", "MPEG-4", "HDR10+ / Dolby Vision"),
            description = "Hardware-accelerated MediaCodec decoding with automatic software fallback."
        ),
        FormatSupportGroup(
            category = "Audio Codecs",
            items = listOf("FLAC (Lossless)", "Opus", "Vorbis", "AAC / HE-AAC", "MP3", "ALAC", "WAV / PCM", "AMR-NB/WB"),
            description = "Gapless playback, constant-bitrate seeking, and live 5-band Equalizer DSP."
        ),
        FormatSupportGroup(
            category = "Containers",
            items = listOf("MKV (Matroska)", "MP4 / M4A / FMP4", "WebM", "OGG", "TS / PS", "FLV", "WAV", "ADTS"),
            description = "Full multi-track audio and embedded subtitle extraction."
        ),
        FormatSupportGroup(
            category = "Streaming & Subtitles",
            items = listOf("HLS (.m3u8)", "MPEG-DASH (.mpd)", "RTSP", "SmoothStreaming", "SRT", "WebVTT", "ASS / SSA", "TTML"),
            description = "Adaptive bitrate streaming over OkHttp and external subtitle side-loading."
        )
    )
}
