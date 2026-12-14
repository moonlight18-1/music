package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.HomeFeedData
import com.example.model.MusicCategory
import com.example.model.Track
import com.example.model.sanitizeTrackId
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErrorRetryPanel
import com.example.ui.components.LoadingTrackPlaceholders
import com.example.ui.components.SpotlightTrackCard
import com.example.ui.components.TrackRow
import com.example.ui.theme.AcidLime
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElevatedGraphite
import com.example.ui.theme.GraphiteStroke
import com.example.ui.theme.HyperMagenta
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.VoidBlack
import com.example.viewmodel.UiState

private val HOME_CATEGORIES =
  listOf(
    MusicCategory.ALL,
    MusicCategory.PHONK,
    MusicCategory.DRIFT_PHONK,
    MusicCategory.BRAZILIAN_PHONK,
    MusicCategory.FUNK,
    MusicCategory.ELECTRO_FUNK,
    MusicCategory.BRAZILIAN_FUNK,
    MusicCategory.ELECTRONIC,
    MusicCategory.HIP_HOP,
    MusicCategory.SYNTHWAVE,
    MusicCategory.LO_FI,
  )

@Composable
fun DiscoverScreen(
  homeState: UiState<HomeFeedData>,
  selectedCategory: MusicCategory,
  categoryTracksState: UiState<List<Track>>,
  currentTrackId: String?,
  isPlaying: Boolean,
  likedTrackIds: Set<String>,
  onSelectCategory: (MusicCategory) -> Unit,
  onRefresh: () -> Unit,
  onPlayQueue: (List<Track>, Int) -> Unit,
  onToggleLike: (Track) -> Unit,
  onAddToPlaylist: (Track) -> Unit,
  contentPadding: PaddingValues,
  modifier: Modifier = Modifier,
) {
  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(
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
        Column {
          Text(
            text = "SOUNDPULSE",
            style = MaterialTheme.typography.headlineMedium,
            color = AcidLime,
          )
          Text(
            text = "Full-Length Music Stream",
            style = MaterialTheme.typography.bodySmall,
            color = MutedSlate,
          )
        }
        IconButton(
          onClick = onRefresh,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("refresh_home_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = "Refresh music feed",
            tint = AcidLime,
          )
        }
      }
    }

    item {
      HeroBannerCard(
        homeState = homeState,
        onPlayTrending = { tracks ->
          if (tracks.isNotEmpty()) onPlayQueue(tracks, 0)
        },
        onShuffleAll = { tracks ->
          if (tracks.isNotEmpty()) onPlayQueue(tracks.shuffled(), 0)
        },
      )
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
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = AcidLime,
                selectedLabelColor = VoidBlack,
                containerColor = ElevatedGraphite,
                labelColor = MaterialTheme.colorScheme.onSurface,
              ),
            border =
              FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = selected,
                borderColor = GraphiteStroke,
                selectedBorderColor = AcidLime,
              ),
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
              LoadingTrackPlaceholders(5)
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
                icon = Icons.Rounded.Bolt,
                title = "No ${selectedCategory.label} Tracks Found",
                subtitle = "Try another genre or refresh the music feed.",
                actionLabel = "All Genres",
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
                    text = "${tracks.size} tracks • ${selectedCategory.tagline}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedSlate,
                  )
                }
                Button(
                  onClick = { onPlayQueue(tracks.shuffled(), 0) },
                  colors = ButtonDefaults.buttonColors(containerColor = AcidLime, contentColor = VoidBlack),
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.testTag("shuffle_category_button"),
                ) {
                  Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Shuffle")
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
                modifier = Modifier.padding(horizontal = 16.dp),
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

          if (feed.trending.isNotEmpty()) {
            item {
              SectionHeader(
                title = "Trending Worldwide",
                subtitle = "Top full-length tracks streaming right now",
                accent = CyberCyan,
              )
            }
            itemsIndexed(feed.trending.take(10), key = { _, t -> "trending_top_${t.id}" }) { index, track ->
              TrackRow(
                track = track,
                isCurrentTrack = currentTrackId == track.id,
                isPlaying = isPlaying,
                isLiked = sanitizeTrackId(track.id) in likedTrackIds,
                onPlayClick = { onPlayQueue(feed.trending, index) },
                onLikeClick = { onToggleLike(track) },
                onAddToPlaylistClick = { onAddToPlaylist(track) },
                modifier = Modifier.padding(horizontal = 16.dp),
              )
            }
          }

          item {
            DualGenreSpotlightBanners(
              onPhonkClick = { onSelectCategory(MusicCategory.PHONK) },
              onFunkClick = { onSelectCategory(MusicCategory.FUNK) },
            )
          }

          if (feed.phonkSpotlight.isNotEmpty()) {
            item {
              SectionHeader(
                title = "Phonk & Drift",
                subtitle = "Heavy 808s, drift rhythms & street tempo",
                accent = AcidLime,
                onSeeAll = { onSelectCategory(MusicCategory.PHONK) },
              )
            }
            item {
              LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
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
              SectionHeader(
                title = "Funk & Groove",
                subtitle = "Synth basslines, slap bounce & baile energy",
                accent = HyperMagenta,
                onSeeAll = { onSelectCategory(MusicCategory.FUNK) },
              )
            }
            item {
              LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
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
        }
      }
    }
  }
}

