package com.prismplay.player.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.Junction
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import com.prismplay.player.data.MediaItemRecord
import com.prismplay.player.data.MediaKind
import com.prismplay.player.data.PlaylistRecord
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "media_items",
    indices = [Index(value = ["uriString"], unique = true)]
)
data class MediaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uriString: String,
    val title: String,
    val artistOrSubtitle: String,
    val kind: String,
    val mimeType: String,
    val containerLabel: String,
    val durationMs: Long,
    val lastPositionMs: Long,
    val width: Int,
    val height: Int,
    val thumbnailPath: String?,
    val subtitleUriString: String?,
    val isFavorite: Boolean,
    val addedAtMs: Long,
    val lastPlayedAtMs: Long
) {
    fun toRecord(): MediaItemRecord = MediaItemRecord(
        id = id,
        uriString = uriString,
        title = title,
        artistOrSubtitle = artistOrSubtitle,
        kind = runCatching { MediaKind.valueOf(kind) }.getOrDefault(MediaKind.VIDEO),
        mimeType = mimeType,
        containerLabel = containerLabel,
        durationMs = durationMs,
        lastPositionMs = lastPositionMs,
        width = width,
        height = height,
        thumbnailPath = thumbnailPath,
        subtitleUriString = subtitleUriString,
        isFavorite = isFavorite,
        addedAtMs = addedAtMs,
        lastPlayedAtMs = lastPlayedAtMs
    )
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_items",
    primaryKeys = ["playlistId", "mediaId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MediaEntity::class,
            parentColumns = ["id"],
            childColumns = ["mediaId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("mediaId")]
)
data class PlaylistCrossRef(
    val playlistId: Long,
    val mediaId: Long,
    val addedOrder: Long = System.currentTimeMillis()
)

data class PlaylistWithItems(
    @Embedded val playlist: PlaylistEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        associateBy = Junction(
            value = PlaylistCrossRef::class,
            parentColumn = "playlistId",
            entityColumn = "mediaId"
        )
    )
    val items: List<MediaEntity>
) {
    fun toRecord(): PlaylistRecord = PlaylistRecord(
        id = playlist.id,
        name = playlist.name,
        createdAtMs = playlist.createdAtMs,
        items = items.map { it.toRecord() }
    )
}

@Dao
interface MediaDao {
    @Query("SELECT * FROM media_items ORDER BY addedAtMs DESC")
    fun observeAll(): Flow<List<MediaEntity>>

    @Query("SELECT * FROM media_items WHERE uriString = :uriString LIMIT 1")
    suspend fun getByUri(uriString: String): MediaEntity?

    @Query("SELECT * FROM media_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): MediaEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(entity: MediaEntity): Long

    @Update
    suspend fun update(entity: MediaEntity)

    @Query("UPDATE media_items SET lastPositionMs = :positionMs, durationMs = CASE WHEN :durationMs > 0 THEN :durationMs ELSE durationMs END, lastPlayedAtMs = :playedAtMs WHERE uriString = :uriString")
    suspend fun updatePlaybackProgress(uriString: String, positionMs: Long, durationMs: Long, playedAtMs: Long)

    @Query("UPDATE media_items SET subtitleUriString = :subtitleUri WHERE uriString = :uriString")
    suspend fun updateSubtitleUri(uriString: String, subtitleUri: String?)

    @Query("UPDATE media_items SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM media_items WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface PlaylistDao {
    @Transaction
    @Query("SELECT * FROM playlists ORDER BY createdAtMs DESC")
    fun observePlaylists(): Flow<List<PlaylistWithItems>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addItemToPlaylist(crossRef: PlaylistCrossRef)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId AND mediaId = :mediaId")
    suspend fun removeItemFromPlaylist(playlistId: Long, mediaId: Long)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long)
}

@Database(
    entities = [MediaEntity::class, PlaylistEntity::class, PlaylistCrossRef::class],
    version = 1,
    exportSchema = false
)
abstract class PrismDatabase : RoomDatabase() {
    abstract fun mediaDao(): MediaDao
    abstract fun playlistDao(): PlaylistDao

    companion object {
        @Volatile
        private var INSTANCE: PrismDatabase? = null

        fun getInstance(context: Context): PrismDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PrismDatabase::class.java,
                    "prismplay_media.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
