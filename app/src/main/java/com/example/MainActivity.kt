package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.LocalLibraryRepository
import com.example.data.MusicCatalogRepository
import com.example.data.local.SoundPulseDatabase
import com.example.model.Track
import com.example.model.sanitizeTrackId
import com.example.player.PlayerControllerManager
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.PlaylistFormDialog
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.NowPlayingSheet
import com.example.ui.screens.PlaylistDetailScreen
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.OffWhite
import com.example.ui.theme.SoundPulseTheme
import com.example.ui.theme.VoidBlack
import com.example.viewmodel.CatalogViewModel
import com.example.viewmodel.LibraryViewModel
import com.example.viewmodel.UiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.serialization.Serializable

@Serializable data object DiscoverRoute

@Serializable data object ExploreRoute

@Serializable data object LibraryRoute

@Serializable data class PlaylistDetailRoute(val playlistId: String)

private data class TopLevelDestination(
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val route: Any,
  val testTag: String,
)

private val TOP_DESTINATIONS =
  listOf(
    TopLevelDestination(
      labelRes = R.string.nav_discover,
      selectedIcon = Icons.Rounded.Home,
      unselectedIcon = Icons.Outlined.Home,
      route = DiscoverRoute,
      testTag = "nav_discover",
    ),
    TopLevelDestination(
      labelRes = R.string.nav_explore,
      selectedIcon = Icons.Rounded.Search,
      unselectedIcon = Icons.Outlined.Search,
      route = ExploreRoute,
      testTag = "nav_explore",
    ),
    TopLevelDestination(
      labelRes = R.string.nav_library,
      selectedIcon = Icons.Rounded.LibraryMusic,
      unselectedIcon = Icons.Outlined.LibraryMusic,
      route = LibraryRoute,
      testTag = "nav_library",
    ),
  )

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent { SoundPulseTheme { SoundPulseShell() } }
  }
}

