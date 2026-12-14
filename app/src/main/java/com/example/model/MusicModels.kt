package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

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

@Keep
@IgnoreExtraProperties
data class FavoriteTrack(
  @DocumentId val id: String = "",
  val userId: String = "",
  val trackId: String = "",
  val title: String = "",
  val artistName: String = "",
  val artistHandle: String = "",
  val genre: String = "",
  val artworkUrl: String = "",
  val streamUrl: String = "",
  val durationSeconds: Long = 0L,
  val createdAt: Timestamp? = null,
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

@Keep
@IgnoreExtraProperties
data class UserPlaylist(
  @DocumentId val id: String = "",
  val userId: String = "",
  val name: String = "",
  val description: String = "",
  val coverArtworkUrl: String = "",
  val trackCount: Long = 0L,
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PlaylistTrack(
  @DocumentId val id: String = "",
  val userId: String = "",
  val trackId: String = "",
  val title: String = "",
  val artistName: String = "",
  val artistHandle: String = "",
  val genre: String = "",
  val artworkUrl: String = "",
  val streamUrl: String = "",
  val durationSeconds: Long = 0L,
  val createdAt: Timestamp? = null,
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

@Keep
@IgnoreExtraProperties
data class RecentPlay(
  @DocumentId val id: String = "",
  val userId: String = "",
  val trackId: String = "",
  val title: String = "",
  val artistName: String = "",
  val artistHandle: String = "",
  val genre: String = "",
  val artworkUrl: String = "",
  val streamUrl: String = "",
  val durationSeconds: Long = 0L,
  val createdAt: Timestamp? = null,
  val playedAt: Timestamp? = null,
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

fun Track.toSnapshotPayload(userId: String): Map<String, Any> =
  mapOf(
    "userId" to userId,
    "trackId" to sanitizeTrackId(id),
    "title" to title.trim().take(200).ifBlank { "Untitled Track" },
    "artistName" to artistName.trim().take(150).ifBlank { "Unknown Artist" },
    "artistHandle" to artistHandle.trim().take(100),
    "genre" to genre.trim().take(80),
    "artworkUrl" to artworkUrl.trim().take(600),
    "streamUrl" to streamUrl.trim().take(600),
    "durationSeconds" to durationSeconds.coerceIn(0, 86400).toLong(),
    "createdAt" to FieldValue.serverTimestamp(),
  )

fun Track.toHistoryCreatePayload(userId: String): Map<String, Any> =
  toSnapshotPayload(userId) + mapOf("playedAt" to FieldValue.serverTimestamp())

fun Track.toHistoryUpdatePayload(): Map<String, Any> =
  mapOf(
    "title" to title.trim().take(200).ifBlank { "Untitled Track" },
    "artistName" to artistName.trim().take(150).ifBlank { "Unknown Artist" },
    "artistHandle" to artistHandle.trim().take(100),
    "genre" to genre.trim().take(80),
    "artworkUrl" to artworkUrl.trim().take(600),
    "streamUrl" to streamUrl.trim().take(600),
    "durationSeconds" to durationSeconds.coerceIn(0, 86400).toLong(),
    "playedAt" to FieldValue.serverTimestamp(),
  )

fun sanitizeTrackId(rawId: String): String =
  rawId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128).ifBlank { "track" }
