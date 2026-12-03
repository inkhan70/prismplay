package com.prismplay.player.data

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.prismplay.player.data.local.MediaDao
import com.prismplay.player.data.local.MediaEntity
import com.prismplay.player.data.local.PlaylistCrossRef
import com.prismplay.player.data.local.PlaylistDao
import com.prismplay.player.data.local.PlaylistEntity
import com.prismplay.player.data.local.PreferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class MediaRepository(
    private val context: Context,
    private val mediaDao: MediaDao,
    private val playlistDao: PlaylistDao,
    val preferencesDataStore: PreferencesDataStore
) {
    val allMedia: Flow<List<MediaItemRecord>> = mediaDao.observeAll().map { list ->
        list.map { it.toRecord() }
    }

    val allPlaylists: Flow<List<PlaylistRecord>> = playlistDao.observePlaylists().map { list ->
        list.map { it.toRecord() }
    }

    suspend fun importLocalUri(uri: Uri): MediaItemRecord = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            // Photo picker or transient URIs may not grant persistable permission, still playable in-session
        }

        val uriStr = uri.toString()
        val existing = mediaDao.getByUri(uriStr)
        if (existing != null) {
            return@withContext existing.toRecord()
        }

        val extracted = extractMetadata(uri)
        val insertedId = mediaDao.insertIgnore(extracted)
        val saved = if (insertedId > 0L) {
            extracted.copy(id = insertedId)
        } else {
            mediaDao.getByUri(uriStr) ?: extracted
        }
        saved.toRecord()
    }

    suspend fun importNetworkStream(
        url: String,
        customTitle: String? = null
    ): MediaItemRecord = withContext(Dispatchers.IO) {
        val cleanUrl = url.trim()
        val existing = mediaDao.getByUri(cleanUrl)
        if (existing != null) {
            return@withContext existing.toRecord()
        }

        val parsed = Uri.parse(cleanUrl)
        val lastSeg = parsed.lastPathSegment?.substringBefore("?")?.takeIf { it.isNotBlank() }
        val inferredTitle = customTitle?.takeIf { it.isNotBlank() }
            ?: lastSeg
            ?: parsed.host
            ?: "Network Stream"

        val container = inferStreamLabel(cleanUrl)
        val mime = inferMimeFromUrl(cleanUrl)
        val entity = MediaEntity(
            uriString = cleanUrl,
            title = inferredTitle,
            artistOrSubtitle = parsed.host ?: "Live / Adaptive Stream",
            kind = MediaKind.STREAM.name,
            mimeType = mime,
            containerLabel = container,
            durationMs = 0L,
            lastPositionMs = 0L,
            width = 0,
            height = 0,
            thumbnailPath = null,
            subtitleUriString = null,
            isFavorite = false,
            addedAtMs = System.currentTimeMillis(),
            lastPlayedAtMs = 0L
        )
        val id = mediaDao.insertIgnore(entity)
        val saved = if (id > 0L) entity.copy(id = id) else (mediaDao.getByUri(cleanUrl) ?: entity)
        saved.toRecord()
    }

    suspend fun getByUri(uriString: String): MediaItemRecord? = withContext(Dispatchers.IO) {
        mediaDao.getByUri(uriString)?.toRecord()
    }

    suspend fun savePlaybackProgress(uriString: String, positionMs: Long, durationMs: Long) {
        withContext(Dispatchers.IO) {
            mediaDao.updatePlaybackProgress(
                uriString = uriString,
                positionMs = positionMs.coerceAtLeast(0L),
                durationMs = durationMs.coerceAtLeast(0L),
                playedAtMs = System.currentTimeMillis()
            )
        }
    }

    suspend fun attachSubtitle(mediaUriString: String, subtitleUri: Uri) {
        withContext(Dispatchers.IO) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    subtitleUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
            }
            mediaDao.updateSubtitleUri(mediaUriString, subtitleUri.toString())
        }
    }

    suspend fun toggleFavorite(item: MediaItemRecord) {
        withContext(Dispatchers.IO) {
            mediaDao.setFavorite(item.id, !item.isFavorite)
        }
    }

    suspend fun deleteMedia(id: Long) {
        withContext(Dispatchers.IO) {
            mediaDao.deleteById(id)
        }
    }

    suspend fun createPlaylist(name: String): Long = withContext(Dispatchers.IO) {
        playlistDao.insertPlaylist(PlaylistEntity(name = name.trim()))
    }

    suspend fun addMediaToPlaylist(playlistId: Long, mediaId: Long) {
        withContext(Dispatchers.IO) {
            playlistDao.addItemToPlaylist(PlaylistCrossRef(playlistId = playlistId, mediaId = mediaId))
        }
    }

    suspend fun removeMediaFromPlaylist(playlistId: Long, mediaId: Long) {
        withContext(Dispatchers.IO) {
            playlistDao.removeItemFromPlaylist(playlistId, mediaId)
        }
    }

    suspend fun deletePlaylist(playlistId: Long) {
        withContext(Dispatchers.IO) {
            playlistDao.deletePlaylist(playlistId)
        }
    }

    private fun extractMetadata(uri: Uri): MediaEntity {
        val resolver = context.contentResolver
        var displayName = resolveDisplayName(resolver, uri) ?: uri.lastPathSegment ?: "Untitled Media"
        val resolverMime = resolver.getType(uri).orEmpty()

        val retriever = MediaMetadataRetriever()
        var durationMs = 0L
        var width = 0
        var height = 0
        var titleTag: String? = null
        var artistTag: String? = null
        var retrieverMime: String? = null
        var hasVideo = false
        var thumbPath: String? = null

        try {
            retriever.setDataSource(context, uri)
            durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            hasVideo = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes" || (width > 0 && height > 0)
            titleTag = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.takeIf { it.isNotBlank() }
            artistTag = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.takeIf { it.isNotBlank() }
                ?: retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.takeIf { it.isNotBlank() }
            retrieverMime = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_MIMETYPE)

            val bitmap: Bitmap? = if (hasVideo) {
                val frameTimeUs = if (durationMs > 4000L) (durationMs * 1000L) / 5L else 1_000_000L
                retriever.getFrameAtTime(frameTimeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.frameAtTime
            } else {
                retriever.embeddedPicture?.let { bytes ->
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
            }

            if (bitmap != null) {
                thumbPath = saveThumbnailToCache(uri.toString(), bitmap)
                bitmap.recycle()
            }
        } catch (_: Exception) {
            // Some exotic MKV/AV1/Opus files may not be parsed by MediaMetadataRetriever,
            // even though ExoPlayer plays them smoothly. Fallback gracefully!
        } finally {
            runCatching { retriever.release() }
        }

        val finalMime = resolverMime.ifBlank { retrieverMime.orEmpty() }
        val ext = displayName.substringAfterLast('.', "").uppercase()
        val isAudioByMimeOrExt = finalMime.startsWith("audio/") ||
            ext in setOf("MP3", "FLAC", "OPUS", "OGG", "WAV", "M4A", "AAC", "ALAC", "WMA", "AMR")

        val kind = when {
            hasVideo -> MediaKind.VIDEO
            isAudioByMimeOrExt -> MediaKind.AUDIO
            finalMime.startsWith("video/") -> MediaKind.VIDEO
            else -> MediaKind.VIDEO
        }

        val container = when {
            ext.isNotBlank() && ext.length <= 6 -> ext
            finalMime.contains("matroska") -> "MKV"
            finalMime.contains("webm") -> "WEBM"
            finalMime.contains("mp4") -> if (kind == MediaKind.AUDIO) "M4A" else "MP4"
            finalMime.contains("flac") -> "FLAC"
            finalMime.contains("opus") -> "OPUS"
            finalMime.contains("mpeg") -> "MP3"
            else -> if (kind == MediaKind.AUDIO) "AUDIO" else "VIDEO"
        }

        val cleanTitle = titleTag ?: displayName.substringBeforeLast('.').ifBlank { displayName }

        return MediaEntity(
            uriString = uri.toString(),
            title = cleanTitle,
            artistOrSubtitle = artistTag ?: if (kind == MediaKind.AUDIO) "Local Audio" else "Local Video",
            kind = kind.name,
            mimeType = finalMime,
            containerLabel = container,
            durationMs = durationMs,
            lastPositionMs = 0L,
            width = width,
            height = height,
            thumbnailPath = thumbPath,
            subtitleUriString = null,
            isFavorite = false,
            addedAtMs = System.currentTimeMillis(),
            lastPlayedAtMs = 0L
        )
    }

    private fun resolveDisplayName(resolver: ContentResolver, uri: Uri): String? {
        if (uri.scheme == ContentResolver.SCHEME_CONTENT) {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx)
                }
            }
        }
        return uri.lastPathSegment
    }

    private fun saveThumbnailToCache(key: String, bitmap: Bitmap): String? {
        return try {
            val dir = File(context.cacheDir, "thumbnails").apply { mkdirs() }
            val file = File(dir, "${key.hashCode().toUInt()}.jpg")
            val scaled = scaleBitmapDown(bitmap, 480)
            FileOutputStream(file).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
            if (scaled !== bitmap) scaled.recycle()
            file.absolutePath
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleBitmapDown(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= maxDim && h <= maxDim) return src
        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
        return Bitmap.createScaledBitmap(
            src,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    companion object {
        fun inferStreamLabel(url: String): String {
            val lower = url.lowercase()
            return when {
                lower.startsWith("rtsp://") -> "RTSP"
                lower.contains(".m3u8") -> "HLS"
                lower.contains(".mpd") -> "DASH"
                lower.contains(".ism") -> "SMOOTH"
                lower.contains(".mkv") -> "MKV"
                lower.contains(".webm") -> "WEBM"
                lower.contains(".flac") -> "FLAC"
                lower.contains(".mp3") -> "MP3"
                lower.contains(".mp4") -> "MP4"
                else -> "STREAM"
            }
        }

        fun inferMimeFromUrl(url: String): String {
            val lower = url.lowercase()
            return when {
                lower.contains(".m3u8") -> "application/x-mpegURL"
                lower.contains(".mpd") -> "application/dash+xml"
                lower.contains(".ism") -> "application/vnd.ms-sstr+xml"
                lower.startsWith("rtsp://") -> "application/x-rtsp"
                lower.contains(".mkv") -> "video/x-matroska"
                lower.contains(".webm") -> "video/webm"
                lower.contains(".flac") -> "audio/flac"
                lower.contains(".mp3") -> "audio/mpeg"
                else -> ""
            }
        }
    }
}
