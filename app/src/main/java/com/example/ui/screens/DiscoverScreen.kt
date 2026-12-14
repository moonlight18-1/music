package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.HomeFeedData
import com.example.model.EditorialMix
import com.example.model.MusicCategory
import com.example.model.MusicSource
import com.example.model.Track
import com.example.model.sanitizeTrackId
import com.example.ui.components.EditorialMixCard
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErrorRetryPanel
import com.example.ui.components.LoadingTrackPlaceholders
import com.example.ui.components.SpotlightTrackCard
import com.example.ui.components.TrackArtwork
import com.example.ui.components.TrackRow
import com.example.ui.theme.AcidLime
import com.example.ui.theme.ElevatedGraphite
import com.example.ui.theme.GraphiteStroke
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.OffWhite
import com.example.ui.theme.VoidBlack
import com.example.viewmodel.UiState
import java.util.Calendar

private val HOME_CATEGORIES =
  listOf(
    MusicCategory.ALL,
    MusicCategory.TOP_CHARTS,
    MusicCategory.POP,
    MusicCategory.HIP_HOP,
    MusicCategory.VPOP,
    MusicCategory.KPOP,
    MusicCategory.PHONK,
    MusicCategory.FUNK,
    MusicCategory.BRAZILIAN_FUNK,
    MusicCategory.ELECTRONIC,
    MusicCategory.LO_FI,
    MusicCategory.ROCK,
  )

