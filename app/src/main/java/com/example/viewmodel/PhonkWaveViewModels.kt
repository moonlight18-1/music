package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AudiusRepository
import com.example.data.CloudLibraryRepository
import com.example.data.HomeFeedData
import com.example.model.FavoriteTrack
import com.example.model.MusicCategory
import com.example.model.PlaylistTrack
import com.example.model.RecentPlay
import com.example.model.Track
import com.example.model.UserPlaylist
import com.example.model.sanitizeTrackId
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlin.coroutines.cancellation.CancellationException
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
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class CatalogViewModel(
  private val audiusRepository: AudiusRepository = AudiusRepository(),
) : ViewModel() {

  private val _homeState = MutableStateFlow<UiState<HomeFeedData>>(UiState.Loading)
  val homeState: StateFlow<UiState<HomeFeedData>> = _homeState.asStateFlow()

  private val _selectedHomeCategory = MutableStateFlow(MusicCategory.ALL)
  val selectedHomeCategory: StateFlow<MusicCategory> = _selectedHomeCategory.asStateFlow()

  private val _homeCategoryTracks = MutableStateFlow<UiState<List<Track>>>(UiState.Success(emptyList()))
  val homeCategoryTracks: StateFlow<UiState<List<Track>>> = _homeCategoryTracks.asStateFlow()

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _exploreCategory = MutableStateFlow<MusicCategory?>(null)
  val exploreCategory: StateFlow<MusicCategory?> = _exploreCategory.asStateFlow()

  private val _exploreCategoryTracks = MutableStateFlow<UiState<List<Track>>>(UiState.Success(emptyList()))
  val exploreCategoryTracks: StateFlow<UiState<List<Track>>> = _exploreCategoryTracks.asStateFlow()

  val searchResults: StateFlow<UiState<List<Track>>> =
    _searchQuery
      .map { it.trim() }
      .debounce(350L)
      .distinctUntilChanged()
      .flatMapLatest { query ->
        flow {
          if (query.isEmpty()) {
            emit(UiState.Success(emptyList()))
          } else {
            emit(UiState.Loading)
            val result = audiusRepository.searchTracks(query)
            result.fold(
              onSuccess = { emit(UiState.Success(it)) },
              onFailure = { err ->
                emit(UiState.Error(err.localizedMessage ?: "Failed to search Audius tracks."))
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

  fun refreshHome() {
    viewModelScope.launch {
      _homeState.value = UiState.Loading
      audiusRepository.fetchHomeSections().fold(
        onSuccess = { _homeState.value = UiState.Success(it) },
        onFailure = { err ->
          _homeState.value =
            UiState.Error(err.localizedMessage ?: "Unable to connect to Audius music catalog.")
        },
      )
    }
  }

  fun selectHomeCategory(category: MusicCategory) {
    _selectedHomeCategory.value = category
    if (category == MusicCategory.ALL) {
      _homeCategoryTracks.value = UiState.Success(emptyList())
      return
    }
    viewModelScope.launch {
      _homeCategoryTracks.value = UiState.Loading
      audiusRepository.fetchCategoryTracks(category).fold(
        onSuccess = { _homeCategoryTracks.value = UiState.Success(it) },
        onFailure = { err ->
          _homeCategoryTracks.value =
            UiState.Error(err.localizedMessage ?: "Failed to load ${category.label} tracks.")
        },
      )
    }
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
    viewModelScope.launch {
      _exploreCategoryTracks.value = UiState.Loading
      audiusRepository.fetchCategoryTracks(category).fold(
        onSuccess = { _exploreCategoryTracks.value = UiState.Success(it) },
        onFailure = { err ->
          _exploreCategoryTracks.value =
            UiState.Error(err.localizedMessage ?: "Failed to load ${category.label}.")
        },
      )
    }
  }
}

class LibraryViewModel(
  private val repository: CloudLibraryRepository,
  private val currentUserId: String,
) : ViewModel() {

  private val _toastMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
  val toastMessages: SharedFlow<String> = _toastMessages.asSharedFlow()

  val favoritesState: StateFlow<UiState<List<FavoriteTrack>>> =
    repository
      .observeFavorites(currentUserId)
      .toUiStateFlow("Failed to sync liked tracks")
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val playlistsState: StateFlow<UiState<List<UserPlaylist>>> =
    repository
      .observePlaylists(currentUserId)
      .toUiStateFlow("Failed to sync playlists")
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val historyState: StateFlow<UiState<List<RecentPlay>>> =
    repository
      .observeHistory(currentUserId)
      .toUiStateFlow("Failed to sync play history")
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
      .observePlaylistTracks(currentUserId, playlistId)
      .toUiStateFlow("Failed to load playlist tracks")

  fun isLiked(trackId: String): Boolean = sanitizeTrackId(trackId) in likedTrackIds.value

  fun toggleFavorite(track: Track) {
    val currentlyLiked = isLiked(track.id)
    viewModelScope.launch {
      repository.toggleFavorite(currentUserId, track, currentlyLiked).fold(
        onSuccess = { nowLiked ->
          _toastMessages.tryEmit(
            if (nowLiked) "Saved to Liked Tracks" else "Removed from Liked Tracks"
          )
        },
        onFailure = { err ->
          _toastMessages.tryEmit(err.localizedMessage ?: "Unable to update liked tracks.")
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
      repository.createPlaylist(currentUserId, name, description).fold(
        onSuccess = { newPlaylistId ->
          if (initialTrack != null) {
            repository.addTrackToPlaylist(currentUserId, newPlaylistId, initialTrack).fold(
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
      repository.renamePlaylist(currentUserId, playlistId, name, description).fold(
        onSuccess = { _toastMessages.tryEmit("Playlist updated") },
        onFailure = { err ->
          _toastMessages.tryEmit(err.localizedMessage ?: "Unable to update playlist.")
        },
      )
    }
  }

  fun deletePlaylist(playlistId: String, onDeleted: () -> Unit = {}) {
    viewModelScope.launch {
      repository.deletePlaylist(currentUserId, playlistId).fold(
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
      repository.addTrackToPlaylist(currentUserId, playlistId, track).fold(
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
    remainingTracks: List<Track>,
  ) {
    viewModelScope.launch {
      repository.removeTrackFromPlaylist(currentUserId, playlistId, trackId, remainingTracks).fold(
        onSuccess = { _toastMessages.tryEmit("Removed from playlist") },
        onFailure = { err ->
          _toastMessages.tryEmit(err.localizedMessage ?: "Unable to remove track.")
        },
      )
    }
  }

  fun recordPlay(track: Track) {
    viewModelScope.launch {
      repository.recordPlay(currentUserId, track)
    }
  }

  private fun <T> Flow<T>.toUiStateFlow(fallbackMessage: String): Flow<UiState<T>> =
    map<T, UiState<T>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, fallbackMessage, rootError)
        emit(UiState.Error(rootError.localizedMessage ?: fallbackMessage))
      }

  private companion object {
    const val TAG = "LibraryVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}
