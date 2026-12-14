package com.example.network

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

@JsonClass(generateAdapter = true)
data class DeezerTracksResponse(
  val data: List<DeezerTrackDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class DeezerPlaylistsResponse(
  val data: List<DeezerPlaylistDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class DeezerTrackDto(
  val id: Long = 0L,
  val title: String? = null,
  @Json(name = "title_short") val titleShort: String? = null,
  val duration: Int? = null,
  val rank: Long? = null,
  val preview: String? = null,
  val artist: DeezerArtistDto? = null,
  val album: DeezerAlbumDto? = null,
)

@JsonClass(generateAdapter = true)
data class DeezerArtistDto(
  val id: Long = 0L,
  val name: String? = null,
  @Json(name = "picture_medium") val pictureMedium: String? = null,
)

@JsonClass(generateAdapter = true)
data class DeezerAlbumDto(
  val id: Long = 0L,
  val title: String? = null,
  @Json(name = "cover_medium") val coverMedium: String? = null,
  @Json(name = "cover_big") val coverBig: String? = null,
  @Json(name = "cover_xl") val coverXl: String? = null,
)

@JsonClass(generateAdapter = true)
data class DeezerPlaylistDto(
  val id: Long = 0L,
  val title: String? = null,
  @Json(name = "nb_tracks") val nbTracks: Int? = null,
  @Json(name = "picture_medium") val pictureMedium: String? = null,
  @Json(name = "picture_big") val pictureBig: String? = null,
  val user: DeezerPlaylistUserDto? = null,
)

@JsonClass(generateAdapter = true)
data class DeezerPlaylistUserDto(
  val name: String? = null,
)

interface DeezerApiService {
  @GET("chart/0/tracks")
  suspend fun getChartTracks(@Query("limit") limit: Int = 25): DeezerTracksResponse

  @GET("chart/0/playlists")
  suspend fun getChartPlaylists(@Query("limit") limit: Int = 12): DeezerPlaylistsResponse

  @GET("playlist/{playlistId}/tracks")
  suspend fun getPlaylistTracks(
    @Path("playlistId") playlistId: Long,
    @Query("limit") limit: Int = 30,
  ): DeezerTracksResponse

  @GET("search/track")
  suspend fun searchTracks(
    @Query("q") query: String,
    @Query("limit") limit: Int = 25,
  ): DeezerTracksResponse

  @GET("track/{trackId}")
  suspend fun getTrack(@Path("trackId") trackId: Long): DeezerTrackDto
}