@Composable
fun DiscoverScreen(
  musicSource: MusicSource,
  homeState: UiState<HomeFeedData>,
  selectedCategory: MusicCategory,
  categoryTracksState: UiState<List<Track>>,
  selectedMix: EditorialMix?,
  mixTracksState: UiState<List<Track>>,
  currentTrackId: String?,
  isPlaying: Boolean,
  likedTrackIds: Set<String>,
  onSelectSource: (MusicSource) -> Unit,
  onSelectCategory: (MusicCategory) -> Unit,
  onOpenMix: (EditorialMix) -> Unit,
  onCloseMix: () -> Unit,
  onRefresh: () -> Unit,
  onPlayQueue: (List<Track>, Int) -> Unit,
  onToggleLike: (Track) -> Unit,
  onAddToPlaylist: (Track) -> Unit,
  contentPadding: PaddingValues,
  modifier: Modifier = Modifier,
) {
  if (selectedMix != null) {
    MixDetailView(
      mix = selectedMix,
      tracksState = mixTracksState,
      currentTrackId = currentTrackId,
      isPlaying = isPlaying,
      likedTrackIds = likedTrackIds,
      onBack = onCloseMix,
      onRetry = { onOpenMix(selectedMix) },
      onPlayQueue = onPlayQueue,
      onToggleLike = onToggleLike,
      onAddToPlaylist = onAddToPlaylist,
      contentPadding = contentPadding,
      modifier = modifier,
    )
    return
  }

  val greeting = remember {
    when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
      in 5..11 -> "Good morning"
      in 12..17 -> "Good afternoon"
      else -> "Good evening"
    }
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding =
      PaddingValues(
        top = contentPadding.calculateTopPadding() + 8.dp,
        bottom = contentPadding.calculateBottomPadding() + 24.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
          Surface(
            shape = CircleShape,
            color = AcidLime,
            modifier = Modifier.size(34.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = "SoundPulse",
                tint = VoidBlack,
                modifier = Modifier.size(20.dp),
              )
            }
          }
          Spacer(Modifier.width(12.dp))
          Text(
            text = greeting,
            style = MaterialTheme.typography.headlineSmall,
            color = OffWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Surface(
            shape = RoundedCornerShape(50),
            color = ElevatedGraphite,
            border = BorderStroke(1.dp, GraphiteStroke),
            modifier =
              Modifier
                .clip(RoundedCornerShape(50))
                .clickable {
                  val next =
                    if (musicSource == MusicSource.TOP_HITS) MusicSource.FULL_INDIE
                    else MusicSource.TOP_HITS
                  onSelectSource(next)
                }
                .testTag("toggle_music_source_button"),
          ) {
            Text(
              text = if (musicSource == MusicSource.TOP_HITS) "Top Hits" else "Full Indie",
              style = MaterialTheme.typography.labelMedium,
              color = AcidLime,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            )
          }
          IconButton(
            onClick = onRefresh,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("refresh_home_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = "Refresh music feed",
              tint = OffWhite,
            )
          }
        }
      }
    }

    item {
      LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(HOME_CATEGORIES) { category ->
          val selected = category == selectedCategory
          FilterChip(
            selected = selected,
            onClick = { onSelectCategory(category) },
            label = {
              Text(
                text = category.label,
                style = MaterialTheme.typography.labelLarge,
              )
            },
            shape = RoundedCornerShape(50),
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = AcidLime,
                selectedLabelColor = VoidBlack,
                containerColor = ElevatedGraphite,
                labelColor = OffWhite,
              ),
            border = null,
            modifier = Modifier.testTag("genre_chip_${category.name.lowercase()}"),
          )
        }
      }
    }

    if (selectedCategory != MusicCategory.ALL) {
      when (categoryTracksState) {
        is UiState.Loading -> {
          item {
            Box(Modifier.padding(horizontal = 16.dp)) {
              LoadingTrackPlaceholders(6)
            }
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
                icon = Icons.Rounded.MusicNote,
                title = "No ${selectedCategory.label} Tracks Found",
                subtitle = "Try another genre or refresh the feed.",
                actionLabel = "All Music",
                onAction = { onSelectCategory(MusicCategory.ALL) },
              )
            }
          } else {
            item {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = selectedCategory.label,
                    style = MaterialTheme.typography.titleLarge,
                  )
                  Text(
                    text = "${tracks.size} songs • ${selectedCategory.tagline}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate,
                  )
                }
                Button(
                  onClick = { onPlayQueue(tracks, 0) },
                  colors = ButtonDefaults.buttonColors(containerColor = AcidLime, contentColor = VoidBlack),
                  shape = RoundedCornerShape(24.dp),
                  modifier = Modifier.testTag("play_category_button"),
                ) {
                  Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Play", fontWeight = FontWeight.Bold)
                }
              }
            }
            itemsIndexed(tracks, key = { _, t -> t.id }) { index, track ->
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
      when (homeState) {
        is UiState.Loading -> {
          item {
            Box(Modifier.padding(horizontal = 16.dp)) {
              LoadingTrackPlaceholders(6)
            }
          }
        }
        is UiState.Error -> {
          item {
            ErrorRetryPanel(
              message = homeState.message,
              onRetry = onRefresh,
            )
          }
        }
        is UiState.Success -> {
          val feed = homeState.data

          if (feed.quickPicks.isNotEmpty()) {
            item {
              QuickPicksGrid(
                picks = feed.quickPicks,
                onPickClick = onOpenMix,
              )
            }
          }

          if (feed.editorialPlaylists.isNotEmpty()) {
            item {
              Text(
                text = "Popular playlists",
                style = MaterialTheme.typography.titleLarge,
                color = OffWhite,
                modifier = Modifier.padding(horizontal = 16.dp),
              )
            }
            item {
              LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                items(feed.editorialPlaylists, key = { it.id }) { mix ->
                  EditorialMixCard(
                    mix = mix,
                    onClick = { onOpenMix(mix) },
                  )
                }
              }
            }
          }

          if (feed.popSpotlight.isNotEmpty()) {
            item {
              HomeShelfHeader(
                title = "Today's biggest hits",
                onSeeAll = { onSelectCategory(MusicCategory.POP) },
              )
            }
            item {
              LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                itemsIndexed(feed.popSpotlight.take(12), key = { _, t -> "pop_${t.id}" }) { index, track ->
                  SpotlightTrackCard(
                    track = track,
                    isCurrentTrack = currentTrackId == track.id,
                    isPlaying = isPlaying,
                    onClick = { onPlayQueue(feed.popSpotlight, index) },
                  )
                }
              }
            }
          }

          if (feed.phonkSpotlight.isNotEmpty()) {
            item {
              HomeShelfHeader(
                title = "Phonk & Drift hits",
                onSeeAll = { onSelectCategory(MusicCategory.PHONK) },
              )
            }
            item {
              LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                itemsIndexed(feed.phonkSpotlight.take(12), key = { _, t -> "phonk_${t.id}" }) { index, track ->
                  SpotlightTrackCard(
                    track = track,
                    isCurrentTrack = currentTrackId == track.id,
                    isPlaying = isPlaying,
                    onClick = { onPlayQueue(feed.phonkSpotlight, index) },
                  )
                }
              }
            }
          }

          if (feed.funkSpotlight.isNotEmpty()) {
            item {
              HomeShelfHeader(
                title = "Funk & Baile mix",
                onSeeAll = { onSelectCategory(MusicCategory.FUNK) },
              )
            }
            item {
              LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
              ) {
                itemsIndexed(feed.funkSpotlight.take(12), key = { _, t -> "funk_${t.id}" }) { index, track ->
                  SpotlightTrackCard(
                    track = track,
                    isCurrentTrack = currentTrackId == track.id,
                    isPlaying = isPlaying,
                    onClick = { onPlayQueue(feed.funkSpotlight, index) },
                  )
                }
              }
            }
          }

          if (feed.trending.isNotEmpty()) {
            item {
              HomeShelfHeader(
                title = "Top charts right now",
                onSeeAll = { onSelectCategory(MusicCategory.TOP_CHARTS) },
              )
            }
            itemsIndexed(feed.trending.take(10), key = { _, t -> "chart_${t.id}" }) { index, track ->
              TrackRow(
                track = track,
                isCurrentTrack = currentTrackId == track.id,
                isPlaying = isPlaying,
                isLiked = sanitizeTrackId(track.id) in likedTrackIds,
                onPlayClick = { onPlayQueue(feed.trending, index) },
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

@Composable
private fun QuickPicksGrid(
  picks: List<EditorialMix>,
  onPickClick: (EditorialMix) -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    picks.chunked(2).forEach { pair ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        pair.forEach { mix ->
          Surface(
            modifier =
              Modifier
                .weight(1f)
                .height(56.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable { onPickClick(mix) }
                .testTag("quick_pick_${mix.id}"),
            color = ElevatedGraphite,
            shape = RoundedCornerShape(6.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              TrackArtwork(
                artworkUrl = mix.artworkUrl,
                contentDescription = mix.title,
                size = 56.dp,
                cornerRadius = 0.dp,
              )
              Spacer(Modifier.width(10.dp))
              Text(
                text = mix.title,
                style = MaterialTheme.typography.labelMedium,
                color = OffWhite,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(end = 8.dp),
              )
            }
          }
        }
        if (pair.size == 1) {
          Spacer(Modifier.weight(1f))
        }
      }
    }
  }
}

@Composable
private fun HomeShelfHeader(
  title: String,
  onSeeAll: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = title,
      style = MaterialTheme.typography.titleLarge,
      color = OffWhite,
      modifier = Modifier.weight(1f),
    )
    Text(
      text = "Show all",
      style = MaterialTheme.typography.labelMedium,
      color = MutedSlate,
      modifier =
        Modifier
          .clip(RoundedCornerShape(6.dp))
          .clickable(onClick = onSeeAll)
          .padding(horizontal = 6.dp, vertical = 4.dp),
    )
  }
}

