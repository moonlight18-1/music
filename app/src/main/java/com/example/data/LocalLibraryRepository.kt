package com.example.data

import com.example.data.local.FavoriteTrackEntity
import com.example.data.local.LibraryDao
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistTrackEntity
import com.example.data.local.RecentPlayEntity
import com.example.model.BackupPlaylist
import com.example.model.BackupTrack
import com.example.model.FavoriteTrack
import com.example.model.ImportSummary
import com.example.model.LibraryBackup
import com.example.model.PlaylistTrack
import com.example.model.RecentPlay
import com.example.model.Track
import com.example.model.UserPlaylist
import com.example.model.sanitizeTrackId
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

class LocalLibraryRepository(
  private val dao: LibraryDao,
) {
  private val json = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  fun observeFavorites(): Flow<List<FavoriteTrack>> =
    dao.observeFavorites().map { list -> list.map { it.toDomain() } }

  fun observePlaylists(): Flow<List<UserPlaylist>> =
    dao.observePlaylists().map { list -> list.map { it.toDomain() } }

  fun observePlaylistTracks(playlistId: String): Flow<List<PlaylistTrack>> =
    dao.observePlaylistTracks(playlistId).map { list -> list.map { it.toDomain() } }

  fun observeHistory(): Flow<List<RecentPlay>> =
    dao.observeHistory().map { list -> list.map { it.toDomain() } }

  suspend fun toggleFavorite(track: Track, currentlyLiked: Boolean): Result<Boolean> =
    withContext(Dispatchers.IO) {
      try {
        val docId = sanitizeTrackId(track.id)
        require(track.streamUrl.isNotBlank()) { "Track stream URL is missing." }
        if (currentlyLiked) {
          dao.deleteFavorite(docId)
          Result.success(false)
        } else {
          dao.upsertFavorite(
            FavoriteTrackEntity(
              trackId = docId,
              title = track.title.trim().take(200).ifBlank { "Untitled Track" },
              artistName = track.artistName.trim().take(150).ifBlank { "Unknown Artist" },
              artistHandle = track.artistHandle.trim().take(100),
              genre = track.genre.trim().take(80),
              artworkUrl = track.artworkUrl.trim().take(600),
              streamUrl = track.streamUrl.trim().take(600),
              durationSeconds = track.durationSeconds.coerceIn(0, 86400).toLong(),
              createdAtMs = System.currentTimeMillis(),
            )
          )
          Result.success(true)
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun createPlaylist(name: String, description: String = ""): Result<String> =
    withContext(Dispatchers.IO) {
      try {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty() && cleanName.length <= 80) {
          "Playlist name must be between 1 and 80 characters."
        }
        val cleanDesc = description.trim().take(300)
        val id = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()
        dao.upsertPlaylist(
          PlaylistEntity(
            id = id,
            name = cleanName,
            description = cleanDesc,
            coverArtworkUrl = "",
            trackCount = 0L,
            createdAtMs = now,
            updatedAtMs = now,
          )
        )
        Result.success(id)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun renamePlaylist(
    playlistId: String,
    name: String,
    description: String,
  ): Result<Unit> =
    withContext(Dispatchers.IO) {
      try {
        require(playlistId.isNotBlank()) { "Playlist ID is required." }
        val cleanName = name.trim()
        require(cleanName.isNotEmpty() && cleanName.length <= 80) {
          "Playlist name must be between 1 and 80 characters."
        }
        val existing =
          dao.getPlaylistById(playlistId)
            ?: return@withContext Result.failure(IllegalStateException("Playlist not found."))
        dao.updatePlaylist(
          existing.copy(
            name = cleanName,
            description = description.trim().take(300),
            updatedAtMs = System.currentTimeMillis(),
          )
        )
        Result.success(Unit)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun deletePlaylist(playlistId: String): Result<Unit> =
    withContext(Dispatchers.IO) {
      try {
        require(playlistId.isNotBlank()) { "Playlist ID is required." }
        dao.deletePlaylist(playlistId)
        Result.success(Unit)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun addTrackToPlaylist(playlistId: String, track: Track): Result<Boolean> =
    withContext(Dispatchers.IO) {
      try {
        require(playlistId.isNotBlank()) { "Playlist ID is required." }
        require(track.streamUrl.isNotBlank()) { "Track stream URL is missing." }
        val added =
          dao.addTrackAndUpdatePlaylist(
            playlistId = playlistId,
            track = track.toPlaylistTrackEntity(playlistId, System.currentTimeMillis()),
            nowMs = System.currentTimeMillis(),
          )
        Result.success(added)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun removeTrackFromPlaylist(playlistId: String, trackId: String): Result<Unit> =
    withContext(Dispatchers.IO) {
      try {
        require(playlistId.isNotBlank()) { "Playlist ID is required." }
        dao.removeTrackAndUpdatePlaylist(
          playlistId = playlistId,
          trackId = sanitizeTrackId(trackId),
          nowMs = System.currentTimeMillis(),
        )
        Result.success(Unit)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun recordPlay(track: Track): Result<Unit> =
    withContext(Dispatchers.IO) {
      try {
        if (track.streamUrl.isBlank()) return@withContext Result.success(Unit)
        dao.upsertRecentPlay(
          RecentPlayEntity(
            trackId = sanitizeTrackId(track.id),
            title = track.title.trim().take(200).ifBlank { "Untitled Track" },
            artistName = track.artistName.trim().take(150).ifBlank { "Unknown Artist" },
            artistHandle = track.artistHandle.trim().take(100),
            genre = track.genre.trim().take(80),
            artworkUrl = track.artworkUrl.trim().take(600),
            streamUrl = track.streamUrl.trim().take(600),
            durationSeconds = track.durationSeconds.coerceIn(0, 86400).toLong(),
            playedAtMs = System.currentTimeMillis(),
          )
        )
        dao.trimHistory()
        Result.success(Unit)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun exportBackupJson(): Result<String> =
    withContext(Dispatchers.IO) {
      try {
        val favorites =
          dao.getAllFavorites().map { fav ->
            BackupTrack(
              trackId = fav.trackId,
              title = fav.title,
              artistName = fav.artistName,
              artistHandle = fav.artistHandle,
              genre = fav.genre,
              artworkUrl = fav.artworkUrl,
              streamUrl = fav.streamUrl,
              durationSeconds = fav.durationSeconds,
            )
          }
        val playlists =
          dao.getAllPlaylists().map { pl ->
            val tracks =
              dao.getPlaylistTracks(pl.id).map { tr ->
                BackupTrack(
                  trackId = tr.trackId,
                  title = tr.title,
                  artistName = tr.artistName,
                  artistHandle = tr.artistHandle,
                  genre = tr.genre,
                  artworkUrl = tr.artworkUrl,
                  streamUrl = tr.streamUrl,
                  durationSeconds = tr.durationSeconds,
                )
              }
            BackupPlaylist(
              name = pl.name,
              description = pl.description,
              coverArtworkUrl = pl.coverArtworkUrl,
              tracks = tracks,
            )
          }
        val payload =
          LibraryBackup(
            version = 1,
            exportedAtMs = System.currentTimeMillis(),
            favorites = favorites,
            playlists = playlists,
          )
        Result.success(json.encodeToString(LibraryBackup.serializer(), payload))
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  suspend fun importBackupJson(rawJson: String): Result<ImportSummary> =
    withContext(Dispatchers.IO) {
      try {
        val backup = json.decodeFromString(LibraryBackup.serializer(), rawJson)
        var favoritesAdded = 0
        var playlistsProcessed = 0
        var tracksAdded = 0
        val baseTime = System.currentTimeMillis()

        backup.favorites.forEachIndexed { idx, fav ->
          if (fav.streamUrl.isNotBlank() && fav.trackId.isNotBlank()) {
            val cleanId = sanitizeTrackId(fav.trackId)
            if (!dao.isFavorite(cleanId)) {
              dao.upsertFavorite(
                FavoriteTrackEntity(
                  trackId = cleanId,
                  title = fav.title.trim().take(200).ifBlank { "Untitled Track" },
                  artistName = fav.artistName.trim().take(150).ifBlank { "Unknown Artist" },
                  artistHandle = fav.artistHandle.trim().take(100),
                  genre = fav.genre.trim().take(80),
                  artworkUrl = fav.artworkUrl.trim().take(600),
                  streamUrl = fav.streamUrl.trim().take(600),
                  durationSeconds = fav.durationSeconds.coerceIn(0L, 86400L),
                  createdAtMs = baseTime + idx,
                )
              )
              favoritesAdded++
            }
          }
        }

        backup.playlists.forEach { pl ->
          val cleanName = pl.name.trim().take(80)
          if (cleanName.isNotEmpty()) {
            val existing = dao.findPlaylistByName(cleanName)
            val targetId =
              if (existing != null) {
                existing.id
              } else {
                val newId = UUID.randomUUID().toString()
                dao.upsertPlaylist(
                  PlaylistEntity(
                    id = newId,
                    name = cleanName,
                    description = pl.description.trim().take(300),
                    coverArtworkUrl = pl.coverArtworkUrl.trim().take(600),
                    trackCount = 0L,
                    createdAtMs = baseTime,
                    updatedAtMs = baseTime,
                  )
                )
                newId
              }
            playlistsProcessed++
            pl.tracks.forEachIndexed { idx, tr ->
              if (tr.streamUrl.isNotBlank() && tr.trackId.isNotBlank()) {
                val added =
                  dao.addTrackAndUpdatePlaylist(
                    playlistId = targetId,
                    track =
                      PlaylistTrackEntity(
                        playlistId = targetId,
                        trackId = sanitizeTrackId(tr.trackId),
                        title = tr.title.trim().take(200).ifBlank { "Untitled Track" },
                        artistName = tr.artistName.trim().take(150).ifBlank { "Unknown Artist" },
                        artistHandle = tr.artistHandle.trim().take(100),
                        genre = tr.genre.trim().take(80),
                        artworkUrl = tr.artworkUrl.trim().take(600),
                        streamUrl = tr.streamUrl.trim().take(600),
                        durationSeconds = tr.durationSeconds.coerceIn(0L, 86400L),
                        createdAtMs = baseTime + idx,
                      ),
                    nowMs = baseTime,
                  )
                if (added) tracksAdded++
              }
            }
          }
        }

        Result.success(
          ImportSummary(
            playlistsProcessed = playlistsProcessed,
            tracksAdded = tracksAdded,
            favoritesAdded = favoritesAdded,
          )
        )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Result.failure(e)
      }
    }

  private fun Track.toPlaylistTrackEntity(playlistId: String, nowMs: Long): PlaylistTrackEntity =
    PlaylistTrackEntity(
      playlistId = playlistId,
      trackId = sanitizeTrackId(id),
      title = title.trim().take(200).ifBlank { "Untitled Track" },
      artistName = artistName.trim().take(150).ifBlank { "Unknown Artist" },
      artistHandle = artistHandle.trim().take(100),
      genre = genre.trim().take(80),
      artworkUrl = artworkUrl.trim().take(600),
      streamUrl = streamUrl.trim().take(600),
      durationSeconds = durationSeconds.coerceIn(0, 86400).toLong(),
      createdAtMs = nowMs,
    )
}
