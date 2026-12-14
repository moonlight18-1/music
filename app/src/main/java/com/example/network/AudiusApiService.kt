package com.example.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import retrofit2.http.Url

@JsonClass(generateAdapter = true)
data class AudiusDiscoveryResponse(
  val data: List<String> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class AudiusTracksResponse(
  val data: List<AudiusTrackDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class AudiusTrackDto(
  val id: String = "",
  val title: String? = null,
  val genre: String? = null,
  val mood: String? = null,
  val duration: Int? = null,
  @Json(name = "play_count") val playCount: Long? = null,
  @Json(name = "is_streamable") val isStreamable: Boolean? = true,
  val artwork: AudiusArtworkDto? = null,
  val user: AudiusUserDto? = null,
)

@JsonClass(generateAdapter = true)
data class AudiusArtworkDto(
  @Json(name = "150x150") val small: String? = null,
  @Json(name = "480x480") val medium: String? = null,
  @Json(name = "1000x1000") val large: String? = null,
)

@JsonClass(generateAdapter = true)
data class AudiusUserDto(
  val id: String = "",
  val name: String? = null,
  val handle: String? = null,
  @Json(name = "is_verified") val verified: Boolean? = null,
)

interface AudiusApiService {
  @GET
  suspend fun getDiscoveryNodes(@Url url: String = "https://api.audius.co"): AudiusDiscoveryResponse

  @GET
  suspend fun getTrendingTracks(
    @Url fullUrl: String,
    @Query("genre") genre: String? = null,
    @Query("time") time: String = "week",
    @Query("limit") limit: Int = 25,
    @Query("app_name") appName: String = "SoundPulse",
  ): AudiusTracksResponse

  @GET
  suspend fun searchTracks(
    @Url fullUrl: String,
    @Query("query") query: String,
    @Query("limit") limit: Int = 25,
    @Query("app_name") appName: String = "SoundPulse",
  ): AudiusTracksResponse

  @GET("v1/tracks/{trackId}")
  suspend fun getTrack(
    @Path("trackId") trackId: String,
    @Query("app_name") appName: String = "SoundPulse",
  ): AudiusTracksResponse
}
