package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import com.example.model.FavoriteTrack
import com.example.model.PlaylistTrack
import com.example.model.RecentPlay
import com.example.model.UserPlaylist
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "favorite_tracks")
data class FavoriteTrackEntity(
  @androidx.room.PrimaryKey val trackId: String,
  val title: String,
  val artistName: String,
  val artistHandle: String,
  val genre: String,
  val artworkUrl: String,
  val streamUrl: String,
  val durationSeconds: Long,
  val createdAtMs: Long,
) {
  fun toDomain(): FavoriteTrack =
    FavoriteTrack(
      id = trackId,
      trackId = trackId,
      title = title,
      artistName = artistName,
      artistHandle = artistHandle,
      genre = genre,
      artworkUrl = artworkUrl,
      streamUrl = streamUrl,
      durationSeconds = durationSeconds,
      createdAtMs = createdAtMs,
    )
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
  @androidx.room.PrimaryKey val id: String,
  val name: String,
  val description: String,
  val coverArtworkUrl: String,
  val trackCount: Long,
  val createdAtMs: Long,
  val updatedAtMs: Long,
) {
  fun toDomain(): UserPlaylist =
    UserPlaylist(
      id = id,
      name = name,
      description = description,
      coverArtworkUrl = coverArtworkUrl,
      trackCount = trackCount,
      createdAtMs = createdAtMs,
      updatedAtMs = updatedAtMs,
    )
}

@Entity(
  tableName = "playlist_tracks",
  primaryKeys = ["playlistId", "trackId"],
  foreignKeys = [
    ForeignKey(
      entity = PlaylistEntity::class,
      parentColumns = ["id"],
      childColumns = ["playlistId"],
      onDelete = ForeignKey.CASCADE,
    )
  ],
  indices = [Index(value = ["playlistId"])],
)
data class PlaylistTrackEntity(
  val playlistId: String,
  val trackId: String,
  val title: String,
  val artistName: String,
  val artistHandle: String,
  val genre: String,
  val artworkUrl: String,
  val streamUrl: String,
  val durationSeconds: Long,
  val createdAtMs: Long,
) {
  fun toDomain(): PlaylistTrack =
    PlaylistTrack(
      id = trackId,
      trackId = trackId,
      title = title,
      artistName = artistName,
      artistHandle = artistHandle,
      genre = genre,
      artworkUrl = artworkUrl,
      streamUrl = streamUrl,
      durationSeconds = durationSeconds,
      createdAtMs = createdAtMs,
    )
}

@Entity(tableName = "recent_plays")
data class RecentPlayEntity(
  @androidx.room.PrimaryKey val trackId: String,
  val title: String,
  val artistName: String,
  val artistHandle: String,
  val genre: String,
  val artworkUrl: String,
  val streamUrl: String,
  val durationSeconds: Long,
  val playedAtMs: Long,
) {
  fun toDomain(): RecentPlay =
    RecentPlay(
      id = trackId,
      trackId = trackId,
      title = title,
      artistName = artistName,
      artistHandle = artistHandle,
      genre = genre,
      artworkUrl = artworkUrl,
      streamUrl = streamUrl,
      durationSeconds = durationSeconds,
      playedAtMs = playedAtMs,
    )
}

@Dao
interface LibraryDao {
  @Query("SELECT * FROM favorite_tracks ORDER BY createdAtMs DESC")
  fun observeFavorites(): Flow<List<FavoriteTrackEntity>>

  @Query("SELECT * FROM favorite_tracks ORDER BY createdAtMs DESC")
  suspend fun getAllFavorites(): List<FavoriteTrackEntity>

  @Query("SELECT EXISTS(SELECT 1 FROM favorite_tracks WHERE trackId = :trackId)")
  suspend fun isFavorite(trackId: String): Boolean

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertFavorite(entity: FavoriteTrackEntity)

  @Query("DELETE FROM favorite_tracks WHERE trackId = :trackId")
  suspend fun deleteFavorite(trackId: String)

