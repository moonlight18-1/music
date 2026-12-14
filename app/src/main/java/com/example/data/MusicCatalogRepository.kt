package com.example.data

import android.util.Log
import com.example.model.EditorialMix
import com.example.model.MusicCategory
import com.example.model.MusicSource
import com.example.model.Track
import com.example.network.DeezerApiService
import com.example.network.DeezerTrackDto
import com.example.network.YouTubeAudioExtractor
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
  private val youTubeExtractor: YouTubeAudioExtractor = YouTubeAudioExtractor(),
) {

  suspend fun fetchHomeSections(source: MusicSource): Result<HomeFeedData> =
    withContext(Dispatchers.IO) {
      if (source == MusicSource.YOUTUBE_MUSIC) {
        return@withContext fetchYouTubeHomeSections()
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
            fetchYouTubeHomeSections()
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
        fetchYouTubeHomeSections()
      }
    }

  private suspend fun fetchYouTubeHomeSections(): Result<HomeFeedData> =
    withContext(Dispatchers.IO) {
      try {
        coroutineScope {
          val trendingDeferred = async {
            runCatching {
              youTubeExtractor.searchMusicTracks(
                query = MusicCategory.TOP_CHARTS.searchQuery,
                genreLabel = "Top Hits",
                limit = 16,
              )
            }.getOrDefault(emptyList())
          }
          val popDeferred = async {
            runCatching {
              youTubeExtractor.searchMusicTracks(
                query = MusicCategory.POP.searchQuery,
                genreLabel = "Pop",
                limit = 12,
              )
            }.getOrDefault(emptyList())
          }
          val vpopDeferred = async {
            runCatching {
              youTubeExtractor.searchMusicTracks(
                query = MusicCategory.VPOP.searchQuery,
                genreLabel = "V-Pop",
                limit = 10,
              )
            }.getOrDefault(emptyList())
          }
          val phonkDeferred = async {
            runCatching {
              youTubeExtractor.searchMusicTracks(
                query = MusicCategory.PHONK.searchQuery,
                genreLabel = "Phonk",
                limit = 12,
              )
            }.getOrDefault(emptyList())
          }
          val funkDeferred = async {
            runCatching {
              youTubeExtractor.searchMusicTracks(
                query = MusicCategory.FUNK.searchQuery,
                genreLabel = "Funk",
                limit = 12,
              )
            }.getOrDefault(emptyList())
          }

          val trending = trendingDeferred.await()
          val popHits = popDeferred.await()
          val vpopHits = vpopDeferred.await()
          val phonkHits = phonkDeferred.await()
          val funkHits = funkDeferred.await()

          if (trending.isEmpty() && popHits.isEmpty() && phonkHits.isEmpty() && vpopHits.isEmpty()) {
            Result.failure(IllegalStateException("Unable to load YouTube Music right now."))
          } else {
            val editorialPlaylists =
              listOf(
                EditorialMix(
                  id = "yt_mix_top",
                  title = "Global Top 50",
                  subtitle = "Full Songs • Trending Now",
                  artworkUrl = trending.firstOrNull()?.artworkUrl.orEmpty(),
                  category = MusicCategory.TOP_CHARTS,
                ),
                EditorialMix(
                  id = "yt_mix_vpop",
                  title = "V-Pop Hot Hits",
                  subtitle = "Son Tung M-TP, Den, MONO...",
                  artworkUrl = vpopHits.firstOrNull()?.artworkUrl ?: trending.firstOrNull()?.artworkUrl.orEmpty(),
                  category = MusicCategory.VPOP,
                ),
                EditorialMix(
                  id = "yt_mix_kpop",
                  title = "K-Pop ON!",
                  subtitle = "BLACKPINK, aespa, NewJeans...",
                  artworkUrl = popHits.getOrNull(1)?.artworkUrl ?: popHits.firstOrNull()?.artworkUrl.orEmpty(),
                  category = MusicCategory.KPOP,
                ),
                EditorialMix(
                  id = "yt_mix_phonk",
                  title = "Phonk & Drift",
                  subtitle = "Kordhell, DVRST, Interworld",
                  artworkUrl = phonkHits.firstOrNull()?.artworkUrl.orEmpty(),
                  category = MusicCategory.PHONK,
                ),
                EditorialMix(
                  id = "yt_mix_funk",
                  title = "Funk & Baile",
                  subtitle = "Groove & Brazilian Funk",
                  artworkUrl = funkHits.firstOrNull()?.artworkUrl.orEmpty(),
                  category = MusicCategory.FUNK,
                ),
                EditorialMix(
                  id = "yt_mix_chill",
                  title = "Late Night Chill",
                  subtitle = "Lo-Fi & Focus Beats",
                  artworkUrl = trending.getOrNull(2)?.artworkUrl.orEmpty(),
                  category = MusicCategory.LO_FI,
                ),
              )

            Result.success(
              HomeFeedData(
                trending = trending.ifEmpty { popHits },
                phonkSpotlight = phonkHits,
                funkSpotlight = funkHits,
                popSpotlight = (popHits + vpopHits).distinctBy { it.id },
                quickPicks = editorialPlaylists.take(6),
                editorialPlaylists = editorialPlaylists,
              )
            )
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Failed to load YouTube Music home feed", e)
        Result.failure(e)
      }
    }

  suspend fun fetchCategoryTracks(
    source: MusicSource,
    category: MusicCategory,
  ): Result<List<Track>> =
    withContext(Dispatchers.IO) {
      if (source == MusicSource.YOUTUBE_MUSIC) {
        return@withContext runCatching {
          youTubeExtractor.searchMusicTracks(
            query = category.searchQuery,
            genreLabel = category.label,
            limit = 25,
          )
        }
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
      val trimmed = query.trim()
      if (trimmed.isEmpty()) return@withContext Result.success(emptyList())
      if (source == MusicSource.YOUTUBE_MUSIC) {
        return@withContext runCatching {
          youTubeExtractor.searchMusicTracks(
            query = trimmed,
            genreLabel = "YouTube Music",
            limit = 25,
          )
        }
      }
      try {
        val deezerTracks =
          deezerApi.searchTracks(query = trimmed, limit = 30).data
            .mapNotNull { it.toDomain("Top Hits") }
        if (deezerTracks.isNotEmpty()) {
          Result.success(deezerTracks)
        } else {
          val ytTracks =
            youTubeExtractor.searchMusicTracks(
              query = trimmed,
              genreLabel = "YouTube Music",
              limit = 20,
            )
          Result.success(ytTracks)
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Search failed for '$trimmed'", e)
        runCatching {
          youTubeExtractor.searchMusicTracks(query = trimmed, genreLabel = "YouTube Music", limit = 20)
        }
      }
    }

  suspend fun refreshTrackIfNeeded(track: Track): Track =
    withContext(Dispatchers.IO) {
      if (track.isFullResolved && !track.streamUrl.contains("youtube.com/watch")) {
        return@withContext track
      }

      if (track.isYouTubeTrack) {
        val target =
          if (track.streamUrl.contains("youtube.com") || track.streamUrl.contains("youtu.be")) {
            track.streamUrl
          } else {
            track.id.removePrefix("yt_")
          }
        val direct = youTubeExtractor.extractStreamByVideoIdOrUrl(track.id, target)
        if (direct != null) {
          return@withContext track.copy(
            streamUrl = direct.streamUrl,
            durationSeconds = direct.durationSeconds.takeIf { it > 0 } ?: track.durationSeconds,
            isFullResolved = true,
          )
        }
        val fallbackSearch =
          youTubeExtractor.resolveFullTrack(
            cacheKey = track.id,
            title = track.title,
            artist = track.artistName,
            expectedDurationSec = track.durationSeconds,
          )
        if (fallbackSearch != null) {
          return@withContext track.copy(
            streamUrl = fallbackSearch.streamUrl,
            durationSeconds = fallbackSearch.durationSeconds.takeIf { it > 0 } ?: track.durationSeconds,
            isFullResolved = true,
          )
        }
        return@withContext track
      }

      if (track.id.startsWith("dz_")) {
        val fullMatch =
          youTubeExtractor.resolveFullTrack(
            cacheKey = track.id,
            title = track.title,
            artist = track.artistName,
            expectedDurationSec = track.durationSeconds,
          )
        if (fullMatch != null) {
          return@withContext track.copy(
            streamUrl = fullMatch.streamUrl,
            durationSeconds = fullMatch.durationSeconds.takeIf { it > 0 } ?: track.durationSeconds,
            isFullResolved = true,
          )
        }

        val numericId = track.id.removePrefix("dz_").toLongOrNull() ?: return@withContext track
        return@withContext runCatching {
          val dto = deezerApi.getTrack(numericId)
          val freshPreview = dto.preview?.trim().orEmpty()
          if (freshPreview.isNotBlank()) {
            track.copy(streamUrl = freshPreview, isFullResolved = false)
          } else {
            track
          }
        }.getOrDefault(track)
      }

      track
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
      durationSeconds = (duration ?: 180).coerceAtLeast(30),
      playCount = (rank ?: 0L).coerceAtLeast(0L),
      artworkUrl = artwork,
      streamUrl = previewUrl,
      albumTitle = album?.title?.trim().orEmpty(),
      isFullResolved = false,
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