@Composable
private fun HeroBannerCard(
  homeState: UiState<HomeFeedData>,
  onPlayTrending: (List<Track>) -> Unit,
  onShuffleAll: (List<Track>) -> Unit,
) {
  val feed = (homeState as? UiState.Success)?.data
  val combinedTracks =
    feed?.let { (it.trending + it.phonkSpotlight + it.funkSpotlight).distinctBy { t -> t.id } }.orEmpty()
  Box(
    modifier =
      Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .height(190.dp)
        .clip(RoundedCornerShape(22.dp))
        .border(1.dp, AcidLime.copy(alpha = 0.5f), RoundedCornerShape(22.dp)),
  ) {
    Image(
      painter = painterResource(id = R.drawable.img_hero_phonkwave_1797217804746),
      contentDescription = "SoundPulse featured music banner",
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize(),
    )
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(
            Brush.horizontalGradient(
              colors = listOf(VoidBlack.copy(alpha = 0.92f), VoidBlack.copy(alpha = 0.45f), Color.Transparent)
            )
          )
    )
    Column(
      modifier = Modifier.fillMaxSize().padding(18.dp),
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      Surface(
        shape = RoundedCornerShape(8.dp),
        color = AcidLime,
      ) {
        Text(
          text = "FEATURED STREAMS",
          style = MaterialTheme.typography.labelSmall,
          color = VoidBlack,
          fontWeight = FontWeight.Bold,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
      }
      Column {
        Text(
          text = "Unlimited Music\nFull-Length Streams",
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Button(
            onClick = { feed?.trending?.let(onPlayTrending) },
            enabled = feed != null && feed.trending.isNotEmpty(),
            colors = ButtonDefaults.buttonColors(containerColor = AcidLime, contentColor = VoidBlack),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag("hero_play_trending_button"),
          ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Play Trending")
          }
          OutlinedButton(
            onClick = { onShuffleAll(combinedTracks) },
            enabled = combinedTracks.isNotEmpty(),
            border = BorderStroke(1.dp, HyperMagenta),
            colors = ButtonDefaults.outlinedButtonColors(
              containerColor = VoidBlack.copy(alpha = 0.65f),
              contentColor = HyperMagenta,
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag("hero_shuffle_mix_button"),
          ) {
            Text("Shuffle Mix", fontWeight = FontWeight.Bold)
          }
        }
      }
    }
  }
}

@Composable
private fun DualGenreSpotlightBanners(
  onPhonkClick: () -> Unit,
  onFunkClick: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    GenreMiniBanner(
      title = "PHONK",
      subtitle = "Drift & Memphis",
      imageRes = R.drawable.img_genre_phonk_1797217805512,
      accent = AcidLime,
      onClick = onPhonkClick,
      modifier = Modifier.weight(1f).testTag("banner_phonk"),
    )
    GenreMiniBanner(
      title = "FUNK",
      subtitle = "Electro & Baile",
      imageRes = R.drawable.img_genre_funk_1797217807468,
      accent = HyperMagenta,
      onClick = onFunkClick,
      modifier = Modifier.weight(1f).testTag("banner_funk"),
    )
  }
}

@Composable
private fun GenreMiniBanner(
  title: String,
  subtitle: String,
  imageRes: Int,
  accent: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier =
      modifier
        .height(104.dp)
        .clip(RoundedCornerShape(18.dp))
        .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
        .clickable(onClick = onClick),
  ) {
    Image(
      painter = painterResource(id = imageRes),
      contentDescription = "$title genre artwork",
      contentScale = ContentScale.Crop,
      modifier = Modifier.fillMaxSize(),
    )
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(
            Brush.verticalGradient(
              listOf(VoidBlack.copy(alpha = 0.25f), VoidBlack.copy(alpha = 0.88f))
            )
          )
    )
    Column(
      modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
    ) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = accent,
        maxLines = 1,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun SectionHeader(
  title: String,
  subtitle: String,
  accent: Color,
  onSeeAll: (() -> Unit)? = null,
) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MutedSlate,
      )
    }
    if (onSeeAll != null) {
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = CarbonSurface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        modifier = Modifier.clickable(onClick = onSeeAll),
      ) {
        Text(
          text = "See all",
          style = MaterialTheme.typography.labelMedium,
          color = accent,
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
        )
      }
    }
  }
}
