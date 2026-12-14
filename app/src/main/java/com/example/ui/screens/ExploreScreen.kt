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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MusicCategory
import com.example.model.MusicSource
import com.example.model.Track
import com.example.model.sanitizeTrackId
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErrorRetryPanel
import com.example.ui.components.LoadingTrackPlaceholders
import com.example.ui.components.TrackRow
import com.example.ui.theme.AcidLime
import com.example.ui.theme.ElevatedGraphite
import com.example.ui.theme.GraphiteStroke
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.OffWhite
import com.example.ui.theme.TileBerry
import com.example.ui.theme.TileCobalt
import com.example.ui.theme.TileCoral
import com.example.ui.theme.TileCrimson
import com.example.ui.theme.TileForest
import com.example.ui.theme.TilePlum
import com.example.ui.theme.TileRoyalBlue
import com.example.ui.theme.TileSlate
import com.example.ui.theme.TileTangerine
import com.example.ui.theme.TileTeal
import com.example.ui.theme.VoidBlack
import com.example.viewmodel.UiState

private val EXPLORE_GENRES =
  listOf(
    MusicCategory.TOP_CHARTS to TileForest,
    MusicCategory.POP to TileBerry,
    MusicCategory.HIP_HOP to TileTangerine,
    MusicCategory.VPOP to TileCoral,
    MusicCategory.KPOP to TilePlum,
    MusicCategory.PHONK to TileRoyalBlue,
    MusicCategory.DRIFT_PHONK to TileSlate,
    MusicCategory.FUNK to TileCrimson,
    MusicCategory.BRAZILIAN_FUNK to TileTeal,
    MusicCategory.ELECTRONIC to TileCobalt,
    MusicCategory.LO_FI to TilePlum,
    MusicCategory.ROCK to TileCoral,
  )

