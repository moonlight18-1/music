package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.example.model.Track
import com.example.player.PlayerUiState
import com.example.ui.components.TrackArtwork
import com.example.ui.components.formatDurationMs
import com.example.ui.theme.AcidLime
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.ElevatedGraphite
import com.example.ui.theme.GraphiteStroke
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.OffWhite
import com.example.ui.theme.VoidBlack

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingSheet(
  playerState: PlayerUiState,
  isLiked: Boolean,
  onClose: () -> Unit,
  onPlayPause: () -> Unit,
  onSkipNext: () -> Unit,
  onSkipPrevious: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onToggleShuffle: () -> Unit,
  onCycleRepeat: () -> Unit,
  onToggleLike: (Track) -> Unit,
  onAddToPlaylist: (Track) -> Unit,
  onSelectQueueIndex: (Int) -> Unit,
) {
  BackHandler(onBack = onClose)

  val track = playerState.currentTrack ?: return
  var showQueueSheet by remember { mutableStateOf(false) }

  var isDragging by remember { mutableStateOf(false) }
  var dragProgress by remember { mutableFloatStateOf(0f) }

  val durationMs = playerState.durationMs.coerceAtLeast(1L)
  val liveProgress = (playerState.positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
  val sliderValue = if (isDragging) dragProgress else liveProgress
  val displayPositionMs =
    if (isDragging) (dragProgress * durationMs).toLong() else playerState.positionMs

  if (showQueueSheet) {
    ModalBottomSheet(
      onDismissRequest = { showQueueSheet = false },
      containerColor = CarbonSurface,
    ) {
      Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
        Text(
          text = "Up Next (${playerState.queue.size})",
          style = MaterialTheme.typography.titleLarge,
        )
        Spacer(Modifier.height(12.dp))
        LazyColumn(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth().height(340.dp),
        ) {
          itemsIndexed(playerState.queue) { idx, qTrack ->
            val active = idx == playerState.currentIndex
            Surface(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(8.dp))
                  .clickable {
                    onSelectQueueIndex(idx)
                    showQueueSheet = false
                  },
              color = if (active) ElevatedGraphite else CarbonSurface,
            ) {
              Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                TrackArtwork(
                  artworkUrl = qTrack.artworkUrl,
                  contentDescription = qTrack.title,
                  size = 44.dp,
                  cornerRadius = 6.dp,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = qTrack.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (active) AcidLime else OffWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = qTrack.artistName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
        Spacer(Modifier.height(18.dp))
      }
    }
  }

  Box(
    modifier =
      Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            listOf(ElevatedGraphite, VoidBlack, VoidBlack)
          )
        )
        .systemBarsPadding(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxSize()
          .widthIn(max = 560.dp)
          .padding(horizontal = 24.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onClose,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("player_collapse_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = "Minimize player",
            tint = OffWhite,
            modifier = Modifier.size(30.dp),
          )
        }
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
        ) {
          Text(
            text = if (track.isPreviewTrack) "30S FALLBACK PREVIEW" else "PLAYING FULL TRACK",
            style = MaterialTheme.typography.labelSmall,
            color = MutedSlate,
          )
          Text(
            text = track.albumTitle.ifBlank { track.genre.ifBlank { "SoundPulse" } },
            style = MaterialTheme.typography.labelMedium,
            color = OffWhite,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(
          onClick = { showQueueSheet = true },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("player_queue_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
            contentDescription = "Open playback queue",
            tint = OffWhite,
          )
        }
      }

      TrackArtwork(
        artworkUrl = track.artworkUrl,
        contentDescription = "${track.title} album artwork",
        size = 296.dp,
        cornerRadius = 12.dp,
      )

      Column(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = track.title,
              style = MaterialTheme.typography.headlineSmall,
              color = OffWhite,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
              text = track.artistName,
              style = MaterialTheme.typography.bodyLarge,
              color = MutedSlate,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          IconButton(
            onClick = { onToggleLike(track) },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("player_like_button"),
          ) {
            Icon(
              imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
              contentDescription = if (isLiked) "Remove from liked songs" else "Like song",
              tint = if (isLiked) AcidLime else OffWhite,
              modifier = Modifier.size(28.dp),
            )
          }
        }

        Spacer(Modifier.height(10.dp))

        Slider(
          value = sliderValue,
          onValueChange = { value ->
            isDragging = true
            dragProgress = value
          },
          onValueChangeFinished = {
            onSeekTo((dragProgress * durationMs).toLong())
            isDragging = false
          },
          colors =
            SliderDefaults.colors(
              thumbColor = OffWhite,
              activeTrackColor = OffWhite,
              inactiveTrackColor = GraphiteStroke,
            ),
          modifier = Modifier.fillMaxWidth().testTag("player_seek_slider"),
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = formatDurationMs(displayPositionMs),
            style = MaterialTheme.typography.labelSmall,
            color = MutedSlate,
          )
          Text(
            text = formatDurationMs(durationMs),
            style = MaterialTheme.typography.labelSmall,
            color = MutedSlate,
          )
        }

        Spacer(Modifier.height(12.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = onToggleShuffle,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("player_shuffle_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Shuffle,
              contentDescription = "Toggle shuffle",
              tint = if (playerState.shuffleEnabled) AcidLime else MutedSlate,
            )
          }
          IconButton(
            onClick = onSkipPrevious,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("player_prev_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.SkipPrevious,
              contentDescription = "Previous track",
              tint = OffWhite,
              modifier = Modifier.size(38.dp),
            )
          }
          Surface(
            shape = CircleShape,
            color = OffWhite,
            modifier =
              Modifier
                .size(66.dp)
                .clip(CircleShape)
                .clickable(onClick = onPlayPause)
                .testTag("player_play_pause_button"),
          ) {
            Box(contentAlignment = Alignment.Center) {
              if (playerState.isBuffering) {
                CircularProgressIndicator(
                  modifier = Modifier.size(26.dp),
                  color = VoidBlack,
                  strokeWidth = 3.dp,
                )
              } else {
                Icon(
                  imageVector =
                    if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                  contentDescription = if (playerState.isPlaying) "Pause" else "Play",
                  tint = VoidBlack,
                  modifier = Modifier.size(36.dp),
                )
              }
            }
          }
          IconButton(
            onClick = onSkipNext,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("player_next_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.SkipNext,
              contentDescription = "Next track",
              tint = OffWhite,
              modifier = Modifier.size(38.dp),
            )
          }
          IconButton(
            onClick = onCycleRepeat,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("player_repeat_button"),
          ) {
            val icon =
              if (playerState.repeatMode == Player.REPEAT_MODE_ONE) {
                Icons.Rounded.RepeatOne
              } else {
                Icons.Rounded.Repeat
              }
            val tint =
              if (playerState.repeatMode == Player.REPEAT_MODE_OFF) MutedSlate else AcidLime
            Icon(
              imageVector = icon,
              contentDescription = "Cycle repeat mode",
              tint = tint,
            )
          }
        }

        Spacer(Modifier.height(14.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            shape = RoundedCornerShape(50),
            color = ElevatedGraphite,
            border = BorderStroke(1.dp, GraphiteStroke),
            modifier =
              Modifier
                .clip(RoundedCornerShape(50))
                .clickable { onAddToPlaylist(track) }
                .testTag("player_add_playlist_button"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                contentDescription = null,
                tint = OffWhite,
                modifier = Modifier.size(18.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text(
                text = "Add to playlist",
                style = MaterialTheme.typography.labelMedium,
                color = OffWhite,
              )
            }
          }
          val sourceLabel =
            when {
              track.isPreviewTrack -> "30s Preview Fallback"
              track.id.startsWith("dz_") -> "Top Charts • Full Audio"
              else -> "YT Music • Full Audio"
            }
          Surface(
            shape = RoundedCornerShape(50),
            color = ElevatedGraphite.copy(alpha = 0.7f),
          ) {
            Text(
              text = sourceLabel,
              style = MaterialTheme.typography.labelSmall,
              color = if (track.isPreviewTrack) MutedSlate else AcidLime,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            )
          }
        }
        Spacer(Modifier.height(8.dp))
      }
    }
  }
}
