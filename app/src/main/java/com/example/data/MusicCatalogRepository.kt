package com.example.data

import android.util.Log
import com.example.model.EditorialMix
import com.example.model.MusicCategory
import com.example.model.MusicSource
import com.example.model.Track
import com.example.network.DeezerApiService
import com.example.network.DeezerTrackDto
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

class MusicCatalogRepository(
  private val deezerApi: DeezerApiService = createDefaultDeezerService(),
  private val audiusRepository: AudiusRepository = AudiusRepository(),
) {

  suspend fun fetchHomeSections(source: MusicSource): Result<HomeFeedData> =
    withContext(Dispatchers.IO) {
      if (source == MusicSource.FULL_INDIE) {
        return@withContext audiusRepository.fetchHomeSections()
      }
      try {
        coroutineScope {
          val chartsDeferred = async {
            runCatching { deezerApi.getChartTracks(limit = 25).data.mapNotNull { it.toDomain("Top Hits") } }
              .getOrDefault(emptyList())
          }
          val playlistsDeferred = async {
            runCatching { deezerApi.getChartPlaylists(limit = 10).data }
              .getOrDefault(emptyList())
          }
          val phonkDeferred = async {
            runCatching {
              deezerApi.searchTracks("kordhell dvrst interworld", limit = 12).data
                .ifEmpty { deezerApi.searchTracks("phonk", limit = 12).data }
                .mapNotNull { it.toDomain("Phonk") }
            }.getOrDefault(emptyList())
          }
          val funkDeferred = async {
            runCatching {
              deezerApi.searchTracks("brazilian funk", limit = 10).data
                .plus(deezerApi.searchTracks("daft punk bruno mars", limit = 6).data)
                .distinctBy { it.id }
                .mapNotNull { it.toDomain("Funk") }
            }.getOrDefault(emptyList())
          }
          val popDeferred = async {
            runCatching {
              deezerApi.searchTracks("the weeknd billie eilish bruno mars", limit = 12).data
                .mapNotNull { it.toDomain("Pop") }
            }.getOrDefault(emptyList())
          }

          val trending = chartsDeferred.await()
          val rawPlaylists = playlistsDeferred.await()
          val phonkHits = phonkDeferred.await()
          val funkHits = funkDeferred.await()
          val popHits = popDeferred.await()

          if (trending.isEmpty() && popHits.isEmpty() && phonkHits.isEmpty()) {
            Result.failure(IllegalStateException("Unable to load music charts right now."))
          } else {
            val editorialPlaylists =
              rawPlaylists
                .filter { !it.title.isNullOrBlank() && it.id > 0L }
                .map { dto ->
                  EditorialMix(
                    id = "dz_pl_${dto.id}",
                    title = dto.title.orEmpty().trim(),
                    subtitle =
                      listOfNotNull(
                        dto.user?.name?.takeIf { it.isNotBlank() },
                        dto.nbTracks?.let { "$it tracks" },
                      ).joinToString(" • ").ifBlank { "Chart Mix" },
                    artworkUrl = dto.pictureBig ?: dto.pictureMedium.orEmpty(),
                    deezerPlaylistId = dto.id,
                  )
                }

            val quickPicks = buildList {
              editorialPlaylists.take(3).forEach { add(it) }
              add(
                EditorialMix(
                  id = "mix_pop",
                  title = "Pop Anthems",
                  subtitle = "Global Pop Hits",
                  artworkUrl = popHits.firstOrNull()?.artworkUrl ?: trending.firstOrNull()?.artworkUrl.orEmpty(),
                  category = MusicCategory.POP,
                )
              )
              add(
                EditorialMix(
                  id = "mix_phonk",
                  title = "Phonk & Drift",
                  subtitle = "Top Phonk Hits",
                  artworkUrl = phonkHits.firstOrNull()?.artworkUrl.orEmpty(),
                  category = MusicCategory.PHONK,
                )
              )
              add(
                EditorialMix(
                  id = "mix_funk",
                  title = "Funk & Baile",
                  subtitle = "Groove & Brazilian Funk",
                  artworkUrl = funkHits.firstOrNull()?.artworkUrl.orEmpty(),
                  category = MusicCategory.FUNK,
                )
              )
            }.take(6)

            Result.success(
              HomeFeedData(
                trending = trending.ifEmpty { popHits },
                phonkSpotlight = phonkHits,
                funkSpotlight = funkHits,
                popSpotlight = popHits,
                quickPicks = quickPicks,
                editorialPlaylists = editorialPlaylists,
              )
            )
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Failed to load Deezer home feed", e)
        Result.failure(e)
      }
    }

  suspend fun fetchCategoryTracks(
    source: MusicSource,
    category: MusicCategory,
  ): Result<List<Track>> =
    withContext(Dispatchers.IO) {
      if (source == MusicSource.FULL_INDIE) {
        return@withContext audiusRepository.fetchCategoryTracks(category)
      }
      try {
        val tracks =
          when (category) {
            MusicCategory.ALL,
            MusicCategory.TOP_CHARTS ->
              deezerApi.getChartTracks(limit = 30).data.mapNotNull { it.toDomain("Top Hits") }
            else ->
              deezerApi.searchTracks(query = category.deezerQuery, limit = 30).data
                .mapNotNull { it.toDomain(category.label) }
          }
        Result.success(tracks.distinctBy { it.id })
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Failed to load category ${category.label}", e)
        Result.failure(e)
      }
    }

  suspend fun fetchMixTracks(
    source: MusicSource,
    mix: EditorialMix,
  ): Result<List<Track>> =
    withContext(Dispatchers.IO) {
      try {
        when {
          mix.deezerPlaylistId != null -> {
            val tracks =
              deezerApi.getPlaylistTracks(mix.deezerPlaylistId, limit = 35).data
                .mapNotNull { it.toDomain(mix.title) }
            Result.success(tracks)
          }
          mix.category != null -> fetchCategoryTracks(source, mix.category)
          else -> fetchCategoryTracks(source, MusicCategory.TOP_CHARTS)
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Failed to load mix ${mix.title}", e)
        Result.failure(e)
      }
    }

  suspend fun searchTracks(source: MusicSource, query: String): Result<List<Track>> =
    withContext(Dispatchers.IO) {
      if (source == MusicSource.FULL_INDIE) {
        return@withContext audiusRepository.searchTracks(query)
      }
      val trimmed = query.trim()
      if (trimmed.isEmpty()) return@withContext Result.success(emptyList())
      try {
        val tracks =
          deezerApi.searchTracks(query = trimmed, limit = 30).data
            .mapNotNull { it.toDomain("Top Hits") }
        Result.success(tracks)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Deezer search failed for '$trimmed'", e)
        Result.failure(e)
      }
    }

  suspend fun refreshTrackIfNeeded(track: Track): Track =
    withContext(Dispatchers.IO) {
      if (!track.id.startsWith("dz_")) return@withContext track
      val numericId = track.id.removePrefix("dz_").toLongOrNull() ?: return@withContext track
      runCatching {
        val dto = deezerApi.getTrack(numericId)
        val freshPreview = dto.preview?.trim().orEmpty()
        if (freshPreview.isNotBlank()) {
          track.copy(streamUrl = freshPreview)
        } else {
          track
        }
      }.getOrDefault(track)
    }

  private fun DeezerTrackDto.toDomain(genreLabel: String): Track? {
    if (id <= 0L) return null
    val previewUrl = preview?.trim().orEmpty()
    if (previewUrl.isBlank()) return null
    val resolvedTitle = title?.trim().orEmpty().ifBlank { titleShort?.trim().orEmpty() }
    if (resolvedTitle.isBlank()) return null
    val resolvedArtist = artist?.name?.trim()?.takeIf { it.isNotBlank() } ?: "Popular Artist"
    val artwork =
      album?.coverBig
        ?: album?.coverMedium
        ?: album?.coverXl
        ?: artist?.pictureMedium
        ?: ""
    return Track(
      id = "dz_$id",
      title = resolvedTitle,
      artistName = resolvedArtist,
      artistHandle = "",
      genre = genreLabel,
      mood = "",
      durationSeconds = (duration ?: 30).coerceAtLeast(30),
      playCount = (rank ?: 0L).coerceAtLeast(0L),
      artworkUrl = artwork,
      streamUrl = previewUrl,
      albumTitle = album?.title?.trim().orEmpty(),
    )
  }

  companion object {
    private const val TAG = "MusicCatalogRepo"

    fun createDefaultDeezerService(): DeezerApiService {
      val logging =
        HttpLoggingInterceptor().apply {
          level = HttpLoggingInterceptor.Level.BASIC
        }
      val client =
        OkHttpClient.Builder()
          .connectTimeout(15, TimeUnit.SECONDS)
          .readTimeout(20, TimeUnit.SECONDS)
          .addInterceptor(logging)
          .build()
      val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
      return Retrofit.Builder()
        .baseUrl("https://api.deezer.com/")
        .client(client)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(DeezerApiService::class.java)
    }
  }
}