@Composable
private fun MixDetailView(
  mix: EditorialMix,
  tracksState: UiState<List<Track>>,
  currentTrackId: String?,
  isPlaying: Boolean,
  likedTrackIds: Set<String>,
  onBack: () -> Unit,
  onRetry: () -> Unit,
  onPlayQueue: (List<Track>, Int) -> Unit,
  onToggleLike: (Track) -> Unit,
  onAddToPlaylist: (Track) -> Unit,
  contentPadding: PaddingValues,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding =
      PaddingValues(
        top = contentPadding.calculateTopPadding(),
        bottom = contentPadding.calculateBottomPadding() + 24.dp,
      ),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .background(
              Brush.verticalGradient(
                listOf(ElevatedGraphite, VoidBlack)
              )
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          IconButton(
            onClick = onBack,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("mix_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = "Back to home",
              tint = OffWhite,
            )
          }
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            TrackArtwork(
              artworkUrl = mix.artworkUrl,
              contentDescription = mix.title,
              size = 188.dp,
              cornerRadius = 10.dp,
            )
            Spacer(Modifier.height(16.dp))
            Text(
              text = mix.title,
              style = MaterialTheme.typography.headlineSmall,
              color = OffWhite,
            )
            if (mix.subtitle.isNotBlank()) {
              Spacer(Modifier.height(4.dp))
              Text(
                text = mix.subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSlate,
              )
            }
          }
        }
      }
    }

    when (tracksState) {
      is UiState.Loading -> {
        item { Box(Modifier.padding(horizontal = 16.dp)) { LoadingTrackPlaceholders(6) } }
      }
      is UiState.Error -> {
        item { ErrorRetryPanel(message = tracksState.message, onRetry = onRetry) }
      }
      is UiState.Success -> {
        val tracks = tracksState.data
        if (tracks.isEmpty()) {
          item {
            EmptyStatePanel(
              icon = Icons.Rounded.MusicNote,
              title = "No Tracks Available",
              subtitle = "Try another playlist or refresh.",
              actionLabel = "Back",
              onAction = onBack,
            )
          }
        } else {
          item {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "${tracks.size} songs",
                style = MaterialTheme.typography.bodyMedium,
                color = MutedSlate,
              )
              Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                OutlinedButton(
                  onClick = { onPlayQueue(tracks.shuffled(), 0) },
                  border = BorderStroke(1.dp, GraphiteStroke),
                  shape = RoundedCornerShape(24.dp),
                  modifier = Modifier.testTag("mix_shuffle_button"),
                ) {
                  Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = OffWhite, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Shuffle", color = OffWhite)
                }
                Surface(
                  shape = CircleShape,
                  color = AcidLime,
                  modifier =
                    Modifier
                      .size(52.dp)
                      .clip(CircleShape)
                      .clickable { onPlayQueue(tracks, 0) }
                      .testTag("mix_play_button"),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Rounded.PlayArrow,
                      contentDescription = "Play mix",
                      tint = VoidBlack,
                      modifier = Modifier.size(30.dp),
                    )
                  }
                }
              }
            }
          }
          itemsIndexed(tracks, key = { _, t -> "mix_${t.id}" }) { index, track ->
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
