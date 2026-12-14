package com.example.data

import android.util.Log
import com.example.model.MusicCategory
import com.example.model.Track
import com.example.network.AudiusApiService
import com.example.network.AudiusTrackDto
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory

class AudiusRepository(
  private val apiService: AudiusApiService = createDefaultApiService(),
) {
  private val nodeMutex = Mutex()
  @Volatile private var cachedHost: String? = null
  @Volatile private var lastHostFetchMs: Long = 0L

  suspend fun getActiveHost(): String {
    val now = System.currentTimeMillis()
    val current = cachedHost
    if (current != null && now - lastHostFetchMs < HOST_CACHE_TTL_MS) {
      return current
    }
    return nodeMutex.withLock {
      val recheck = cachedHost
      if (recheck != null && System.currentTimeMillis() - lastHostFetchMs < HOST_CACHE_TTL_MS) {
        return@withLock recheck
      }
      val resolved =
        try {
          val nodes = apiService.getDiscoveryNodes().data.filter { it.startsWith("https://") }
          nodes.firstOrNull()?.trimEnd('/') ?: FALLBACK_HOST
        } catch (e: CancellationException) {
          throw e
        } catch (e: Exception) {
          Log.w(TAG, "Discovery lookup failed, using fallback host", e)
          FALLBACK_HOST
        }
      cachedHost = resolved
      lastHostFetchMs = System.currentTimeMillis()
      resolved
    }
  }

  suspend fun fetchHomeSections(): Result<HomeFeedData> =
    withContext(Dispatchers.IO) {
      try {
        val host = getActiveHost()
        coroutineScope {
          val trendingDeferred = async {
            fetchTrendingWithFallback(host, genre = null, time = "week", limit = 20)
          }
          val phonkDeferred = async {
            fetchCategoryTracksInternal(host, MusicCategory.PHONK)
          }
          val funkDeferred = async {
            fetchCategoryTracksInternal(host, MusicCategory.FUNK)
          }
          val driftDeferred = async {
            fetchCategoryTracksInternal(host, MusicCategory.DRIFT_PHONK)
          }
          val results = awaitAll(trendingDeferred, phonkDeferred, funkDeferred, driftDeferred)
          val trending = results[0]
          val phonk = results[1]
          val funk = results[2]
          val drift = results[3]

          if (trending.isEmpty() && phonk.isEmpty() && funk.isEmpty()) {
            Result.failure(IllegalStateException("Unable to load tracks from Audius right now."))
          } else {
            Result.success(
              HomeFeedData(
                trending = trending,
                phonkSpotlight = (phonk + drift).distinctBy { it.id },
                funkSpotlight = funk,
              )
            )
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Failed to load home feed", e)
        Result.failure(e)
      }
    }

  suspend fun fetchCategoryTracks(category: MusicCategory): Result<List<Track>> =
    withContext(Dispatchers.IO) {
      try {
        val host = getActiveHost()
        val tracks = fetchCategoryTracksInternal(host, category)
        Result.success(tracks)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Failed to load category ${category.label}", e)
        Result.failure(e)
      }
    }

  suspend fun searchTracks(query: String): Result<List<Track>> =
    withContext(Dispatchers.IO) {
      val trimmed = query.trim()
      if (trimmed.isEmpty()) return@withContext Result.success(emptyList())
      try {
        val host = getActiveHost()
        val tracks = searchWithFallback(host, trimmed, limit = 30)
        Result.success(tracks)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Search failed for '$trimmed'", e)
        Result.failure(e)
      }
    }

  private suspend fun fetchCategoryTracksInternal(
    host: String,
    category: MusicCategory,
  ): List<Track> {
    if (category == MusicCategory.ALL) {
      return fetchTrendingWithFallback(host, genre = null, time = "week", limit = 30)
    }

    val byGenre =
      if (category.audiusGenre != null) {
        runCatching {
          fetchTrendingWithFallback(host, genre = category.audiusGenre, time = "week", limit = 20)
        }.getOrDefault(emptyList())
      } else {
        emptyList()
      }

    val bySearch =
      runCatching {
        searchWithFallback(host, category.searchQuery, limit = 25)
      }.getOrDefault(emptyList())

    return (byGenre + bySearch).distinctBy { it.id }
  }

  private suspend fun fetchTrendingWithFallback(
    host: String,
    genre: String?,
    time: String,
    limit: Int,
  ): List<Track> {
    return try {
      apiService
        .getTrendingTracks(fullUrl = "$host/v1/tracks/trending", genre = genre, time = time, limit = limit)
        .data
        .mapNotNull { it.toDomain(host) }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (host != FALLBACK_HOST) {
        cachedHost = FALLBACK_HOST
        apiService
          .getTrendingTracks(
            fullUrl = "$FALLBACK_HOST/v1/tracks/trending",
            genre = genre,
            time = time,
            limit = limit,
          )
          .data
          .mapNotNull { it.toDomain(FALLBACK_HOST) }
      } else {
        throw e
      }
    }
  }

  private suspend fun searchWithFallback(
    host: String,
    query: String,
    limit: Int,
  ): List<Track> {
    return try {
      apiService
        .searchTracks(fullUrl = "$host/v1/tracks/search", query = query, limit = limit)
        .data
        .mapNotNull { it.toDomain(host) }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      if (host != FALLBACK_HOST) {
        cachedHost = FALLBACK_HOST
        apiService
          .searchTracks(
            fullUrl = "$FALLBACK_HOST/v1/tracks/search",
            query = query,
            limit = limit,
          )
          .data
          .mapNotNull { it.toDomain(FALLBACK_HOST) }
      } else {
        throw e
      }
    }
  }

  private fun AudiusTrackDto.toDomain(host: String): Track? {
    if (id.isBlank()) return null
    if (isStreamable == false) return null
    val resolvedTitle = title?.trim().orEmpty()
    if (resolvedTitle.isBlank()) return null
    val resolvedArtwork =
      artwork?.medium
        ?: artwork?.large
        ?: artwork?.small
        ?: ""
    val artistDisplay = user?.name?.trim()?.takeIf { it.isNotBlank() } ?: "Audius Artist"
    val handle = user?.handle?.trim().orEmpty()
    return Track(
      id = id,
      title = resolvedTitle,
      artistName = artistDisplay,
      artistHandle = handle,
      genre = genre?.trim().orEmpty().ifBlank { "Electronic" },
      mood = mood?.trim().orEmpty(),
      durationSeconds = (duration ?: 0).coerceAtLeast(0),
      playCount = (playCount ?: 0L).coerceAtLeast(0L),
      artworkUrl = resolvedArtwork,
      streamUrl = "$host/v1/tracks/$id/stream?app_name=SoundPulse",
    )
  }

  companion object {
    private const val TAG = "AudiusRepository"
    private const val FALLBACK_HOST = "https://api.audius.co"
    private const val HOST_CACHE_TTL_MS = 10 * 60 * 1000L

    fun createDefaultApiService(): AudiusApiService {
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
        .baseUrl("https://api.audius.co/")
        .client(client)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(AudiusApiService::class.java)
    }
  }
}

data class HomeFeedData(
  val trending: List<Track> = emptyList(),
  val phonkSpotlight: List<Track> = emptyList(),
  val funkSpotlight: List<Track> = emptyList(),
  val popSpotlight: List<Track> = emptyList(),
  val quickPicks: List<com.example.model.EditorialMix> = emptyList(),
  val editorialPlaylists: List<com.example.model.EditorialMix> = emptyList(),
)
