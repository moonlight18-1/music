package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.FavoriteTrack
import com.example.model.RecentPlay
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
import com.example.ui.theme.ElevatedGraphite
import com.example.ui.theme.GraphiteStroke
import com.example.ui.theme.LikedLavender
import com.example.ui.theme.LikedMint
import com.example.ui.theme.LikedPurple
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.OffWhite
import com.example.ui.theme.VoidBlack
import com.example.viewmodel.UiState

private enum class LibraryTab(val label: String) {
  PLAYLISTS("Playlists"),
  LIKED("Liked Songs"),
  HISTORY("Recent"),
}

@Composable
fun LibraryScreen(
  playlistsState: UiState<List<UserPlaylist>>,
  favoritesState: UiState<List<FavoriteTrack>>,
  historyState: UiState<List<RecentPlay>>,
  currentTrackId: String?,
  isPlaying: Boolean,
  likedTrackIds: Set<String>,
  onCreatePlaylist: (name: String, description: String) -> Unit,
  onOpenPlaylist: (String) -> Unit,
  onPlayQueue: (List<Track>, Int) -> Unit,
  onToggleLike: (Track) -> Unit,
  onAddToPlaylist: (Track) -> Unit,
  onExportBackup: () -> Unit,
  onImportBackup: () -> Unit,
  contentPadding: PaddingValues,
  modifier: Modifier = Modifier,
) {
  var selectedTab by rememberSaveable { mutableStateOf(LibraryTab.PLAYLISTS) }
  var showCreateDialog by remember { mutableStateOf(false) }

  if (showCreateDialog) {
    PlaylistFormDialog(
      title = "Create playlist",
      confirmLabel = "Create",
      onDismiss = { showCreateDialog = false },
      onConfirm = { name, desc ->
        showCreateDialog = false
        onCreatePlaylist(name, desc)
      },
    )
  }

  val likedCount = (favoritesState as? UiState.Success)?.data?.size ?: 0

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding =
      PaddingValues(
        top = contentPadding.calculateTopPadding() + 10.dp,
        bottom = contentPadding.calculateBottomPadding() + 24.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Your Library",
              style = MaterialTheme.typography.headlineMedium,
              color = OffWhite,
            )
            Text(
              text = "Saved locally • Export backup anytime",
              style = MaterialTheme.typography.bodySmall,
              color = MutedSlate,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          IconButton(
            onClick = { showCreateDialog = true },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("create_playlist_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Add,
              contentDescription = "Create playlist",
              tint = OffWhite,
              modifier = Modifier.size(28.dp),
            )
          }
        }
        Spacer(Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = onExportBackup,
            border = BorderStroke(1.dp, GraphiteStroke),
            shape = RoundedCornerShape(50),
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("export_backup_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.FileUpload,
              contentDescription = null,
              tint = AcidLime,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.export_backup),
              color = OffWhite,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          OutlinedButton(
            onClick = onImportBackup,
            border = BorderStroke(1.dp, GraphiteStroke),
            shape = RoundedCornerShape(50),
            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("import_backup_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.FileDownload,
              contentDescription = null,
              tint = AcidLime,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              text = stringResource(R.string.import_backup),
              color = OffWhite,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        LibraryTab.entries.forEach { tab ->
          val selected = tab == selectedTab
          FilterChip(
            selected = selected,
            onClick = { selectedTab = tab },
            label = { Text(tab.label, style = MaterialTheme.typography.labelLarge) },
            shape = RoundedCornerShape(50),
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = AcidLime,
                selectedLabelColor = VoidBlack,
                containerColor = ElevatedGraphite,
                labelColor = OffWhite,
              ),
            border = null,
            modifier = Modifier.testTag("library_tab_${tab.name.lowercase()}"),
          )
        }
      }
    }

    when (selectedTab) {
      LibraryTab.PLAYLISTS -> {
        item {
          LikedSongsPinnedRow(
            likedCount = likedCount,
            onClick = { selectedTab = LibraryTab.LIKED },
            modifier = Modifier.padding(horizontal = 16.dp),
          )
        }
        when (playlistsState) {
          is UiState.Loading -> {
            item { Box(Modifier.padding(horizontal = 16.dp)) { LoadingTrackPlaceholders(4) } }
          }
          is UiState.Error -> {
            item {
              ErrorRetryPanel(
                message = playlistsState.message,
                onRetry = {},
              )
            }
          }
          is UiState.Success -> {
            val playlists = playlistsState.data
            if (playlists.isEmpty()) {
              item {
                EmptyStatePanel(
                  icon = Icons.AutoMirrored.Rounded.QueueMusic,
                  title = stringResource(R.string.empty_playlists_title),
                  subtitle = stringResource(R.string.empty_playlists_subtitle),
                  actionLabel = "Create playlist",
                  onAction = { showCreateDialog = true },
                )
              }
            } else {
              items(playlists, key = { it.id }) { playlist ->
                PlaylistCardRow(
                  playlist = playlist,
                  onClick = { onOpenPlaylist(playlist.id) },
                  modifier = Modifier.padding(horizontal = 16.dp),
                )
              }
            }
          }
        }
      }

      LibraryTab.LIKED -> {
        when (favoritesState) {
          is UiState.Loading -> {
            item { Box(Modifier.padding(horizontal = 16.dp)) { LoadingTrackPlaceholders(5) } }
          }
          is UiState.Error -> {
            item { ErrorRetryPanel(message = favoritesState.message, onRetry = {}) }
          }
          is UiState.Success -> {
            val tracks = favoritesState.data.map { it.toTrack() }
            if (tracks.isEmpty()) {
              item {
                EmptyStatePanel(
                  icon = Icons.Rounded.Favorite,
                  title = stringResource(R.string.empty_favorites_title),
                  subtitle = stringResource(R.string.empty_favorites_subtitle),
                )
              }
            } else {
              item {
                QueueActionHeader(
                  countLabel = "${tracks.size} liked songs",
                  onPlayAll = { onPlayQueue(tracks, 0) },
                  onShuffle = { onPlayQueue(tracks.shuffled(), 0) },
                )
              }
              itemsIndexed(tracks, key = { _, t -> "fav_${t.id}" }) { index, track ->
                TrackRow(
                  track = track,
                  isCurrentTrack = currentTrackId == track.id,
                  isPlaying = isPlaying,
                  isLiked = sanitizeTrackId(track.id) in likedTrackIds,
                  onPlayClick = { onPlayQueue(tracks, index) },
                  onLikeClick = { onToggleLike(track) },
                  onAddToPlaylistClick = { onAddToPlaylist(track) },
                  modifier = Modifier.padding(horizontal = 10.dp),
                )
              }
            }
          }
        }
      }

      LibraryTab.HISTORY -> {
        when (historyState) {
          is UiState.Loading -> {
            item { Box(Modifier.padding(horizontal = 16.dp)) { LoadingTrackPlaceholders(5) } }
          }
          is UiState.Error -> {
            item { ErrorRetryPanel(message = historyState.message, onRetry = {}) }
          }
          is UiState.Success -> {
            val tracks = historyState.data.map { it.toTrack() }
            if (tracks.isEmpty()) {
              item {
                EmptyStatePanel(
                  icon = Icons.Rounded.History,
                  title = stringResource(R.string.empty_history_title),
                  subtitle = stringResource(R.string.empty_history_subtitle),
                )
              }
            } else {
              item {
                QueueActionHeader(
                  countLabel = "${tracks.size} recent plays",
                  onPlayAll = { onPlayQueue(tracks, 0) },
                  onShuffle = { onPlayQueue(tracks.shuffled(), 0) },
                )
              }
              itemsIndexed(tracks, key = { _, t -> "hist_${t.id}" }) { index, track ->
                TrackRow(
                  track = track,
                  isCurrentTrack = currentTrackId == track.id,
                  isPlaying = isPlaying,
                  isLiked = sanitizeTrackId(track.id) in likedTrackIds,
                  onPlayClick = { onPlayQueue(tracks, index) },
                  onLikeClick = { onToggleLike(track) },
                  onAddToPlaylistClick = { onAddToPlaylist(track) },
                  modifier = Modifier.padding(horizontal = 10.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun LikedSongsPinnedRow(
  likedCount: Int,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .clickable(onClick = onClick)
        .padding(vertical = 6.dp)
        .testTag("liked_songs_pinned_card"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier =
        Modifier
          .size(62.dp)
          .clip(RoundedCornerShape(6.dp))
          .background(
            Brush.linearGradient(
              listOf(LikedPurple, LikedLavender, LikedMint)
            )
          ),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Rounded.Favorite,
        contentDescription = "Liked Songs",
        tint = OffWhite,
        modifier = Modifier.size(28.dp),
      )
    }
    Spacer(Modifier.width(14.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = "Liked Songs",
        style = MaterialTheme.typography.titleMedium,
        color = OffWhite,
      )
      Spacer(Modifier.height(2.dp))
      Text(
        text = "Playlist • $likedCount songs",
        style = MaterialTheme.typography.bodySmall,
        color = MutedSlate,
      )
    }
    Icon(
      imageVector = Icons.Rounded.ChevronRight,
      contentDescription = "Open Liked Songs",
      tint = MutedSlate,
    )
  }
}

@Composable
private fun PlaylistCardRow(
  playlist: UserPlaylist,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(8.dp))
        .clickable(onClick = onClick)
        .padding(vertical = 6.dp)
        .testTag("playlist_card_${playlist.id}"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    TrackArtwork(
      artworkUrl = playlist.coverArtworkUrl,
      contentDescription = "${playlist.name} cover",
      size = 62.dp,
      cornerRadius = 6.dp,
    )
    Spacer(Modifier.width(14.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = playlist.name,
        style = MaterialTheme.typography.titleMedium,
        color = OffWhite,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(2.dp))
      Text(
        text =
          buildString {
            append("Playlist • ${playlist.trackCount} songs")
            if (playlist.description.isNotBlank()) {
              append(" • ${playlist.description}")
            }
          },
        style = MaterialTheme.typography.bodySmall,
        color = MutedSlate,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
    Icon(
      imageVector = Icons.Rounded.ChevronRight,
      contentDescription = "Open playlist",
      tint = MutedSlate,
    )
  }
}

@Composable
private fun QueueActionHeader(
  countLabel: String,
  onPlayAll: () -> Unit,
  onShuffle: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = countLabel,
      style = MaterialTheme.typography.labelLarge,
      color = MutedSlate,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedButton(
        onClick = onShuffle,
        border = BorderStroke(1.dp, GraphiteStroke),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.testTag("library_shuffle_button"),
      ) {
        Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = OffWhite, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("Shuffle", color = OffWhite)
      }
      Button(
        onClick = onPlayAll,
        colors = ButtonDefaults.buttonColors(containerColor = AcidLime, contentColor = VoidBlack),
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.testTag("library_play_all_button"),
      ) {
        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text("Play", fontWeight = FontWeight.Bold)
      }
    }
  }
}
