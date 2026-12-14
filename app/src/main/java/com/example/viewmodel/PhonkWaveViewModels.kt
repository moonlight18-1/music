package com.example.viewmodel

import android.content.ContentResolver
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.HomeFeedData
import com.example.data.LocalLibraryRepository
import com.example.data.MusicCatalogRepository
import com.example.model.EditorialMix
import com.example.model.FavoriteTrack
import com.example.model.MusicCategory
import com.example.model.MusicSource
import com.example.model.PlaylistTrack
import com.example.model.RecentPlay
import com.example.model.Track
import com.example.model.UserPlaylist
import com.example.model.sanitizeTrackId
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class CatalogViewModel(
  private val catalogRepository: MusicCatalogRepository = MusicCatalogRepository(),
) : ViewModel() {

  private val _musicSource = MutableStateFlow(MusicSource.TOP_HITS)
  val musicSource: StateFlow<MusicSource> = _musicSource.asStateFlow()

  private val _homeState = MutableStateFlow<UiState<HomeFeedData>>(UiState.Loading)
  val homeState: StateFlow<UiState<HomeFeedData>> = _homeState.asStateFlow()

  private val _selectedHomeCategory = MutableStateFlow(MusicCategory.ALL)
  val selectedHomeCategory: StateFlow<MusicCategory> = _selectedHomeCategory.asStateFlow()

  private val _homeCategoryTracks = MutableStateFlow<UiState<List<Track>>>(UiState.Success(emptyList()))
  val homeCategoryTracks: StateFlow<UiState<List<Track>>> = _homeCategoryTracks.asStateFlow()

  private val _selectedMix = MutableStateFlow<EditorialMix?>(null)
  val selectedMix: StateFlow<EditorialMix?> = _selectedMix.asStateFlow()

  private val _mixTracksState = MutableStateFlow<UiState<List<Track>>>(UiState.Success(emptyList()))
  val mixTracksState: StateFlow<UiState<List<Track>>> = _mixTracksState.asStateFlow()

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _exploreCategory = MutableStateFlow<MusicCategory?>(null)
  val exploreCategory: StateFlow<MusicCategory?> = _exploreCategory.asStateFlow()

  private val _exploreCategoryTracks = MutableStateFlow<UiState<List<Track>>>(UiState.Success(emptyList()))
  val exploreCategoryTracks: StateFlow<UiState<List<Track>>> = _exploreCategoryTracks.asStateFlow()

  val searchResults: StateFlow<UiState<List<Track>>> =
    combine(
      _musicSource,
      _searchQuery.map { it.trim() }.debounce(350L).distinctUntilChanged(),
    ) { source, query -> source to query }
      .flatMapLatest { (source, query) ->
        flow {
          if (query.isEmpty()) {
            emit(UiState.Success(emptyList()))
          } else {
            emit(UiState.Loading)
            val result = catalogRepository.searchTracks(source, query)
            result.fold(
              onSuccess = { emit(UiState.Success(it)) },
              onFailure = { err ->
                emit(UiState.Error(err.localizedMessage ?: "Failed to search tracks."))
              },
            )
          }
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Success(emptyList()),
      )

  init {
    refreshHome()
  }

  fun setMusicSource(source: MusicSource) {
    if (_musicSource.value == source) return
    _musicSource.value = source
    _selectedMix.value = null
    refreshHome()
    val homeCat = _selectedHomeCategory.value
    if (homeCat != MusicCategory.ALL) {
      selectHomeCategory(homeCat)
    }
    val expCat = _exploreCategory.value
    if (expCat != null) {
      selectExploreCategory(expCat)
    }
  }

  fun refreshHome() {
    val source = _musicSource.value
    viewModelScope.launch {
      _homeState.value = UiState.Loading
      catalogRepository.fetchHomeSections(source).fold(
        onSuccess = { _homeState.value = UiState.Success(it) },
        onFailure = { err ->
          _homeState.value =
            UiState.Error(err.localizedMessage ?: "Unable to connect to music catalog.")
        },
      )
    }
  }

  fun selectHomeCategory(category: MusicCategory) {
    _selectedHomeCategory.value = category
    _selectedMix.value = null
    if (category == MusicCategory.ALL) {
      _homeCategoryTracks.value = UiState.Success(emptyList())
      return
    }
    val source = _musicSource.value
    viewModelScope.launch {
      _homeCategoryTracks.value = UiState.Loading
      catalogRepository.fetchCategoryTracks(source, category).fold(
        onSuccess = { _homeCategoryTracks.value = UiState.Success(it) },
        onFailure = { err ->
          _homeCategoryTracks.value =
            UiState.Error(err.localizedMessage ?: "Failed to load ${category.label} tracks.")
        },
      )
    }
  }

  fun openMix(mix: EditorialMix) {
    _selectedMix.value = mix
    val source = _musicSource.value
    viewModelScope.launch {
      _mixTracksState.value = UiState.Loading
      catalogRepository.fetchMixTracks(source, mix).fold(
        onSuccess = { _mixTracksState.value = UiState.Success(it) },
        onFailure = { err ->
          _mixTracksState.value =
            UiState.Error(err.localizedMessage ?: "Failed to load ${mix.title}.")
        },
      )
    }
  }

  fun closeMix() {
    _selectedMix.value = null
  }

  fun updateSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun selectExploreCategory(category: MusicCategory?) {
    _exploreCategory.value = category
    if (category == null) {
      _exploreCategoryTracks.value = UiState.Success(emptyList())
      return
    }
    val source = _musicSource.value
    viewModelScope.launch {
      _exploreCategoryTracks.value = UiState.Loading
      catalogRepository.fetchCategoryTracks(source, category).fold(
        onSuccess = { _exploreCategoryTracks.value = UiState.Success(it) },
        onFailure = { err ->
          _exploreCategoryTracks.value =
            UiState.Error(err.localizedMessage ?: "Failed to load ${category.label}.")
        },
      )
    }
  }

  suspend fun refreshTrackIfNeeded(track: Track): Track =
    catalogRepository.refreshTrackIfNeeded(track)
}

class LibraryViewModel(
  private val repository: LocalLibraryRepository,
) : ViewModel() {

  private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

  val favoritesState: StateFlow<UiState<List<FavoriteTrack>>> =
    repository
      .observeFavorites()
      .toUiStateFlow("Failed to load liked tracks")
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val playlistsState: StateFlow<UiState<List<UserPlaylist>>> =
    repository
      .observePlaylists()
      .toUiStateFlow("Failed to load playlists")
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val historyState: StateFlow<UiState<List<RecentPlay>>> =
    repository
      .observeHistory()
      .toUiStateFlow("Failed to load play history")
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val likedTrackIds: StateFlow<Set<String>> =
    favoritesState
      .map { state ->
        if (state is UiState.Success) {
          state.data.map { sanitizeTrackId(it.trackId.ifBlank { it.id }) }.toSet()
        } else {
          emptySet()
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptySet(),
      )

  fun observePlaylistTracks(playlistId: String): Flow<UiState<List<PlaylistTrack>>> =
    repository
      .observePlaylistTracks(playlistId)
      .toUiStateFlow("Failed to load playlist tracks")

  fun isLiked(trackId: String): Boolean = sanitizeTrackId(trackId) in likedTrackIds.value

  fun toggleFavorite(track: Track) {
    val currentlyLiked = isLiked(track.id)
    viewModelScope.launch {
      repository.toggleFavorite(track, currentlyLiked).fold(
        onSuccess = { nowLiked ->
          _toastMessages.tryEmit(
            if (nowLiked) "Saved to Liked Songs" else "Removed from Liked Songs"
          )
        },
        onFailure = { err ->
          _toastMessages.tryEmit(err.localizedMessage ?: "Unable to update liked songs.")
        },
      )
    }
  }

  fun createPlaylist(
    name: String,
    description: String = "",
    initialTrack: Track? = null,
  ) {
    viewModelScope.launch {
      repository.createPlaylist(name, description).fold(
        onSuccess = { newPlaylistId ->
          if (initialTrack != null) {
            repository.addTrackToPlaylist(newPlaylistId, initialTrack).fold(
              onSuccess = {
                _toastMessages.tryEmit("Created \"$name\" and added track")
              },
              onFailure = { err ->
                _toastMessages.tryEmit(err.localizedMessage ?: "Created playlist, track add failed.")
              },
            )
          } else {
            _toastMessages.tryEmit("Created playlist \"$name\"")
          }
        },
        onFailure = { err ->
          _toastMessages.tryEmit(err.localizedMessage ?: "Unable to create playlist.")
        },
      )
    }
  }

  fun renamePlaylist(playlistId: String, name: String, description: String) {
    viewModelScope.launch {
      repository.renamePlaylist(playlistId, name, description).fold(
        onSuccess = { _toastMessages.tryEmit("Playlist updated") },
        onFailure = { err ->
          _toastMessages.tryEmit(err.localizedMessage ?: "Unable to update playlist.")
        },
      )
    }
  }

  fun deletePlaylist(playlistId: String, onDeleted: () -> Unit = {}) {
    viewModelScope.launch {
      repository.deletePlaylist(playlistId).fold(
        onSuccess = {
          _toastMessages.tryEmit("Playlist deleted")
          onDeleted()
        },
        onFailure = { err ->
          _toastMessages.tryEmit(err.localizedMessage ?: "Unable to delete playlist.")
        },
      )
    }
  }

  fun addTrackToPlaylist(playlistId: String, playlistName: String, track: Track) {
    viewModelScope.launch {
      repository.addTrackToPlaylist(playlistId, track).fold(
        onSuccess = { added ->
          _toastMessages.tryEmit(
            if (added) "Added to \"$playlistName\"" else "Already in \"$playlistName\""
          )
        },
        onFailure = { err ->
          _toastMessages.tryEmit(err.localizedMessage ?: "Unable to add track to playlist.")
        },
      )
    }
  }

  fun removeTrackFromPlaylist(
    playlistId: String,
    trackId: String,
  ) {
    viewModelScope.launch {
      repository.removeTrackFromPlaylist(playlistId, trackId).fold(
        onSuccess = { _toastMessages.tryEmit("Removed from playlist") },
        onFailure = { err ->
          _toastMessages.tryEmit(err.localizedMessage ?: "Unable to remove track.")
        },
      )
    }
  }

  fun recordPlay(track: Track) {
    viewModelScope.launch {
      repository.recordPlay(track)
    }
  }

  fun exportBackup(contentResolver: ContentResolver, uri: Uri) {
    viewModelScope.launch {
      repository.exportBackupJson().fold(
        onSuccess = { jsonText ->
          try {
            withContext(Dispatchers.IO) {
              contentResolver.openOutputStream(uri)?.use { stream ->
                stream.write(jsonText.toByteArray(Charsets.UTF_8))
              } ?: throw IOException("Unable to open destination file.")
            }
            _toastMessages.tryEmit("Backup exported successfully")
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            Log.w(TAG, "Backup export failed", e)
            _toastMessages.tryEmit(e.localizedMessage ?: "Failed to export backup file.")
          }
        },
        onFailure = { err ->
          _toastMessages.tryEmit(err.localizedMessage ?: "Failed to prepare backup data.")
        },
      )
    }
  }

  fun importBackup(contentResolver: ContentResolver, uri: Uri) {
    viewModelScope.launch {
      try {
        val rawJson =
          withContext(Dispatchers.IO) {
            contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
              ?: throw IOException("Unable to read selected file.")
          }
        repository.importBackupJson(rawJson).fold(
          onSuccess = { summary ->
            _toastMessages.tryEmit(
              "Imported ${summary.playlistsProcessed} playlists (${summary.tracksAdded} tracks) & ${summary.favoritesAdded} liked songs"
            )
          },
          onFailure = { err ->
            Log.w(TAG, "Backup import failed", err)
            _toastMessages.tryEmit("Invalid backup file: ${err.localizedMessage ?: "unable to parse JSON"}")
          },
        )
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.w(TAG, "Failed reading backup file", e)
        _toastMessages.tryEmit(e.localizedMessage ?: "Failed to read backup file.")
      }
    }
  }

  private fun <T> Flow<T>.toUiStateFlow(fallbackMessage: String): Flow<UiState<T>> =
    map<T, UiState<T>> { UiState.Success(it) }
      .catch { error ->
        if (error is CancellationException) throw error
        Log.w(TAG, fallbackMessage, error)
        emit(UiState.Error(error.localizedMessage ?: fallbackMessage))
      }

  private companion object {
    const val TAG = "LibraryVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