@Composable
private fun SoundPulseShell() {
  val context = LocalContext.current

  val catalogViewModel: CatalogViewModel =
    viewModel(
      factory = viewModelFactory { initializer { CatalogViewModel(MusicCatalogRepository()) } },
    )

  val libraryViewModel: LibraryViewModel =
    viewModel(
      factory =
        viewModelFactory {
          initializer {
            val app =
              checkNotNull(this[APPLICATION_KEY]) {
                "APPLICATION_KEY missing from CreationExtras"
              }
            val dao = SoundPulseDatabase.getInstance(app).libraryDao()
            LibraryViewModel(LocalLibraryRepository(dao))
          }
        },
    )

  val exportBackupLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
      if (uri != null) {
        libraryViewModel.exportBackup(context.contentResolver, uri)
      }
    }

  val importBackupLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        libraryViewModel.importBackup(context.contentResolver, uri)
      }
    }

  val playerManager =
    remember {
      PlayerControllerManager(
        context = context,
        onTrackChanged = { track -> libraryViewModel.recordPlay(track) },
        resolveTrack = { track -> catalogViewModel.refreshTrackIfNeeded(track) },
      )
    }

  DisposableEffect(playerManager) {
    playerManager.connect()
    onDispose { playerManager.disconnect() }
  }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

  val requestNotificationPermissionIfNeeded = {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      if (!granted) {
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    }
  }

  val playQueueWithNotification: (List<Track>, Int) -> Unit = { tracks, index ->
    requestNotificationPermissionIfNeeded()
    playerManager.playQueue(tracks, index)
  }

  val musicSource by catalogViewModel.musicSource.collectAsStateWithLifecycle()
  val homeState by catalogViewModel.homeState.collectAsStateWithLifecycle()
  val selectedHomeCategory by catalogViewModel.selectedHomeCategory.collectAsStateWithLifecycle()
  val homeCategoryTracks by catalogViewModel.homeCategoryTracks.collectAsStateWithLifecycle()
  val selectedMix by catalogViewModel.selectedMix.collectAsStateWithLifecycle()
  val mixTracksState by catalogViewModel.mixTracksState.collectAsStateWithLifecycle()
  val searchQuery by catalogViewModel.searchQuery.collectAsStateWithLifecycle()
  val searchResults by catalogViewModel.searchResults.collectAsStateWithLifecycle()
  val exploreCategory by catalogViewModel.exploreCategory.collectAsStateWithLifecycle()
  val exploreCategoryTracks by catalogViewModel.exploreCategoryTracks.collectAsStateWithLifecycle()

  val playlistsState by libraryViewModel.playlistsState.collectAsStateWithLifecycle()
  val favoritesState by libraryViewModel.favoritesState.collectAsStateWithLifecycle()
  val historyState by libraryViewModel.historyState.collectAsStateWithLifecycle()
  val likedTrackIds by libraryViewModel.likedTrackIds.collectAsStateWithLifecycle()
  val playerState by playerManager.uiState.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }
  LaunchedEffect(libraryViewModel) {
    libraryViewModel.toastMessages.collect { msg -> snackbarHostState.showSnackbar(msg) }
  }
  LaunchedEffect(playerState.errorMessage) {
    val msg = playerState.errorMessage
    if (!msg.isNullOrBlank()) {
      snackbarHostState.showSnackbar(msg)
      playerManager.clearError()
    }
  }

  var showNowPlaying by remember { mutableStateOf(false) }
  var pendingTrackForPlaylist by remember { mutableStateOf<Track?>(null) }
  var pendingCreatePlaylistTrack by remember { mutableStateOf<Track?>(null) }

  pendingTrackForPlaylist?.let { targetTrack ->
    val availablePlaylists = (playlistsState as? UiState.Success)?.data.orEmpty()
    AddToPlaylistSheet(
      track = targetTrack,
      playlists = availablePlaylists,
      onDismiss = { pendingTrackForPlaylist = null },
      onSelectPlaylist = { playlist ->
        pendingTrackForPlaylist = null
        libraryViewModel.addTrackToPlaylist(playlist.id, playlist.name, targetTrack)
      },
      onCreatePlaylistWithTrack = {
        pendingTrackForPlaylist = null
        pendingCreatePlaylistTrack = targetTrack
      },
    )
  }

  pendingCreatePlaylistTrack?.let { initialTrack ->
    PlaylistFormDialog(
      title = "Create playlist",
      confirmLabel = "Create & add",
      onDismiss = { pendingCreatePlaylistTrack = null },
      onConfirm = { name, desc ->
        pendingCreatePlaylistTrack = null
        libraryViewModel.createPlaylist(name, desc, initialTrack)
      },
    )
  }

  val navController = rememberNavController()
  val navBackStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = navBackStackEntry?.destination

  val navigateToTopDestination: (Any) -> Unit = { route ->
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavigationRail = maxWidth >= 600.dp

    Scaffold(
      containerColor = VoidBlack,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(snackbarHostState) },
      bottomBar = {
        if (!useNavigationRail) {
          Column(modifier = Modifier.fillMaxWidth()) {
            if (playerState.currentTrack != null) {
              val currentTrack = playerState.currentTrack!!
              MiniPlayerBar(
                playerState = playerState,
                isLiked = sanitizeTrackId(currentTrack.id) in likedTrackIds,
                onBarClick = { showNowPlaying = true },
                onPlayPauseClick = { playerManager.togglePlayPause() },
                onSkipNextClick = { playerManager.skipNext() },
                onLikeClick = { libraryViewModel.toggleFavorite(currentTrack) },
              )
            }
            NavigationBar(
              containerColor = CarbonSurface.copy(alpha = 0.96f),
              windowInsets = WindowInsets.navigationBars,
            ) {
              TOP_DESTINATIONS.forEach { dest ->
                val selected =
                  currentDestination?.hasRoute(dest.route::class) == true ||
                    (dest.route == LibraryRoute &&
                      currentDestination?.hasRoute(PlaylistDetailRoute::class) == true)
                NavigationBarItem(
                  selected = selected,
                  onClick = { navigateToTopDestination(dest.route) },
                  icon = {
                    Icon(
                      imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                      contentDescription = stringResource(dest.labelRes),
                    )
                  },
                  label = { Text(stringResource(dest.labelRes)) },
                  colors =
                    NavigationBarItemDefaults.colors(
                      selectedIconColor = OffWhite,
                      selectedTextColor = OffWhite,
                      indicatorColor = Color.Transparent,
                      unselectedIconColor = MutedSlate,
                      unselectedTextColor = MutedSlate,
                    ),
                  modifier = Modifier.testTag(dest.testTag),
                )
              }
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize()) {
        if (useNavigationRail) {
          NavigationRail(
            containerColor = CarbonSurface,
            modifier = Modifier.fillMaxHeight(),
          ) {
            TOP_DESTINATIONS.forEach { dest ->
              val selected =
                currentDestination?.hasRoute(dest.route::class) == true ||
                  (dest.route == LibraryRoute &&
                    currentDestination?.hasRoute(PlaylistDetailRoute::class) == true)
              NavigationRailItem(
                selected = selected,
                onClick = { navigateToTopDestination(dest.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = stringResource(dest.labelRes),
                  )
                },
                label = { Text(stringResource(dest.labelRes)) },
                colors =
                  NavigationRailItemDefaults.colors(
                    selectedIconColor = OffWhite,
                    selectedTextColor = OffWhite,
                    indicatorColor = Color.Transparent,
                    unselectedIconColor = MutedSlate,
                    unselectedTextColor = MutedSlate,
                  ),
                modifier = Modifier.testTag(dest.testTag),
              )
            }
          }
        }

        Box(modifier = Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
          val contentMaxModifier = Modifier.fillMaxSize().widthIn(max = 880.dp)
          val effectiveBottomPadding =
            if (useNavigationRail && playerState.currentTrack != null) {
              innerPadding.calculateBottomPadding() + 84.dp
            } else {
              innerPadding.calculateBottomPadding()
            }
          val screenPadding =
            PaddingValues(
              top = innerPadding.calculateTopPadding(),
              bottom = effectiveBottomPadding,
            )

          NavHost(
            navController = navController,
            startDestination = DiscoverRoute,
            modifier = contentMaxModifier,
          ) {
            composable<DiscoverRoute> {
              DiscoverScreen(
                musicSource = musicSource,
                homeState = homeState,
                selectedCategory = selectedHomeCategory,
                categoryTracksState = homeCategoryTracks,
                selectedMix = selectedMix,
                mixTracksState = mixTracksState,
                currentTrackId = playerState.currentTrack?.id,
                isPlaying = playerState.isPlaying,
                likedTrackIds = likedTrackIds,
                onSelectSource = catalogViewModel::setMusicSource,
                onSelectCategory = catalogViewModel::selectHomeCategory,
                onOpenMix = catalogViewModel::openMix,
                onCloseMix = catalogViewModel::closeMix,
                onRefresh = catalogViewModel::refreshHome,
                onPlayQueue = playQueueWithNotification,
                onToggleLike = libraryViewModel::toggleFavorite,
                onAddToPlaylist = { track -> pendingTrackForPlaylist = track },
                contentPadding = screenPadding,
              )
            }

            composable<ExploreRoute> {
              ExploreScreen(
                musicSource = musicSource,
                searchQuery = searchQuery,
                searchResultsState = searchResults,
                selectedCategory = exploreCategory,
                categoryTracksState = exploreCategoryTracks,
                currentTrackId = playerState.currentTrack?.id,
                isPlaying = playerState.isPlaying,
                likedTrackIds = likedTrackIds,
                onQueryChange = catalogViewModel::updateSearchQuery,
                onSelectSource = catalogViewModel::setMusicSource,
                onSelectCategory = catalogViewModel::selectExploreCategory,
                onPlayQueue = playQueueWithNotification,
                onToggleLike = libraryViewModel::toggleFavorite,
                onAddToPlaylist = { track -> pendingTrackForPlaylist = track },
                contentPadding = screenPadding,
              )
            }

            composable<LibraryRoute> {
              LibraryScreen(
                playlistsState = playlistsState,
                favoritesState = favoritesState,
                historyState = historyState,
                currentTrackId = playerState.currentTrack?.id,
                isPlaying = playerState.isPlaying,
                likedTrackIds = likedTrackIds,
                onCreatePlaylist = { name, desc -> libraryViewModel.createPlaylist(name, desc) },
                onOpenPlaylist = { playlistId ->
                  navController.navigate(PlaylistDetailRoute(playlistId))
                },
                onPlayQueue = playQueueWithNotification,
                onToggleLike = libraryViewModel::toggleFavorite,
                onAddToPlaylist = { track -> pendingTrackForPlaylist = track },
                onExportBackup = {
                  val stamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                  exportBackupLauncher.launch("soundpulse-backup-$stamp.json")
                },
                onImportBackup = {
                  importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                contentPadding = screenPadding,
              )
            }

            composable<PlaylistDetailRoute> { backStackEntry ->
              val route = backStackEntry.toRoute<PlaylistDetailRoute>()
              val playlist =
                (playlistsState as? UiState.Success)?.data?.firstOrNull { it.id == route.playlistId }
              val playlistTracksFlow =
                remember(route.playlistId) { libraryViewModel.observePlaylistTracks(route.playlistId) }
              val playlistTracksState by
                playlistTracksFlow.collectAsStateWithLifecycle(initialValue = UiState.Loading)

              PlaylistDetailScreen(
                playlist = playlist,
                playlistTracksState = playlistTracksState,
                currentTrackId = playerState.currentTrack?.id,
                isPlaying = playerState.isPlaying,
                likedTrackIds = likedTrackIds,
                onBack = { navController.popBackStack() },
                onRenamePlaylist = { name, desc ->
                  libraryViewModel.renamePlaylist(route.playlistId, name, desc)
                },
                onDeletePlaylist = {
                  libraryViewModel.deletePlaylist(route.playlistId) {
                    navController.popBackStack()
                  }
                },
                onPlayQueue = playQueueWithNotification,
                onToggleLike = libraryViewModel::toggleFavorite,
                onAddToPlaylist = { track -> pendingTrackForPlaylist = track },
                onRemoveTrack = { trackId, _ ->
                  libraryViewModel.removeTrackFromPlaylist(route.playlistId, trackId)
                },
                contentPadding = screenPadding,
              )
            }
          }

          if (useNavigationRail && playerState.currentTrack != null) {
            val currentTrack = playerState.currentTrack!!
            MiniPlayerBar(
              playerState = playerState,
              isLiked = sanitizeTrackId(currentTrack.id) in likedTrackIds,
              onBarClick = { showNowPlaying = true },
              onPlayPauseClick = { playerManager.togglePlayPause() },
              onSkipNextClick = { playerManager.skipNext() },
              onLikeClick = { libraryViewModel.toggleFavorite(currentTrack) },
              modifier =
                Modifier
                  .align(Alignment.BottomCenter)
                  .widthIn(max = 640.dp)
                  .padding(bottom = innerPadding.calculateBottomPadding()),
            )
          }
        }
      }
    }

    AnimatedVisibility(
      visible = showNowPlaying && playerState.currentTrack != null,
      enter = slideInVertically(initialOffsetY = { it }),
      exit = slideOutVertically(targetOffsetY = { it }),
    ) {
      val currentTrack = playerState.currentTrack
      if (currentTrack != null) {
        NowPlayingSheet(
          playerState = playerState,
          isLiked = sanitizeTrackId(currentTrack.id) in likedTrackIds,
          onClose = { showNowPlaying = false },
          onPlayPause = { playerManager.togglePlayPause() },
          onSkipNext = { playerManager.skipNext() },
          onSkipPrevious = { playerManager.skipPrevious() },
          onSeekTo = { pos -> playerManager.seekTo(pos) },
          onToggleShuffle = { playerManager.toggleShuffle() },
          onCycleRepeat = { playerManager.cycleRepeatMode() },
          onToggleLike = { libraryViewModel.toggleFavorite(it) },
          onAddToPlaylist = { track -> pendingTrackForPlaylist = track },
          onSelectQueueIndex = { idx -> playerManager.skipToQueueIndex(idx) },
        )
      }
    }
  }
}
