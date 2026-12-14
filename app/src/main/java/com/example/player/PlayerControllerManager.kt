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
  private var playJob: Job? = null
  private var preResolveJob: Job? = null
  private var transitionResolveJob: Job? = null
  private var resolveGeneration = 0L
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
        val track = mediaItem?.toTrackOrNull() ?: return
        if (track.id != lastReportedTrackId) {
          lastReportedTrackId = track.id
          onTrackChanged(track)
        }
        val activeIndex = controller?.currentMediaItemIndex ?: -1
        if (activeIndex >= 0 && track.needsAudioResolution) {
          resolveCurrentItemOnTransition(activeIndex, track)
        }
      }

      override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
        syncStateFromController()
      }

      override fun onRepeatModeChanged(repeatMode: Int) {
        syncStateFromController()
      }

      override fun onPlayerError(error: PlaybackException) {
        val activeIdx = controller?.currentMediaItemIndex ?: -1
        val currentTrack = controller?.currentMediaItem?.toTrackOrNull()
        if (activeIdx >= 0 && currentTrack != null && currentTrack.needsAudioResolution) {
          resolveCurrentItemOnTransition(activeIdx, currentTrack)
          return
        }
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
    val gen = ++resolveGeneration

    playJob?.cancel()
    preResolveJob?.cancel()
    transitionResolveJob?.cancel()

    lastReportedTrackId = selectedTrack.id
    onTrackChanged(selectedTrack)
    _uiState.update {
      it.copy(
        currentTrack = selectedTrack,
        errorMessage = null,
        isBuffering = true,
      )
    }

    playJob =
      scope.launch {
        val refreshedStart = runCatching { resolveTrack(selectedTrack) }.getOrDefault(selectedTrack)
        if (gen != resolveGeneration) return@launch

        if (refreshedStart.streamUrl.contains("youtube.com/watch") && !refreshedStart.isFullResolved) {
          _uiState.update {
            it.copy(
              isBuffering = false,
              isPlaying = false,
              errorMessage = "Could not load full audio stream for this track.",
            )
          }
          return@launch
        }

        val updatedTracks =
          tracks.mapIndexed { idx, track ->
            if (idx == safeIndex) refreshedStart else track
          }
        val items = updatedTracks.map { it.toMediaItem() }
        withController { mediaController ->
          if (gen != resolveGeneration) return@withController
          mediaController.setMediaItems(items, safeIndex, 0L)
          mediaController.prepare()
          mediaController.play()
          syncStateFromController()
          startBackgroundQueueResolution(gen, updatedTracks, safeIndex)
        }
      }
  }

  private fun startBackgroundQueueResolution(
    gen: Long,
    tracks: List<Track>,
    startIndex: Int,
  ) {
    val indicesToResolve = buildList {
      for (i in (startIndex + 1) until tracks.size) add(i)
      for (i in 0 until startIndex) add(i)
    }
    if (indicesToResolve.isEmpty()) return

    preResolveJob =
      scope.launch {
        for (idx in indicesToResolve) {
          if (!isActive || gen != resolveGeneration) break
          val candidate = tracks[idx]
          if (!candidate.needsAudioResolution) continue
          val resolved = runCatching { resolveTrack(candidate) }.getOrDefault(candidate)
          if (!isActive || gen != resolveGeneration) break
          val mediaController = controller ?: break
          if (idx in 0 until mediaController.mediaItemCount && idx != mediaController.currentMediaItemIndex) {
            if (resolved.isFullResolved && resolved.streamUrl != candidate.streamUrl) {
              mediaController.replaceMediaItem(idx, resolved.toMediaItem())
              syncStateFromController()
            }
          }
        }
      }
  }

  private fun resolveCurrentItemOnTransition(index: Int, track: Track) {
    val gen = resolveGeneration
    transitionResolveJob?.cancel()
    _uiState.update { it.copy(isBuffering = true) }
    transitionResolveJob =
      scope.launch {
        val resolved = runCatching { resolveTrack(track) }.getOrDefault(track)
        if (!isActive || gen != resolveGeneration) return@launch
        val mediaController = controller ?: return@launch
        if (index in 0 until mediaController.mediaItemCount &&
          mediaController.currentMediaItemIndex == index &&
          resolved.streamUrl != track.streamUrl &&
          !resolved.streamUrl.contains("youtube.com/watch")
        ) {
          mediaController.replaceMediaItem(index, resolved.toMediaItem())
          mediaController.seekTo(index, 0L)
          mediaController.prepare()
          mediaController.play()
          syncStateFromController()
        } else if (track.streamUrl.contains("youtube.com/watch") && !resolved.isFullResolved) {
          _uiState.update {
            it.copy(
              isBuffering = false,
              isPlaying = false,
              errorMessage = "Could not load audio stream for \"${track.title}\".",
            )
          }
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
    playJob?.cancel()
    preResolveJob?.cancel()
    transitionResolveJob?.cancel()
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
        putString(KEY_ALBUM, albumTitle)
        putBoolean(KEY_FULL_RESOLVED, isFullResolved)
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
      albumTitle = extras?.getString(KEY_ALBUM).orEmpty(),
      isFullResolved = extras?.getBoolean(KEY_FULL_RESOLVED) ?: false,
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
    private const val KEY_ALBUM = "pw_album"
    private const val KEY_FULL_RESOLVED = "pw_full_resolved"
  }
}
