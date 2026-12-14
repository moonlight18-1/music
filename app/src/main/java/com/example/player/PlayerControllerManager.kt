package com.example.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.model.Track
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlayerUiState(
  val currentTrack: Track? = null,
  val queue: List<Track> = emptyList(),
  val currentIndex: Int = -1,
  val isPlaying: Boolean = false,
  val isBuffering: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val shuffleEnabled: Boolean = false,
  val repeatMode: Int = Player.REPEAT_MODE_OFF,
  val errorMessage: String? = null,
)

class PlayerControllerManager(
  context: Context,
  private val onTrackChanged: (Track) -> Unit = {},
  private val resolveTrack: suspend (Track) -> Track = { it },
) {
  private val appContext = context.applicationContext
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val _uiState = MutableStateFlow(PlayerUiState())
  val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

  private var controllerFuture: ListenableFuture<MediaController>? = null
  private var controller: MediaController? = null
  private var progressJob: Job? = null
  private var lastReportedTrackId: String? = null
  private var pendingAction: ((MediaController) -> Unit)? = null

  private val playerListener =
    object : Player.Listener {
      override fun onIsPlayingChanged(isPlaying: Boolean) {
        syncStateFromController()
        if (isPlaying) startProgressLoop() else stopProgressLoop()
      }

      override fun onPlaybackStateChanged(playbackState: Int) {
        syncStateFromController()
      }

      override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        syncStateFromController()
        val track = mediaItem?.toTrackOrNull()
        if (track != null && track.id != lastReportedTrackId) {
          lastReportedTrackId = track.id
          onTrackChanged(track)
        }
      }

      override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
        syncStateFromController()
      }

      override fun onRepeatModeChanged(repeatMode: Int) {
        syncStateFromController()
      }

      override fun onPlayerError(error: PlaybackException) {
        _uiState.update {
          it.copy(
            isBuffering = false,
            isPlaying = false,
            errorMessage = error.localizedMessage ?: "Audio stream failed to load.",
          )
        }
      }
    }

  fun connect() {
    if (controllerFuture != null) return
    val sessionToken = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
    val future = MediaController.Builder(appContext, sessionToken).buildAsync()
    controllerFuture = future
    future.addListener(
      {
        runCatching { future.get() }
          .onSuccess { mediaController ->
            controller = mediaController
            mediaController.addListener(playerListener)
            syncStateFromController()
            if (mediaController.isPlaying) {
              startProgressLoop()
            }
            pendingAction?.let { action ->
              pendingAction = null
              action(mediaController)
            }
          }
      },
      ContextCompat.getMainExecutor(appContext),
    )
  }

  fun playQueue(tracks: List<Track>, startIndex: Int = 0) {
    if (tracks.isEmpty()) return
    val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
    val selectedTrack = tracks[safeIndex]
    lastReportedTrackId = selectedTrack.id
    onTrackChanged(selectedTrack)
    _uiState.update { it.copy(errorMessage = null, isBuffering = true) }

    scope.launch {
      val refreshedStart = runCatching { resolveTrack(selectedTrack) }.getOrDefault(selectedTrack)
      val updatedTracks =
        tracks.mapIndexed { idx, track ->
          if (idx == safeIndex) refreshedStart else track
        }
      val items = updatedTracks.map { it.toMediaItem() }
      withController { mediaController ->
        mediaController.setMediaItems(items, safeIndex, 0L)
        mediaController.prepare()
        mediaController.play()
        syncStateFromController()
      }
    }
  }

  fun togglePlayPause() {
    withController { mediaController ->
      if (mediaController.isPlaying) {
        mediaController.pause()
      } else {
        if (mediaController.playbackState == Player.STATE_IDLE && mediaController.mediaItemCount > 0) {
          mediaController.prepare()
        }
        mediaController.play()
      }
    }
  }

  fun seekTo(positionMs: Long) {
    withController { mediaController ->
      mediaController.seekTo(positionMs.coerceAtLeast(0L))
      _uiState.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }
  }

  fun skipNext() {
    withController { mediaController ->
      if (mediaController.hasNextMediaItem()) {
        mediaController.seekToNextMediaItem()
        mediaController.play()
      }
    }
  }

  fun skipPrevious() {
    withController { mediaController ->
      if (mediaController.currentPosition > 3000L || !mediaController.hasPreviousMediaItem()) {
        mediaController.seekTo(0L)
      } else {
        mediaController.seekToPreviousMediaItem()
        mediaController.play()
      }
    }
  }

  fun skipToQueueIndex(index: Int) {
    withController { mediaController ->
      if (index in 0 until mediaController.mediaItemCount) {
        mediaController.seekToDefaultPosition(index)
        mediaController.play()
      }
    }
  }

  fun toggleShuffle() {
    withController { mediaController ->
      mediaController.shuffleModeEnabled = !mediaController.shuffleModeEnabled
      syncStateFromController()
    }
  }

  fun cycleRepeatMode() {
    withController { mediaController ->
      val next =
        when (mediaController.repeatMode) {
          Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
          Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
          else -> Player.REPEAT_MODE_OFF
        }
      mediaController.repeatMode = next
      syncStateFromController()
    }
  }

  fun clearError() {
    _uiState.update { it.copy(errorMessage = null) }
  }

  fun disconnect() {
    stopProgressLoop()
    controller?.removeListener(playerListener)
    controller = null
    controllerFuture?.let { MediaController.releaseFuture(it) }
    controllerFuture = null
    scope.cancel()
  }

  private fun withController(action: (MediaController) -> Unit) {
    val active = controller
    if (active != null) {
      action(active)
    } else {
      pendingAction = action
      connect()
    }
  }

  private fun syncStateFromController() {
    val mediaController = controller ?: return
    val count = mediaController.mediaItemCount
    val queue = buildList {
      for (i in 0 until count) {
        mediaController.getMediaItemAt(i).toTrackOrNull()?.let { add(it) }
      }
    }
    val currentTrack = mediaController.currentMediaItem?.toTrackOrNull()
    val rawDuration = mediaController.duration
    val resolvedDuration =
      if (rawDuration > 0L) rawDuration
      else (currentTrack?.durationSeconds ?: 0).toLong() * 1000L

    _uiState.update { prev ->
      prev.copy(
        currentTrack = currentTrack,
        queue = queue,
        currentIndex = mediaController.currentMediaItemIndex,
        isPlaying = mediaController.isPlaying,
        isBuffering = mediaController.playbackState == Player.STATE_BUFFERING,
        positionMs = mediaController.currentPosition.coerceAtLeast(0L),
        durationMs = resolvedDuration.coerceAtLeast(0L),
        shuffleEnabled = mediaController.shuffleModeEnabled,
        repeatMode = mediaController.repeatMode,
      )
    }
  }

  private fun startProgressLoop() {
    if (progressJob?.isActive == true) return
    progressJob =
      scope.launch {
        while (isActive) {
          val mediaController = controller
          if (mediaController != null) {
            _uiState.update {
              val dur = mediaController.duration
              it.copy(
                positionMs = mediaController.currentPosition.coerceAtLeast(0L),
                durationMs = if (dur > 0L) dur else it.durationMs,
              )
            }
          }
          delay(250L)
        }
      }
  }

  private fun stopProgressLoop() {
    progressJob?.cancel()
    progressJob = null
  }

  private fun Track.toMediaItem(): MediaItem {
    val extras =
      Bundle().apply {
        putString(KEY_ID, id)
        putString(KEY_TITLE, title)
        putString(KEY_ARTIST, artistName)
        putString(KEY_HANDLE, artistHandle)
        putString(KEY_GENRE, genre)
        putString(KEY_ARTWORK, artworkUrl)
        putString(KEY_STREAM, streamUrl)
        putInt(KEY_DURATION, durationSeconds)
      }
    val metadata =
      MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artistName)
        .setGenre(genre)
        .apply {
          if (artworkUrl.isNotBlank()) {
            setArtworkUri(Uri.parse(artworkUrl))
          }
        }
        .setExtras(extras)
        .build()

    return MediaItem.Builder()
      .setMediaId(id)
      .setUri(streamUrl)
      .setMediaMetadata(metadata)
      .build()
  }

  private fun MediaItem.toTrackOrNull(): Track? {
    val extras = mediaMetadata.extras
    val resolvedId = extras?.getString(KEY_ID) ?: mediaId
    if (resolvedId.isBlank()) return null
    val stream = extras?.getString(KEY_STREAM) ?: localConfiguration?.uri?.toString().orEmpty()
    return Track(
      id = resolvedId,
      title = extras?.getString(KEY_TITLE) ?: mediaMetadata.title?.toString().orEmpty(),
      artistName = extras?.getString(KEY_ARTIST) ?: mediaMetadata.artist?.toString().orEmpty(),
      artistHandle = extras?.getString(KEY_HANDLE).orEmpty(),
      genre = extras?.getString(KEY_GENRE) ?: mediaMetadata.genre?.toString().orEmpty(),
      mood = "",
      durationSeconds = extras?.getInt(KEY_DURATION) ?: 0,
      playCount = 0L,
      artworkUrl = extras?.getString(KEY_ARTWORK) ?: mediaMetadata.artworkUri?.toString().orEmpty(),
      streamUrl = stream,
    )
  }

  companion object {
    private const val KEY_ID = "pw_id"
    private const val KEY_TITLE = "pw_title"
    private const val KEY_ARTIST = "pw_artist"
    private const val KEY_HANDLE = "pw_handle"
    private const val KEY_GENRE = "pw_genre"
    private const val KEY_ARTWORK = "pw_artwork"
    private const val KEY_STREAM = "pw_stream"
    private const val KEY_DURATION = "pw_duration"
  }
}
