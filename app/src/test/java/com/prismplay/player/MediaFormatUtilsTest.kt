package com.prismplay.player

import com.prismplay.player.data.MediaItemRecord
import com.prismplay.player.data.MediaKind
import com.prismplay.player.data.MediaRepository
import com.prismplay.player.ui.formatDuration
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaFormatUtilsTest {

    @Test
    fun formatDuration_formatsMinutesAndHours() {
        assertEquals("00:00", formatDuration(0L))
        assertEquals("00:45", formatDuration(45_000L))
        assertEquals("03:05", formatDuration(185_000L))
        assertEquals("1:02:09", formatDuration(3_729_000L))
    }

    @Test
    fun streamLabelAndMimeInference_handlesModernProtocols() {
        assertEquals("HLS", MediaRepository.inferStreamLabel("https://cdn.example.com/live/master.m3u8?token=abc"))
        assertEquals("application/x-mpegURL", MediaRepository.inferMimeFromUrl("https://cdn.example.com/live/master.m3u8"))
        assertEquals("DASH", MediaRepository.inferStreamLabel("https://cdn.example.com/manifest.mpd"))
        assertEquals("application/dash+xml", MediaRepository.inferMimeFromUrl("https://cdn.example.com/manifest.mpd"))
        assertEquals("RTSP", MediaRepository.inferStreamLabel("rtsp://192.168.1.20:554/stream1"))
        assertEquals("MKV", MediaRepository.inferStreamLabel("https://files.example.com/movie.mkv"))
        assertEquals("FLAC", MediaRepository.inferStreamLabel("https://files.example.com/track.flac"))
    }

    @Test
    fun mediaRecord_resolutionAndProgressComputedCorrectly() {
        val uhd = MediaItemRecord(
            uriString = "content://media/1",
            title = "4K Demo",
            kind = MediaKind.VIDEO,
            durationMs = 100_000L,
            lastPositionMs = 25_000L,
            width = 3840,
            height = 2160
        )
        assertEquals("4K UHD", uhd.resolutionLabel)
        assertEquals(0.25f, uhd.resumeProgress, 0.001f)
    }
}
