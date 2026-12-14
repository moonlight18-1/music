package com.example.network

import android.util.Log
import com.example.model.Track
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem

data class ResolvedAudioResult(
  val streamUrl: String,
  val durationSeconds: Int,
  val videoUrl: String,
)

class YouTubeAudioExtractor {

  private data class CachedAudio(
    val result: ResolvedAudioResult,
    val cachedAtMs: Long,
  )

  private val streamCache = ConcurrentHashMap<String, CachedAudio>()

  suspend fun searchMusicTracks(
    query: String,
    genreLabel: String = "YouTube Music",
    preferMusicFilter: Boolean = true,
    limit: Int = 25,
  ): List<Track> =
    withContext(Dispatchers.IO) {
      val trimmed = query.trim()
      if (trimmed.isEmpty()) return@withContext emptyList()
      ensureInitialized()

      val musicItems =
        if (preferMusicFilter) {
          runCatching { searchItems(trimmed, useMusicSongsFilter = true) }.getOrDefault(emptyList())
        } else {
          emptyList()
        }

      val combinedItems =
        if (musicItems.size >= 6) {
          musicItems
        } else {
          val generalItems = runCatching { searchItems(trimmed, useMusicSongsFilter = false) }.getOrDefault(emptyList())
          (musicItems + generalItems).distinctBy { it.url }
        }

      combinedItems
        .filter { item ->
          val dur = item.duration
          (dur <= 0L || dur in 45L..1200L) && !isLikelyNonSong(item.name.orEmpty())
        }
        .take(limit)
        .mapNotNull { item -> item.toDomainTrack(genreLabel) }
    }

  suspend fun resolveFullTrack(
    cacheKey: String,
    title: String,
    artist: String,
    expectedDurationSec: Int,
  ): ResolvedAudioResult? =
    withContext(Dispatchers.IO) {
      getCached(cacheKey)?.let { return@withContext it }
      ensureInitialized()

      val cleanTitle = cleanQueryPart(title)
      val cleanArtist = cleanQueryPart(artist)
      val searchQuery = "$cleanTitle $cleanArtist".trim()
      if (searchQuery.isBlank()) return@withContext null

      val candidates =
        runCatching { searchItems(searchQuery, useMusicSongsFilter = true) }
          .getOrDefault(emptyList())
          .ifEmpty {
            runCatching { searchItems("$searchQuery official audio", useMusicSongsFilter = false) }
              .getOrDefault(emptyList())
          }

      val ranked = rankCandidates(candidates, title = cleanTitle, expectedDurationSec = expectedDurationSec)
      for (candidate in ranked.take(3)) {
        val extracted = extractStreamFromVideoUrl(candidate.url)
        if (extracted != null) {
          streamCache[cacheKey] = CachedAudio(extracted, System.currentTimeMillis())
          return@withContext extracted
        }
      }
      null
    }

  suspend fun extractStreamByVideoIdOrUrl(
    cacheKey: String,
    videoUrlOrId: String,
  ): ResolvedAudioResult? =
    withContext(Dispatchers.IO) {
      getCached(cacheKey)?.let { return@withContext it }
      ensureInitialized()

      val targetUrl =
        if (videoUrlOrId.startsWith("http")) videoUrlOrId
        else "https://www.youtube.com/watch?v=$videoUrlOrId"

      val extracted = extractStreamFromVideoUrl(targetUrl) ?: return@withContext null
      streamCache[cacheKey] = CachedAudio(extracted, System.currentTimeMillis())
      extracted
    }

  private fun getCached(key: String): ResolvedAudioResult? {
    val cached = streamCache[key] ?: return null
    return if (System.currentTimeMillis() - cached.cachedAtMs < CACHE_TTL_MS) {
      cached.result
    } else {
      streamCache.remove(key)
      null
    }
  }

  private fun searchItems(query: String, useMusicSongsFilter: Boolean): List<StreamInfoItem> {
    val yt = ServiceList.YouTube
    val extractor =
      if (useMusicSongsFilter) {
        val handler =
          yt.searchQHFactory.fromQuery(
            query,
            listOf(YoutubeSearchQueryHandlerFactory.MUSIC_SONGS),
            "",
          )
        yt.getSearchExtractor(handler)
      } else {
        yt.getSearchExtractor(query)
      }
    extractor.fetchPage()
    return extractor.initialPage.items.filterIsInstance<StreamInfoItem>()
  }

