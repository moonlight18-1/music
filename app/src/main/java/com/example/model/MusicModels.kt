package com.example.model

import kotlinx.serialization.Serializable

enum class MusicSource(val label: String, val badge: String) {
  TOP_HITS("Top Charts", "Full Audio"),
  YOUTUBE_MUSIC("YT Music", "Full Audio"),
}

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
  val albumTitle: String = "",
  val isFullResolved: Boolean = false,
) {
  val isPreviewTrack: Boolean
    get() = !isFullResolved && streamUrl.contains("dzcdn.net")

  val isYouTubeTrack: Boolean
    get() =
      id.startsWith("yt_") ||
        streamUrl.contains("youtube.com") ||
        streamUrl.contains("youtu.be")

  val needsAudioResolution: Boolean
    get() = !isFullResolved && (id.startsWith("dz_") || isYouTubeTrack)
}

data class EditorialMix(
  val id: String,
  val title: String,
  val subtitle: String,
  val artworkUrl: String,
  val deezerPlaylistId: Long? = null,
  val category: MusicCategory? = null,
)

enum class MusicCategory(
  val label: String,
  val audiusGenre: String?,
  val searchQuery: String,
  val deezerQuery: String,
  val tagline: String,
) {
  ALL("All", null, "top hits 2025 official audio", "top hits", "Global Trending"),
  TOP_CHARTS("Charts", null, "top global songs billboard hot 100 audio", "top hits 2025", "Global Top 50"),
  POP("Pop", "Pop", "the weeknd billie eilish bruno mars taylor swift official audio", "the weeknd bruno mars taylor swift billie eilish", "Biggest Pop Hits"),
  HIP_HOP("Hip-Hop", "Hip-Hop/Rap", "kendrick lamar travis scott drake metro boomin audio", "kendrick lamar drake travis scott metro boomin", "Rap & Trap"),
  VPOP("V-Pop", null, "son tung mtp den vau mono tlinh nhac tre hay nhat", "son tung mtp den vau mono hoang thuy linh", "Vietnamese Hits"),
  KPOP("K-Pop", null, "blackpink aespa newjeans jungkook bts official audio", "blackpink bts aespa newjeans jungkook", "K-Pop Rising"),
  PHONK("Phonk", "Phonk", "kordhell dvrst interworld hensonn phonk audio", "kordhell dvrst interworld hensonn phonk", "Bass & Drift"),
  DRIFT_PHONK("Drift Phonk", null, "dvrst sxmpra pharmacyst drift phonk", "dvrst sxmpra pharmacyst drift phonk", "High-BPM Street"),
  BRAZILIAN_PHONK("Brazilian Phonk", null, "brazilian phonk bibi fogosa montage", "brazilian phonk bibi babydoll dj", "Baile Distortion"),
  FUNK("Funk", "Funk", "daft punk bruno mars mark ronson funk audio", "daft punk bruno mars uptown funk", "Groove & Bounce"),
  ELECTRO_FUNK("Electro Funk", null, "electro funk kaytranada chromeo audio", "electro funk kaytranada chromeo", "Synth Basslines"),
  BRAZILIAN_FUNK("Brazilian Funk", null, "brazilian funk anitta funk carioca", "anitta mc kevinho brazilian funk", "Mandelao & Baile"),
  ELECTRONIC("EDM", "Electronic", "calvin harris david guetta martin garrix alan walker audio", "calvin harris david guetta fred again martin garrix", "Club & Festival"),
  SYNTHWAVE("Synthwave", null, "kavinsky the midnight synthwave audio", "kavinsky the midnight synthwave", "Neon Midnight"),
  LO_FI("Chill", "Lo-Fi", "lofi chill beats study relax music", "lofi chillhop sleep study", "Focus & Relax"),
  ROCK("Rock", "Rock", "linkin park imagine dragons arctic monkeys audio", "arctic monkeys imagine dragons linkin park", "Rock Anthems"),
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
