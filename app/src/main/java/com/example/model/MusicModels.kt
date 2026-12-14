package com.example.model

import kotlinx.serialization.Serializable

data class Track(
  val id: String,
  val title: String,
  val artistName: String,
  val artistHandle: String,
  val genre: String,
  val mood: String,
  val durationSeconds: Int,
  val playCount: Long,
  val artworkUrl: String,
  val streamUrl: String,
)

enum class MusicCategory(
  val label: String,
  val audiusGenre: String?,
  val searchQuery: String,
  val tagline: String,
) {
  ALL("All Genres", null, "electronic hip hop phonk funk", "Global Trending"),
  PHONK("Phonk", "Phonk", "phonk", "Bass & Cowbell"),
  DRIFT_PHONK("Drift Phonk", null, "drift phonk", "High-BPM Street"),
  BRAZILIAN_PHONK("Brazilian Phonk", null, "brazilian phonk", "Baile Distortion"),
  FUNK("Funk", "Funk", "funk", "Groove & Bounce"),
  ELECTRO_FUNK("Electro Funk", null, "electro funk", "Synth Basslines"),
  BRAZILIAN_FUNK("Brazilian Funk", null, "brazilian funk", "Mandelao & Baile"),
  ELECTRONIC("Electronic", "Electronic", "electronic", "Club & Bass"),
  HIP_HOP("Hip-Hop", "Hip-Hop/Rap", "hip hop rap", "808s & Bars"),
  SYNTHWAVE("Synthwave", null, "synthwave retrowave", "Neon Midnight"),
  LO_FI("Lo-Fi", "Lo-Fi", "lofi chill beats", "Late Study"),
  ROCK("Rock", "Rock", "rock alt", "Guitars & Drive"),
  POP("Pop", "Pop", "pop", "Top Melodies"),
}

data class FavoriteTrack(
  val id: String = "",
  val trackId: String = "",
  val title: String = "",
  val artistName: String = "",
  val artistHandle: String = "",
  val genre: String = "",
  val artworkUrl: String = "",
  val streamUrl: String = "",
  val durationSeconds: Long = 0L,
  val createdAtMs: Long = 0L,
) {
  fun toTrack(): Track =
    Track(
      id = trackId.ifBlank { id },
      title = title,
      artistName = artistName,
      artistHandle = artistHandle,
      genre = genre,
      mood = "",
      durationSeconds = durationSeconds.toInt().coerceAtLeast(0),
      playCount = 0L,
      artworkUrl = artworkUrl,
      streamUrl = streamUrl,
    )
}

data class UserPlaylist(
  val id: String = "",
  val name: String = "",
  val description: String = "",
  val coverArtworkUrl: String = "",
  val trackCount: Long = 0L,
  val createdAtMs: Long = 0L,
  val updatedAtMs: Long = 0L,
)

data class PlaylistTrack(
  val id: String = "",
  val trackId: String = "",
  val title: String = "",
  val artistName: String = "",
  val artistHandle: String = "",
  val genre: String = "",
  val artworkUrl: String = "",
  val streamUrl: String = "",
  val durationSeconds: Long = 0L,
  val createdAtMs: Long = 0L,
) {
  fun toTrack(): Track =
    Track(
      id = trackId.ifBlank { id },
      title = title,
      artistName = artistName,
      artistHandle = artistHandle,
      genre = genre,
      mood = "",
      durationSeconds = durationSeconds.toInt().coerceAtLeast(0),
      playCount = 0L,
      artworkUrl = artworkUrl,
      streamUrl = streamUrl,
    )
}

data class RecentPlay(
  val id: String = "",
  val trackId: String = "",
  val title: String = "",
  val artistName: String = "",
  val artistHandle: String = "",
  val genre: String = "",
  val artworkUrl: String = "",
  val streamUrl: String = "",
  val durationSeconds: Long = 0L,
  val playedAtMs: Long = 0L,
) {
  fun toTrack(): Track =
    Track(
      id = trackId.ifBlank { id },
      title = title,
      artistName = artistName,
      artistHandle = artistHandle,
      genre = genre,
      mood = "",
      durationSeconds = durationSeconds.toInt().coerceAtLeast(0),
      playCount = 0L,
      artworkUrl = artworkUrl,
      streamUrl = streamUrl,
    )
}

@Serializable
data class LibraryBackup(
  val version: Int = 1,
  val exportedAtMs: Long = 0L,
  val favorites: List<BackupTrack> = emptyList(),
  val playlists: List<BackupPlaylist> = emptyList(),
)

@Serializable
data class BackupPlaylist(
  val name: String,
  val description: String = "",
  val coverArtworkUrl: String = "",
  val tracks: List<BackupTrack> = emptyList(),
)

@Serializable
data class BackupTrack(
  val trackId: String,
  val title: String,
  val artistName: String,
  val artistHandle: String = "",
  val genre: String = "",
  val artworkUrl: String = "",
  val streamUrl: String,
  val durationSeconds: Long = 0L,
) {
  fun toTrack(): Track =
    Track(
      id = trackId,
      title = title,
      artistName = artistName,
      artistHandle = artistHandle,
      genre = genre,
      mood = "",
      durationSeconds = durationSeconds.toInt().coerceAtLeast(0),
      playCount = 0L,
      artworkUrl = artworkUrl,
      streamUrl = streamUrl,
    )
}

data class ImportSummary(
  val playlistsProcessed: Int,
  val tracksAdded: Int,
  val favoritesAdded: Int,
)

fun sanitizeTrackId(rawId: String): String =
  rawId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128).ifBlank { "track" }
