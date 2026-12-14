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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MusicCategory
import com.example.model.Track
import com.example.model.sanitizeTrackId
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErrorRetryPanel
import com.example.ui.components.LoadingTrackPlaceholders
import com.example.ui.components.TrackRow
import com.example.ui.theme.AcidLime
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ElevatedGraphite
import com.example.ui.theme.EmberOrange
import com.example.ui.theme.GraphiteStroke
import com.example.ui.theme.HyperMagenta
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.VoidBlack
import com.example.viewmodel.UiState

private val EXPLORE_GENRES =
  listOf(
    MusicCategory.PHONK to AcidLime,
    MusicCategory.DRIFT_PHONK to EmberOrange,
    MusicCategory.BRAZILIAN_PHONK to HyperMagenta,
    MusicCategory.FUNK to CyberCyan,
    MusicCategory.ELECTRO_FUNK to ElectricViolet,
    MusicCategory.BRAZILIAN_FUNK to AcidLime,
    MusicCategory.ELECTRONIC to CyberCyan,
    MusicCategory.HIP_HOP to EmberOrange,
    MusicCategory.SYNTHWAVE to HyperMagenta,
    MusicCategory.LO_FI to ElectricViolet,
    MusicCategory.ROCK to EmberOrange,
    MusicCategory.POP to CyberCyan,
  )

@Composable
fun ExploreScreen(
  searchQuery: String,
  searchResultsState: UiState<List<Track>>,
  selectedCategory: MusicCategory?,
  categoryTracksState: UiState<List<Track>>,
  currentTrackId: String?,
  isPlaying: Boolean,
  likedTrackIds: Set<String>,
  onQueryChange: (String) -> Unit,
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
        Text(
          text = "EXPLORE",
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(2.dp))
        Text(
          text = "Search Audius or browse Phonk, Funk & global genres",
          style = MaterialTheme.typography.bodySmall,
          color = MutedSlate,
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
          value = searchQuery,
          onValueChange = onQueryChange,
          placeholder = {
            Text(
              text = stringResource(R.string.search_placeholder),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = "Search",
              tint = AcidLime,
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
          shape = RoundedCornerShape(16.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedContainerColor = ElevatedGraphite,
              unfocusedContainerColor = CarbonSurface,
              focusedBorderColor = AcidLime,
              unfocusedBorderColor = GraphiteStroke,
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
                title = "No Matches Found",
                subtitle = "Try searching another Phonk producer, Funk rhythm, or track title.",
              )
            }
          } else {
            item {
              Text(
                text = "${tracks.size} results for \"${searchQuery.trim()}\"",
                style = MaterialTheme.typography.labelLarge,
                color = AcidLime,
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
                modifier = Modifier.padding(horizontal = 16.dp),
              )
            }
          }
        }
      }
    } else if (selectedCategory != null) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = { onSelectCategory(null) },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("explore_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = "Back to genres",
              tint = AcidLime,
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
                subtitle = "Try another genre from the matrix.",
                actionLabel = "All Genres",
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
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.weight(1f).testTag("explore_play_all_button"),
                ) {
                  Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                  Spacer(Modifier.width(6.dp))
                  Text("Play All")
                }
                OutlinedButton(
                  onClick = { onPlayQueue(tracks.shuffled(), 0) },
                  border = BorderStroke(1.dp, HyperMagenta),
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.weight(1f).testTag("explore_shuffle_button"),
                ) {
                  Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = HyperMagenta)
                  Spacer(Modifier.width(6.dp))
                  Text("Shuffle", color = HyperMagenta)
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
                modifier = Modifier.padding(horizontal = 16.dp),
              )
            }
          }
        }
      }
    } else {
      item {
        Text(
          text = "Browse All Genres",
          style = MaterialTheme.typography.titleLarge,
          modifier = Modifier.padding(horizontal = 16.dp),
        )
      }
      val pairs = EXPLORE_GENRES.chunked(2)
      itemsIndexed(pairs) { rowIndex, pair ->
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          pair.forEachIndexed { colIndex, (category, accent) ->
            GenreMatrixCard(
              category = category,
              accent = accent,
              isTall = (rowIndex + colIndex) % 2 == 0,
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
private fun GenreMatrixCard(
  category: MusicCategory,
  accent: Color,
  isTall: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier =
      modifier
        .height(if (isTall) 108.dp else 98.dp)
        .testTag("genre_card_${category.name.lowercase()}")
        .clip(RoundedCornerShape(18.dp))
        .clickable(onClick = onClick),
    shape = RoundedCornerShape(18.dp),
    color = CarbonSurface,
    border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(
            Brush.linearGradient(
              listOf(accent.copy(alpha = 0.22f), ElevatedGraphite, CarbonSurface)
            )
          )
          .padding(14.dp),
    ) {
      Surface(
        shape = RoundedCornerShape(6.dp),
        color = accent.copy(alpha = 0.16f),
        modifier = Modifier.align(Alignment.TopEnd),
      ) {
        Text(
          text = if (category.name.contains("PHONK") || category.name.contains("FUNK")) "HOT" else "LIVE",
          style = MaterialTheme.typography.labelSmall,
          color = accent,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
        )
      }
      Column(modifier = Modifier.align(Alignment.BottomStart)) {
        Text(
          text = category.label,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
          text = category.tagline,
          style = MaterialTheme.typography.bodySmall,
          color = accent,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}
