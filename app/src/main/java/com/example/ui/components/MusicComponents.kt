package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import com.example.model.Track
import com.example.model.UserPlaylist
import com.example.player.PlayerUiState
import com.example.ui.theme.AcidLime
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElevatedGraphite
import com.example.ui.theme.GraphiteStroke
import com.example.ui.theme.HyperMagenta
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.VoidBlack
import java.util.Locale

fun formatDuration(seconds: Int): String {
  val safe = seconds.coerceAtLeast(0)
  val mins = safe / 60
  val secs = safe % 60
  return String.format(Locale.US, "%d:%02d", mins, secs)
}

fun formatDurationMs(ms: Long): String = formatDuration((ms / 1000L).toInt())

@Composable
fun TrackArtwork(
  artworkUrl: String,
  contentDescription: String,
  size: Dp,
  cornerRadius: Dp = 12.dp,
  modifier: Modifier = Modifier,
) {
  val shape = RoundedCornerShape(cornerRadius)
  Box(
    modifier =
      modifier
        .size(size)
        .clip(shape)
        .background(
          Brush.linearGradient(listOf(ElevatedGraphite, CarbonSurface))
        )
        .border(1.dp, GraphiteStroke, shape),
    contentAlignment = Alignment.Center,
  ) {
    if (artworkUrl.isNotBlank()) {
      SubcomposeAsyncImage(
        model = artworkUrl,
        contentDescription = contentDescription,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
        loading = {
          Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.MusicNote,
              contentDescription = null,
              tint = MutedSlate.copy(alpha = 0.6f),
              modifier = Modifier.size(size * 0.42f),
            )
          }
        },
        error = {
          Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.MusicNote,
              contentDescription = null,
              tint = AcidLime.copy(alpha = 0.7f),
              modifier = Modifier.size(size * 0.42f),
            )
          }
        },
      )
    } else {
      Icon(
        imageVector = Icons.Rounded.MusicNote,
        contentDescription = contentDescription,
        tint = AcidLime.copy(alpha = 0.8f),
        modifier = Modifier.size(size * 0.44f),
      )
    }
  }
}

