package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.LocalLibraryRepository
import com.example.data.local.SoundPulseDatabase
import com.example.model.Track
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalLibraryRepositoryTest {
  private lateinit var db: SoundPulseDatabase
  private lateinit var repository: LocalLibraryRepository

  private val sampleTrack =
    Track(
      id = "track-101",
      title = "Midnight Drift",
      artistName = "DJ Pulse",
      artistHandle = "djpulse",
      genre = "Phonk",
      mood = "Energetic",
      durationSeconds = 185,
      playCount = 1200L,
      artworkUrl = "https://example.com/art.jpg",
      streamUrl = "https://api.audius.co/v1/tracks/track-101/stream?app_name=SoundPulse",
    )

  @Before
  fun setup() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    db =
      Room.inMemoryDatabaseBuilder(context, SoundPulseDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    repository = LocalLibraryRepository(db.libraryDao())
  }

  @After
  fun teardown() {
    db.close()
  }

  @Test
  fun exportAndImportBackup_roundTripsPlaylistsAndFavorites() = runTest {
    val liked = repository.toggleFavorite(sampleTrack, currentlyLiked = false).getOrThrow()
    assertTrue(liked)

    val playlistId = repository.createPlaylist("Night Mix", "Favorite beats").getOrThrow()
    val added = repository.addTrackToPlaylist(playlistId, sampleTrack).getOrThrow()
    assertTrue(added)

    val exportedJson = repository.exportBackupJson().getOrThrow()

    db.clearAllTables()
    assertEquals(0, repository.observeFavorites().first().size)
    assertEquals(0, repository.observePlaylists().first().size)

    val summary = repository.importBackupJson(exportedJson).getOrThrow()
    assertEquals(1, summary.playlistsProcessed)
    assertEquals(1, summary.tracksAdded)
    assertEquals(1, summary.favoritesAdded)

    val restoredPlaylists = repository.observePlaylists().first()
    assertEquals(1, restoredPlaylists.size)
    assertEquals("Night Mix", restoredPlaylists.first().name)
    assertEquals(1L, restoredPlaylists.first().trackCount)
    assertEquals(1, repository.observeFavorites().first().size)
  }
}
