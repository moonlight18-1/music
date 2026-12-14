package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.PlaylistTrack
import com.example.model.Track
import com.example.model.UserPlaylist
import com.example.model.sanitizeTrackId
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErrorRetryPanel
import com.example.ui.components.LoadingTrackPlaceholders
import com.example.ui.components.PlaylistFormDialog
import com.example.ui.components.TrackArtwork
import com.example.ui.components.TrackRow
import com.example.ui.theme.AcidLime
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.DangerCrimson
import com.example.ui.theme.HyperMagenta
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.VoidBlack
import com.example.viewmodel.UiState

@Composable
fun PlaylistDetailScreen(
  playlist: UserPlaylist?,
  playlistTracksState: UiState<List<PlaylistTrack>>,
  currentTrackId: String?,
  isPlaying: Boolean,
  likedTrackIds: Set<String>,
  onBack: () -> Unit,
  onRenamePlaylist: (name: String, description: String) -> Unit,
  onDeletePlaylist: () -> Unit,
  onPlayQueue: (List<Track>, Int) -> Unit,
  onToggleLike: (Track) -> Unit,
  onAddToPlaylist: (Track) -> Unit,
  onRemoveTrack: (trackId: String, remainingTracks: List<Track>) -> Unit,
  contentPadding: PaddingValues,
  modifier: Modifier = Modifier,
) {
  var showEditDialog by remember { mutableStateOf(false) }
  var showDeleteConfirm by remember { mutableStateOf(false) }

  if (showEditDialog && playlist != null) {
    PlaylistFormDialog(
      title = "Edit Playlist",
      confirmLabel = "Save",
      initialName = playlist.name,
      initialDescription = playlist.description,
      onDismiss = { showEditDialog = false },
      onConfirm = { name, desc ->
        showEditDialog = false
        onRenamePlaylist(name, desc)
      },
    )
  }

  if (showDeleteConfirm && playlist != null) {
    AlertDialog(
      onDismissRequest = { showDeleteConfirm = false },
      containerColor = CarbonSurface,
      title = { Text("Delete Playlist?") },
      text = {
        Text(
          "Delete \"${playlist.name}\" from your cloud library? This cannot be undone.",
          color = MutedSlate,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showDeleteConfirm = false
            onDeletePlaylist()
          },
          colors = ButtonDefaults.buttonColors(containerColor = DangerCrimson, contentColor = VoidBlack),
          modifier = Modifier.testTag("confirm_delete_playlist_button"),
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteConfirm = false }) {
          Text("Cancel", color = MutedSlate)
        }
      },
    )
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding =
      PaddingValues(
        top = contentPadding.calculateTopPadding() + 8.dp,
        bottom = contentPadding.calculateBottomPadding() + 24.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("playlist_back_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back to library",
            tint = AcidLime,
          )
        }
        if (playlist != null) {
          Row {
            IconButton(
              onClick = { showEditDialog = true },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("edit_playlist_button"),
            ) {
              Icon(Icons.Rounded.Edit, contentDescription = "Rename playlist", tint = MutedSlate)
            }
            IconButton(
              onClick = { showDeleteConfirm = true },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("delete_playlist_button"),
            ) {
              Icon(
                Icons.Rounded.DeleteOutline,
                contentDescription = "Delete playlist",
                tint = DangerCrimson,
              )
            }
          }
        }
      }
    }

    if (playlist != null) {
      item {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          TrackArtwork(
            artworkUrl = playlist.coverArtworkUrl,
            contentDescription = "${playlist.name} artwork",
            size = 148.dp,
            cornerRadius = 20.dp,
          )
          Spacer(Modifier.height(14.dp))
          Text(
            text = playlist.name,
            style = MaterialTheme.typography.headlineSmall,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
          )
          if (playlist.description.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
              text = playlist.description,
              style = MaterialTheme.typography.bodyMedium,
              color = MutedSlate,
            )
          }
          Spacer(Modifier.height(6.dp))
          Text(
            text = "${playlist.trackCount} tracks",
            style = MaterialTheme.typography.labelMedium,
            color = AcidLime,
          )
        }
      }
    }

    when (playlistTracksState) {
      is UiState.Loading -> {
        item { Box(Modifier.padding(horizontal = 16.dp)) { LoadingTrackPlaceholders(4) } }
      }
      is UiState.Error -> {
        item { ErrorRetryPanel(message = playlistTracksState.message, onRetry = {}) }
      }
      is UiState.Success -> {
        val tracks = playlistTracksState.data.map { it.toTrack() }
        if (tracks.isEmpty()) {
          item {
            EmptyStatePanel(
              icon = Icons.AutoMirrored.Rounded.QueueMusic,
              title = "This Playlist Is Empty",
              subtitle = "Use the + playlist icon on any Phonk or Funk track to add songs here.",
            )
          }
        } else {
          item {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Button(
                onClick = { onPlayQueue(tracks, 0) },
                colors = ButtonDefaults.buttonColors(containerColor = AcidLime, contentColor = VoidBlack),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).testTag("playlist_play_all_button"),
              ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Play All")
              }
              OutlinedButton(
                onClick = { onPlayQueue(tracks.shuffled(), 0) },
                border = BorderStroke(1.dp, HyperMagenta),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.weight(1f).testTag("playlist_shuffle_button"),
              ) {
                Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = HyperMagenta)
                Spacer(Modifier.width(6.dp))
                Text("Shuffle", color = HyperMagenta)
              }
            }
          }
          itemsIndexed(tracks, key = { _, t -> "pl_tr_${t.id}" }) { index, track ->
            TrackRow(
              track = track,
              isCurrentTrack = currentTrackId == track.id,
              isPlaying = isPlaying,
              isLiked = sanitizeTrackId(track.id) in likedTrackIds,
              onPlayClick = { onPlayQueue(tracks, index) },
              onLikeClick = { onToggleLike(track) },
              onAddToPlaylistClick = { onAddToPlaylist(track) },
              trailingExtra = {
                IconButton(
                  onClick = { onRemoveTrack(track.id, tracks) },
                  modifier = Modifier.minimumInteractiveComponentSize().testTag("remove_track_${track.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.RemoveCircleOutline,
                    contentDescription = "Remove from playlist",
                    tint = DangerCrimson.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp),
                  )
                }
              },
              modifier = Modifier.padding(horizontal = 16.dp),
            )
          }
        }
      }
    }
  }
}