  @Query("SELECT * FROM playlists ORDER BY updatedAtMs DESC, createdAtMs DESC")
  fun observePlaylists(): Flow<List<PlaylistEntity>>

  @Query("SELECT * FROM playlists ORDER BY updatedAtMs DESC, createdAtMs DESC")
  suspend fun getAllPlaylists(): List<PlaylistEntity>

  @Query("SELECT * FROM playlists WHERE id = :playlistId LIMIT 1")
  suspend fun getPlaylistById(playlistId: String): PlaylistEntity?

  @Query("SELECT * FROM playlists WHERE LOWER(TRIM(name)) = LOWER(TRIM(:name)) LIMIT 1")
  suspend fun findPlaylistByName(name: String): PlaylistEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertPlaylist(playlist: PlaylistEntity)

  @Update
  suspend fun updatePlaylist(playlist: PlaylistEntity)

  @Query("DELETE FROM playlists WHERE id = :playlistId")
  suspend fun deletePlaylist(playlistId: String)

  @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY createdAtMs DESC")
  fun observePlaylistTracks(playlistId: String): Flow<List<PlaylistTrackEntity>>

  @Query("SELECT * FROM playlist_tracks WHERE playlistId = :playlistId ORDER BY createdAtMs DESC")
  suspend fun getPlaylistTracks(playlistId: String): List<PlaylistTrackEntity>

  @Query("SELECT EXISTS(SELECT 1 FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId)")
  suspend fun hasPlaylistTrack(playlistId: String, trackId: String): Boolean

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertPlaylistTrack(track: PlaylistTrackEntity): Long

  @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
  suspend fun deletePlaylistTrack(playlistId: String, trackId: String)

  @Query("SELECT * FROM recent_plays ORDER BY playedAtMs DESC LIMIT 40")
  fun observeHistory(): Flow<List<RecentPlayEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertRecentPlay(entity: RecentPlayEntity)

  @Query("DELETE FROM recent_plays WHERE trackId NOT IN (SELECT trackId FROM recent_plays ORDER BY playedAtMs DESC LIMIT 60)")
  suspend fun trimHistory()

  @Transaction
  suspend fun addTrackAndUpdatePlaylist(
    playlistId: String,
    track: PlaylistTrackEntity,
    nowMs: Long,
  ): Boolean {
    val playlist = getPlaylistById(playlistId) ?: return false
    if (hasPlaylistTrack(playlistId, track.trackId)) return false
    insertPlaylistTrack(track)
    val count = getPlaylistTracks(playlistId).size.toLong()
    val cover = playlist.coverArtworkUrl.ifBlank { track.artworkUrl }
    updatePlaylist(
      playlist.copy(
        coverArtworkUrl = cover,
        trackCount = count,
        updatedAtMs = nowMs,
      )
    )
    return true
  }

  @Transaction
  suspend fun removeTrackAndUpdatePlaylist(
    playlistId: String,
    trackId: String,
    nowMs: Long,
  ) {
    val playlist = getPlaylistById(playlistId) ?: return
    deletePlaylistTrack(playlistId, trackId)
    val remaining = getPlaylistTracks(playlistId)
    val nextCover = remaining.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl.orEmpty()
    updatePlaylist(
      playlist.copy(
        coverArtworkUrl = nextCover,
        trackCount = remaining.size.toLong(),
        updatedAtMs = nowMs,
      )
    )
  }
}

@Database(
  entities = [
    FavoriteTrackEntity::class,
    PlaylistEntity::class,
    PlaylistTrackEntity::class,
    RecentPlayEntity::class,
  ],
  version = 1,
  exportSchema = false,
)
abstract class SoundPulseDatabase : RoomDatabase() {
  abstract fun libraryDao(): LibraryDao

  companion object {
    @Volatile private var instance: SoundPulseDatabase? = null

    fun getInstance(context: Context): SoundPulseDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
                context.applicationContext,
                SoundPulseDatabase::class.java,
                "soundpulse_library.db",
              )
              .fallbackToDestructiveMigration(dropAllTables = true)
              .build()
              .also { instance = it }
        }
    }
  }
}