@Composable
fun SpotlightTrackCard(
  track: Track,
  isCurrentTrack: Boolean,
  isPlaying: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val borderColor by
    animateColorAsState(
      targetValue = if (isCurrentTrack) AcidLime else GraphiteStroke,
      label = "spotlightBorder",
    )
  Card(
    modifier =
      modifier
        .width(164.dp)
        .testTag("spotlight_card_${track.id}")
        .clickable(onClick = onClick),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = CarbonSurface),
    border = BorderStroke(if (isCurrentTrack) 1.5.dp else 1.dp, borderColor),
  ) {
    Column(modifier = Modifier.padding(10.dp)) {
      Box(modifier = Modifier.fillMaxWidth()) {
        TrackArtwork(
          artworkUrl = track.artworkUrl,
          contentDescription = "${track.title} cover art",
          size = 144.dp,
          cornerRadius = 14.dp,
        )
        Surface(
          shape = CircleShape,
          color = if (isCurrentTrack) AcidLime else VoidBlack.copy(alpha = 0.82f),
          modifier =
            Modifier
              .align(Alignment.BottomEnd)
              .padding(8.dp)
              .size(36.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector =
                if (isCurrentTrack && isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
              contentDescription = "Play ${track.title}",
              tint = if (isCurrentTrack) VoidBlack else AcidLime,
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
      Spacer(Modifier.height(10.dp))
      Text(
        text = track.title,
        style = MaterialTheme.typography.titleSmall,
        color = if (isCurrentTrack) AcidLime else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(2.dp))
      Text(
        text = track.artistName,
        style = MaterialTheme.typography.bodySmall,
        color = MutedSlate,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(6.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = ElevatedGraphite,
        ) {
          Text(
            text = track.genre.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = CyberCyan,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
        Text(
          text = formatDuration(track.durationSeconds),
          style = MaterialTheme.typography.labelSmall,
          color = MutedSlate,
        )
      }
    }
  }
}

@Composable
fun TrackRow(
  track: Track,
  isCurrentTrack: Boolean,
  isPlaying: Boolean,
  isLiked: Boolean,
  onPlayClick: () -> Unit,
  onLikeClick: () -> Unit,
  onAddToPlaylistClick: () -> Unit,
  trailingExtra: (@Composable () -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val bgColor by
    animateColorAsState(
      targetValue = if (isCurrentTrack) ElevatedGraphite else CarbonSurface.copy(alpha = 0.72f),
      label = "trackRowBg",
    )
  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .testTag("track_row_${track.id}")
        .clip(RoundedCornerShape(14.dp))
        .clickable(onClick = onPlayClick),
    color = bgColor,
    shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.dp, if (isCurrentTrack) AcidLime.copy(alpha = 0.6f) else GraphiteStroke.copy(alpha = 0.5f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(contentAlignment = Alignment.Center) {
        TrackArtwork(
          artworkUrl = track.artworkUrl,
          contentDescription = "${track.title} artwork",
          size = 54.dp,
          cornerRadius = 10.dp,
        )
        if (isCurrentTrack) {
          Box(
            modifier =
              Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(VoidBlack.copy(alpha = 0.55f)),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
              contentDescription = "Now playing",
              tint = AcidLime,
              modifier = Modifier.size(26.dp),
            )
          }
        }
      }

      Spacer(Modifier.width(12.dp))

      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = track.title,
          style = MaterialTheme.typography.titleSmall,
          color = if (isCurrentTrack) AcidLime else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(3.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = track.artistName,
            style = MaterialTheme.typography.bodySmall,
            color = MutedSlate,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          if (track.genre.isNotBlank()) {
            Text(
              text = "  •  ${track.genre}",
              style = MaterialTheme.typography.labelSmall,
              color = CyberCyan.copy(alpha = 0.85f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }

      Spacer(Modifier.width(4.dp))

      IconButton(
        onClick = onLikeClick,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("like_btn_${track.id}"),
      ) {
        Icon(
          imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
          contentDescription = if (isLiked) "Remove from liked tracks" else "Like track",
          tint = if (isLiked) HyperMagenta else MutedSlate,
        )
      }

      IconButton(
        onClick = onAddToPlaylistClick,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("add_playlist_btn_${track.id}"),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
          contentDescription = "Add to playlist",
          tint = MutedSlate,
        )
      }

      trailingExtra?.invoke()
    }
  }
}

@Composable
fun MiniPlayerBar(
  playerState: PlayerUiState,
  isLiked: Boolean,
  onBarClick: () -> Unit,
  onPlayPauseClick: () -> Unit,
  onSkipNextClick: () -> Unit,
  onLikeClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val track = playerState.currentTrack ?: return
  val progress =
    if (playerState.durationMs > 0L) {
      (playerState.positionMs.toFloat() / playerState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
      0f
    }

  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 6.dp)
        .testTag("mini_player_bar")
        .clip(RoundedCornerShape(18.dp))
        .clickable(onClick = onBarClick),
    shape = RoundedCornerShape(18.dp),
    color = ElevatedGraphite,
    border = BorderStroke(1.dp, AcidLime.copy(alpha = 0.45f)),
    tonalElevation = 8.dp,
  ) {
    Column {
      Row(
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TrackArtwork(
          artworkUrl = track.artworkUrl,
          contentDescription = "${track.title} artwork",
          size = 44.dp,
          cornerRadius = 10.dp,
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = track.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = track.artistName,
            style = MaterialTheme.typography.bodySmall,
            color = AcidLime,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(
          onClick = onLikeClick,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("mini_like_button"),
        ) {
          Icon(
            imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
            contentDescription = if (isLiked) "Unlike current track" else "Like current track",
            tint = if (isLiked) HyperMagenta else MutedSlate,
          )
        }
        IconButton(
          onClick = onPlayPauseClick,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("mini_play_pause_button"),
        ) {
          if (playerState.isBuffering) {
            CircularProgressIndicator(
              modifier = Modifier.size(22.dp),
              color = AcidLime,
              strokeWidth = 2.dp,
            )
          } else {
            Icon(
              imageVector = if (playerState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (playerState.isPlaying) "Pause" else "Play",
              tint = AcidLime,
              modifier = Modifier.size(28.dp),
            )
          }
        }
        IconButton(
          onClick = onSkipNextClick,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("mini_next_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.SkipNext,
            contentDescription = "Next track",
            tint = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
      LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier.fillMaxWidth().height(2.5.dp),
        color = AcidLime,
        trackColor = VoidBlack.copy(alpha = 0.5f),
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
  track: Track,
  playlists: List<UserPlaylist>,
  onDismiss: () -> Unit,
  onSelectPlaylist: (UserPlaylist) -> Unit,
  onCreatePlaylistWithTrack: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = CarbonSurface,
    contentColor = MaterialTheme.colorScheme.onSurface,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
      Text(
        text = "Add to Playlist",
        style = MaterialTheme.typography.titleLarge,
      )
      Spacer(Modifier.height(4.dp))
      Text(
        text = "${track.title} — ${track.artistName}",
        style = MaterialTheme.typography.bodySmall,
        color = MutedSlate,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(14.dp))
      Button(
        onClick = onCreatePlaylistWithTrack,
        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("sheet_new_playlist_button"),
        colors = ButtonDefaults.buttonColors(containerColor = AcidLime, contentColor = VoidBlack),
        shape = RoundedCornerShape(14.dp),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text("New Playlist", fontWeight = FontWeight.Bold)
      }
      Spacer(Modifier.height(12.dp))
      if (playlists.isEmpty()) {
        Text(
          text = "No playlists yet. Create one above to save this track.",
          style = MaterialTheme.typography.bodyMedium,
          color = MutedSlate,
          modifier = Modifier.padding(vertical = 18.dp),
        )
      } else {
        LazyColumn(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.fillMaxWidth().height(240.dp),
        ) {
          items(playlists, key = { it.id }) { playlist ->
            Surface(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .clickable { onSelectPlaylist(playlist) },
              color = ElevatedGraphite,
              shape = RoundedCornerShape(12.dp),
            ) {
              Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                TrackArtwork(
                  artworkUrl = playlist.coverArtworkUrl,
                  contentDescription = playlist.name,
                  size = 42.dp,
                  cornerRadius = 8.dp,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${playlist.trackCount} tracks",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate,
                  )
                }
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                  contentDescription = null,
                  tint = AcidLime,
                )
              }
            }
          }
        }
      }
      Spacer(Modifier.height(20.dp))
    }
  }
}

@Composable
fun PlaylistFormDialog(
  title: String,
  confirmLabel: String,
  initialName: String = "",
  initialDescription: String = "",
  onDismiss: () -> Unit,
  onConfirm: (name: String, description: String) -> Unit,
) {
  var name by remember { mutableStateOf(initialName) }
  var description by remember { mutableStateOf(initialDescription) }
  val trimmedName = name.trim()
  val isValid = trimmedName.isNotEmpty() && trimmedName.length <= 80

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = CarbonSurface,
    title = { Text(title, style = MaterialTheme.typography.titleLarge) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { if (it.length <= 80) name = it },
          label = { Text("Playlist Name") },
          placeholder = { Text("e.g., Late Night Drive") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("playlist_name_input"),
        )
        OutlinedTextField(
          value = description,
          onValueChange = { if (it.length <= 300) description = it },
          label = { Text("Description (optional)") },
          placeholder = { Text("Favorite beats & high-energy tracks") },
          maxLines = 3,
          modifier = Modifier.fillMaxWidth().testTag("playlist_description_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(trimmedName, description.trim()) },
        enabled = isValid,
        colors = ButtonDefaults.buttonColors(containerColor = AcidLime, contentColor = VoidBlack),
        modifier = Modifier.testTag("confirm_playlist_dialog_button"),
      ) {
        Text(confirmLabel)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel", color = MutedSlate)
      }
    },
  )
}

@Composable
fun EmptyStatePanel(
  icon: ImageVector,
  title: String,
  subtitle: String,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth().padding(28.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.Center,
  ) {
    Surface(
      shape = CircleShape,
      color = ElevatedGraphite,
      border = BorderStroke(1.dp, GraphiteStroke),
      modifier = Modifier.size(68.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = AcidLime,
          modifier = Modifier.size(32.dp),
        )
      }
    }
    Spacer(Modifier.height(14.dp))
    Text(
      text = title,
      style = MaterialTheme.typography.titleMedium,
      textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(6.dp))
    Text(
      text = subtitle,
      style = MaterialTheme.typography.bodyMedium,
      color = MutedSlate,
      textAlign = TextAlign.Center,
    )
    if (actionLabel != null && onAction != null) {
      Spacer(Modifier.height(16.dp))
      OutlinedButton(
        onClick = onAction,
        border = BorderStroke(1.dp, AcidLime),
      ) {
        Text(actionLabel, color = AcidLime)
      }
    }
  }
}

@Composable
fun ErrorRetryPanel(
  message: String,
  onRetry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth().padding(24.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Icon(
      imageVector = Icons.Rounded.ErrorOutline,
      contentDescription = null,
      tint = HyperMagenta,
      modifier = Modifier.size(40.dp),
    )
    Spacer(Modifier.height(10.dp))
    Text(
      text = message,
      style = MaterialTheme.typography.bodyMedium,
      color = MutedSlate,
      textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(14.dp))
    Button(
      onClick = onRetry,
      colors = ButtonDefaults.buttonColors(containerColor = AcidLime, contentColor = VoidBlack),
      modifier = Modifier.testTag("retry_button"),
    ) {
      Icon(Icons.Rounded.Refresh, contentDescription = null)
      Spacer(Modifier.width(6.dp))
      Text("Retry")
    }
  }
}

@Composable
fun LoadingTrackPlaceholders(count: Int = 5) {
  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    repeat(count) {
      Surface(
        modifier = Modifier.fillMaxWidth().height(70.dp),
        shape = RoundedCornerShape(14.dp),
        color = ElevatedGraphite.copy(alpha = 0.6f),
      ) {
        Row(
          modifier = Modifier.padding(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier =
              Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(GraphiteStroke.copy(alpha = 0.5f))
          )
          Spacer(Modifier.width(12.dp))
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
              modifier =
                Modifier
                  .width(180.dp)
                  .height(14.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .background(GraphiteStroke.copy(alpha = 0.6f))
            )
            Box(
              modifier =
                Modifier
                  .width(110.dp)
                  .height(10.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .background(GraphiteStroke.copy(alpha = 0.4f))
            )
          }
        }
      }
    }
  }
}