@Composable
fun ExploreScreen(
  musicSource: MusicSource,
  searchQuery: String,
  searchResultsState: UiState<List<Track>>,
  selectedCategory: MusicCategory?,
  categoryTracksState: UiState<List<Track>>,
  currentTrackId: String?,
  isPlaying: Boolean,
  likedTrackIds: Set<String>,
  onQueryChange: (String) -> Unit,
  onSelectSource: (MusicSource) -> Unit,
  onSelectCategory: (MusicCategory?) -> Unit,
  onPlayQueue: (List<Track>, Int) -> Unit,
  onToggleLike: (Track) -> Unit,
  onAddToPlaylist: (Track) -> Unit,
  contentPadding: PaddingValues,
  modifier: Modifier = Modifier,
) {
  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding =
      PaddingValues(
        top = contentPadding.calculateTopPadding() + 10.dp,
        bottom = contentPadding.calculateBottomPadding() + 24.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Column(modifier = Modifier.padding(horizontal = 16.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Search",
            style = MaterialTheme.typography.headlineMedium,
            color = OffWhite,
          )
          Surface(
            shape = RoundedCornerShape(50),
            color = ElevatedGraphite,
            modifier =
              Modifier
                .clip(RoundedCornerShape(50))
                .clickable {
                  val next =
                    if (musicSource == MusicSource.TOP_HITS) MusicSource.YOUTUBE_MUSIC
                    else MusicSource.TOP_HITS
                  onSelectSource(next)
                }
                .testTag("explore_toggle_source_button"),
          ) {
            Text(
              text = "${musicSource.label} • Full",
              style = MaterialTheme.typography.labelSmall,
              color = AcidLime,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
          }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
          value = searchQuery,
          onValueChange = onQueryChange,
          placeholder = {
            Text(
              text = stringResource(R.string.search_placeholder),
              color = MutedSlate,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = "Search",
              tint = OffWhite,
            )
          },
          trailingIcon = {
            if (searchQuery.isNotEmpty()) {
              IconButton(
                onClick = { onQueryChange("") },
                modifier = Modifier.minimumInteractiveComponentSize().testTag("clear_search_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Close,
                  contentDescription = "Clear search",
                  tint = MutedSlate,
                )
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(8.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedContainerColor = ElevatedGraphite,
              unfocusedContainerColor = ElevatedGraphite,
              focusedBorderColor = OffWhite,
              unfocusedBorderColor = Color.Transparent,
              cursorColor = AcidLime,
            ),
          modifier = Modifier.fillMaxWidth().testTag("search_input"),
        )
      }
    }

    if (searchQuery.isNotBlank()) {
      when (searchResultsState) {
        is UiState.Loading -> {
          item {
            Box(Modifier.padding(horizontal = 16.dp)) { LoadingTrackPlaceholders(6) }
          }
        }
        is UiState.Error -> {
          item {
            ErrorRetryPanel(
              message = searchResultsState.message,
              onRetry = { onQueryChange(searchQuery) },
            )
          }
        }
        is UiState.Success -> {
          val tracks = searchResultsState.data
          if (tracks.isEmpty()) {
            item {
              EmptyStatePanel(
                icon = Icons.Rounded.Search,
                title = "No results found",
                subtitle = "Try another song title, artist name, or genre.",
              )
            }
          } else {
            item {
              Text(
                text = "${tracks.size} results for \"${searchQuery.trim()}\"",
                style = MaterialTheme.typography.labelLarge,
                color = MutedSlate,
                modifier = Modifier.padding(horizontal = 16.dp),
              )
            }
            itemsIndexed(tracks, key = { _, t -> "search_${t.id}" }) { index, track ->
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
    } else if (selectedCategory != null) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = { onSelectCategory(null) },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("explore_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = "Back to genres",
              tint = OffWhite,
            )
          }
          Spacer(Modifier.width(4.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = selectedCategory.label,
              style = MaterialTheme.typography.titleLarge,
            )
            Text(
              text = selectedCategory.tagline,
              style = MaterialTheme.typography.bodySmall,
              color = MutedSlate,
            )
          }
        }
      }

      when (categoryTracksState) {
        is UiState.Loading -> {
          item {
            Box(Modifier.padding(horizontal = 16.dp)) { LoadingTrackPlaceholders(6) }
          }
        }
        is UiState.Error -> {
          item {
            ErrorRetryPanel(
              message = categoryTracksState.message,
              onRetry = { onSelectCategory(selectedCategory) },
            )
          }
        }
        is UiState.Success -> {
          val tracks = categoryTracksState.data
          if (tracks.isEmpty()) {
            item {
              EmptyStatePanel(
                icon = Icons.Rounded.Search,
                title = "No Tracks In ${selectedCategory.label}",
                subtitle = "Try browsing another genre tile.",
                actionLabel = "Browse all",
                onAction = { onSelectCategory(null) },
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
                  shape = RoundedCornerShape(24.dp),
                  modifier = Modifier.weight(1f).testTag("explore_play_all_button"),
                ) {
                  Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                  Spacer(Modifier.width(6.dp))
                  Text("Play", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                  onClick = { onPlayQueue(tracks.shuffled(), 0) },
                  border = BorderStroke(1.dp, GraphiteStroke),
                  shape = RoundedCornerShape(24.dp),
                  modifier = Modifier.weight(1f).testTag("explore_shuffle_button"),
                ) {
                  Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = OffWhite)
                  Spacer(Modifier.width(6.dp))
                  Text("Shuffle", color = OffWhite)
                }
              }
            }
            itemsIndexed(tracks, key = { _, t -> "cat_${t.id}" }) { index, track ->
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
    } else {
      item {
        Text(
          text = "Browse all",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = OffWhite,
          modifier = Modifier.padding(horizontal = 16.dp),
        )
      }
      val pairs = EXPLORE_GENRES.chunked(2)
      itemsIndexed(pairs) { _, pair ->
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          pair.forEach { (category, tileColor) ->
            SpotifyBrowseTile(
              category = category,
              tileColor = tileColor,
              onClick = { onSelectCategory(category) },
              modifier = Modifier.weight(1f),
            )
          }
          if (pair.size == 1) {
            Spacer(Modifier.weight(1f))
          }
        }
      }
    }
  }
}

@Composable
private fun SpotifyBrowseTile(
  category: MusicCategory,
  tileColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .height(98.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(
          Brush.linearGradient(
            listOf(tileColor, tileColor.copy(alpha = 0.78f))
          )
        )
        .clickable(onClick = onClick)
        .testTag("genre_card_${category.name.lowercase()}"),
  ) {
    Surface(
      shape = RoundedCornerShape(6.dp),
      color = VoidBlack.copy(alpha = 0.24f),
      modifier =
        Modifier
          .align(Alignment.BottomEnd)
          .offset(x = 12.dp, y = 10.dp)
          .rotate(24f)
          .size(60.dp),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = Icons.Rounded.MusicNote,
          contentDescription = null,
          tint = OffWhite.copy(alpha = 0.7f),
          modifier = Modifier.size(30.dp),
        )
      }
    }
    Column(
      modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
    ) {
      Text(
        text = category.label,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = OffWhite,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(Modifier.height(2.dp))
      Text(
        text = category.tagline,
        style = MaterialTheme.typography.labelSmall,
        color = OffWhite.copy(alpha = 0.85f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