  private fun extractStreamFromVideoUrl(videoUrl: String): ResolvedAudioResult? {
    return try {
      val info = StreamInfo.getInfo(ServiceList.YouTube, videoUrl)
      val bestAudio = pickBestAudioStream(info.audioStreams)
      val fallbackMuxed =
        if (bestAudio == null) {
          info.videoStreams
            .filter {
              it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP &&
                !it.content.isNullOrBlank()
            }
            .minByOrNull { it.resolution?.filter(Char::isDigit)?.toIntOrNull() ?: 9999 }
            ?.content
        } else {
          null
        }
      val streamUrl = bestAudio?.content?.takeIf { it.isNotBlank() } ?: fallbackMuxed
      if (streamUrl.isNullOrBlank()) return null

      ResolvedAudioResult(
        streamUrl = streamUrl,
        durationSeconds = info.duration.toInt().coerceAtLeast(0),
        videoUrl = videoUrl,
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(TAG, "Stream extraction failed for $videoUrl: ${e.message}")
      null
    }
  }

  private fun pickBestAudioStream(streams: List<AudioStream>): AudioStream? {
    if (streams.isEmpty()) return null
    val progressive =
      streams.filter {
        it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && !it.content.isNullOrBlank()
      }
    val pool = progressive.ifEmpty { streams.filter { !it.content.isNullOrBlank() } }
    return pool.maxWithOrNull(
      compareBy<AudioStream> { stream ->
        val fmtName = stream.format?.name?.uppercase().orEmpty()
        val codec = stream.codec.orEmpty().lowercase()
        when {
          fmtName.contains("M4A") || fmtName.contains("MPEG_4") || codec.contains("mp4a") -> 3
          fmtName.contains("WEBMA") || codec.contains("opus") -> 2
          else -> 1
        }
      }.thenBy { it.averageBitrate }
    )
  }

  private fun rankCandidates(
    items: List<StreamInfoItem>,
    title: String,
    expectedDurationSec: Int,
  ): List<StreamInfoItem> {
    val lowerTitle = title.lowercase()
    return items
      .filter { item ->
        val url = item.url.orEmpty()
        val dur = item.duration
        url.isNotBlank() && (dur <= 0L || dur in 45L..900L)
      }
      .sortedByDescending { item ->
        val name = item.name.orEmpty().lowercase()
        var score = 0
        if (!isLikelyNonSong(name)) score += 40
        if (name.contains(lowerTitle)) score += 30
        if (name.contains("official audio") || name.contains("lyrics")) score += 10
        if (name.contains("live") && !lowerTitle.contains("live")) score -= 25
        if (name.contains("cover") && !lowerTitle.contains("cover")) score -= 25
        if (name.contains("slowed") && !lowerTitle.contains("slowed")) score -= 20
        if (name.contains("sped up") && !lowerTitle.contains("sped up")) score -= 20
        if (expectedDurationSec > 45 && item.duration > 0L) {
          val diff = abs(item.duration.toInt() - expectedDurationSec)
          score += when {
            diff <= 5 -> 35
            diff <= 15 -> 25
            diff <= 30 -> 10
            else -> -15
          }
        }
        score
      }
  }

  private fun isLikelyNonSong(title: String): Boolean {
    val lower = title.lowercase()
    return lower.contains("#shorts") ||
      lower.contains("reaction") ||
      lower.contains("teaser") ||
      lower.contains("trailer") ||
      lower.contains("tutorial") ||
      lower.contains("1 hour") ||
      lower.contains("10 hours")
  }

  private fun cleanQueryPart(raw: String): String =
    raw
      .replace(Regex("\\(feat\\..*?\\)", RegexOption.IGNORE_CASE), "")
      .replace(Regex("\\(with .*?\\)", RegexOption.IGNORE_CASE), "")
      .replace(Regex("\\s+"), " ")
      .trim()

  private fun StreamInfoItem.toDomainTrack(genreLabel: String): Track? {
    val videoUrl = url?.trim().orEmpty()
    if (videoUrl.isBlank()) return null
    val videoId = extractYouTubeVideoId(videoUrl) ?: videoUrl.hashCode().toUInt().toString(16)
    val cleanTitle = name?.trim().orEmpty()
    if (cleanTitle.isBlank()) return null
    val cleanArtist =
      uploaderName
        ?.removeSuffix(" - Topic")
        ?.trim()
        ?.takeIf { it.isNotBlank() }
        ?: "SoundPulse Artist"
    val artwork = thumbnails.maxByOrNull { it.height }?.url.orEmpty()
    return Track(
      id = "yt_$videoId",
      title = cleanTitle,
      artistName = cleanArtist,
      artistHandle = "",
      genre = genreLabel,
      mood = "",
      durationSeconds = duration.toInt().coerceAtLeast(0),
      playCount = viewCount.coerceAtLeast(0L),
      artworkUrl = artwork,
      streamUrl = videoUrl,
      albumTitle = genreLabel,
      isFullResolved = false,
    )
  }

  private fun extractYouTubeVideoId(url: String): String? {
    val regex = Regex("(?:v=|youtu\\.be/|shorts/)([A-Za-z0-9_-]{6,})")
    return regex.find(url)?.groupValues?.getOrNull(1)
  }

  private class OkHttpNewPipeDownloader(
    private val client: OkHttpClient,
  ) : Downloader() {

    @Throws(IOException::class, ReCaptchaException::class)
    override fun execute(request: Request): Response {
      val method = request.httpMethod()
      val url = request.url()
      val headersBuilder = Headers.Builder()
      request.headers().forEach { (key, values) ->
        values.forEach { value -> headersBuilder.add(key, value) }
      }
      if (headersBuilder["User-Agent"] == null) {
        headersBuilder.add("User-Agent", USER_AGENT)
      }

      val data = request.dataToSend()
      val body =
        when {
          data != null -> data.toRequestBody(null)
          method == "POST" || method == "PUT" || method == "PATCH" -> ByteArray(0).toRequestBody(null)
          else -> null
        }

      val okRequest =
        okhttp3.Request.Builder()
          .url(url)
          .headers(headersBuilder.build())
          .method(method, body)
          .build()

      client.newCall(okRequest).execute().use { response ->
        val latestUrl = response.request.url.toString()
        if (response.code == 429) {
          throw ReCaptchaException("reCaptcha Challenge requested", latestUrl)
        }
        val bodyStr = response.body?.string().orEmpty()
        return Response(
          response.code,
          response.message,
          response.headers.toMultimap(),
          bodyStr,
          latestUrl,
        )
      }
    }
  }

  companion object {
    private const val TAG = "YouTubeAudioExtractor"
    private const val CACHE_TTL_MS = 20 * 60 * 1000L
    private const val USER_AGENT =
      "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    @Volatile private var initialized = false
    private val initLock = Any()

    fun ensureInitialized() {
      if (initialized) return
      synchronized(initLock) {
        if (initialized) return
        val client =
          OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
        NewPipe.init(OkHttpNewPipeDownloader(client), Localization.DEFAULT)
        initialized = true
      }
    }
  }
}
