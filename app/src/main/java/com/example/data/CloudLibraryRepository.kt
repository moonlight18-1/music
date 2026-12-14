package com.example.data

import android.content.Context
import com.example.R
import com.example.model.FavoriteTrack
import com.example.model.PlaylistTrack
import com.example.model.RecentPlay
import com.example.model.Track
import com.example.model.UserPlaylist
import com.example.model.sanitizeTrackId
import com.example.model.toHistoryCreatePayload
import com.example.model.toHistoryUpdatePayload
import com.example.model.toSnapshotPayload
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudLibraryRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(
    context: Context
  ) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireMatchingUserId(expectedUserId: String): String {
    val uid =
      auth.currentUser?.uid
        ?: throw IllegalStateException("User must be signed in with Google before accessing library.")
    check(uid == expectedUserId) { "Signed-in account changed; refusing cross-user access." }
    return uid
  }

  fun observeFavorites(userId: String): Flow<List<FavoriteTrack>> = flow {
    val path = "users/$userId/favorites"
    emitAll(
      db.collection("users")
        .document(userId)
        .collection("favorites")
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(
              FavoriteTrack::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error -> logFlowErrorAndRethrow(error, userId, path) }
    )
  }

  fun observePlaylists(userId: String): Flow<List<UserPlaylist>> = flow {
    val path = "users/$userId/playlists"
    emitAll(
      db.collection("users")
        .document(userId)
        .collection("playlists")
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(
              UserPlaylist::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error -> logFlowErrorAndRethrow(error, userId, path) }
    )
  }

  fun observePlaylistTracks(userId: String, playlistId: String): Flow<List<PlaylistTrack>> = flow {
    val path = "users/$userId/playlists/$playlistId/tracks"
    emitAll(
      db.collection("users")
        .document(userId)
        .collection("playlists")
        .document(playlistId)
        .collection("tracks")
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(
              PlaylistTrack::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }
        .catch { error -> logFlowErrorAndRethrow(error, userId, path) }
    )
  }

  fun observeHistory(userId: String): Flow<List<RecentPlay>> = flow {
    val path = "users/$userId/history"
    emitAll(
      db.collection("users")
        .document(userId)
        .collection("history")
        .snapshots()
        .map { snapshot ->
          snapshot
            .toObjects(
              RecentPlay::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            .sortedByDescending { it.playedAt ?: it.createdAt ?: Timestamp(0, 0) }
            .take(40)
        }
        .catch { error -> logFlowErrorAndRethrow(error, userId, path) }
    )
  }

  suspend fun toggleFavorite(
    userId: String,
    track: Track,
    currentlyLiked: Boolean,
  ): Result<Boolean> {
    val trackDocId = sanitizeTrackId(track.id)
    val path = "users/$userId/favorites/$trackDocId"
    return try {
      val uid = requireMatchingUserId(userId)
      require(track.streamUrl.isNotBlank()) { "Track stream URL is missing." }
      val docRef =
        db.collection("users").document(uid).collection("favorites").document(trackDocId)
      if (currentlyLiked) {
        docRef.delete().await()
        Result.success(false)
      } else {
        docRef.set(track.toSnapshotPayload(uid)).await()
        Result.success(true)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(
        e,
        if (currentlyLiked) OperationType.DELETE else OperationType.CREATE,
        path,
      )
      Result.failure(e)
    }
  }

  suspend fun createPlaylist(
    userId: String,
    name: String,
    description: String = "",
  ): Result<String> {
    var path = "users/$userId/playlists"
    return try {
      val uid = requireMatchingUserId(userId)
      val cleanName = name.trim()
      require(cleanName.isNotEmpty() && cleanName.length <= 80) {
        "Playlist name must be between 1 and 80 characters."
      }
      val cleanDesc = description.trim().take(300)
      val docRef = db.collection("users").document(uid).collection("playlists").document()
      path = docRef.path
      val payload =
        mapOf(
          "userId" to uid,
          "name" to cleanName,
          "description" to cleanDesc,
          "coverArtworkUrl" to "",
          "trackCount" to 0L,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      docRef.set(payload).await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun renamePlaylist(
    userId: String,
    playlistId: String,
    name: String,
    description: String,
  ): Result<Unit> {
    val path = "users/$userId/playlists/$playlistId"
    return try {
      val uid = requireMatchingUserId(userId)
      require(playlistId.isNotBlank()) { "Playlist ID is required." }
      val cleanName = name.trim()
      require(cleanName.isNotEmpty() && cleanName.length <= 80) {
        "Playlist name must be between 1 and 80 characters."
      }
      val cleanDesc = description.trim().take(300)
      db.collection("users")
        .document(uid)
        .collection("playlists")
        .document(playlistId)
        .update(
          mapOf(
            "name" to cleanName,
            "description" to cleanDesc,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deletePlaylist(userId: String, playlistId: String): Result<Unit> {
    val path = "users/$userId/playlists/$playlistId"
    return try {
      val uid = requireMatchingUserId(userId)
      require(playlistId.isNotBlank()) { "Playlist ID is required." }
      val playlistRef =
        db.collection("users").document(uid).collection("playlists").document(playlistId)
      val trackDocs = playlistRef.collection("tracks").get().await().documents
      val chunks = trackDocs.chunked(400)
      if (chunks.isEmpty()) {
        playlistRef.delete().await()
      } else {
        chunks.forEachIndexed { index, chunk ->
          val batch = db.batch()
          chunk.forEach { doc -> batch.delete(doc.reference) }
          if (index == chunks.lastIndex) {
            batch.delete(playlistRef)
          }
          batch.commit().await()
        }
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun addTrackToPlaylist(
    userId: String,
    playlistId: String,
    track: Track,
  ): Result<Boolean> {
    val trackDocId = sanitizeTrackId(track.id)
    val path = "users/$userId/playlists/$playlistId/tracks/$trackDocId"
    return try {
      val uid = requireMatchingUserId(userId)
      require(playlistId.isNotBlank()) { "Playlist ID is required." }
      require(track.streamUrl.isNotBlank()) { "Track stream URL is missing." }
      val playlistRef =
        db.collection("users").document(uid).collection("playlists").document(playlistId)
      val trackRef = playlistRef.collection("tracks").document(trackDocId)

      val existingTrack = trackRef.get().await()
      if (existingTrack.exists()) {
        return Result.success(false)
      }

      val playlistSnapshot = playlistRef.get().await()
      if (!playlistSnapshot.exists()) {
        return Result.failure(IllegalStateException("Playlist no longer exists."))
      }
      val currentCover = playlistSnapshot.getString("coverArtworkUrl").orEmpty()
      val nextCover = currentCover.ifBlank { track.artworkUrl.trim().take(600) }
      val currentCount = (playlistSnapshot.getLong("trackCount") ?: 0L).coerceIn(0L, 499L)

      val batch = db.batch()
      batch.set(trackRef, track.toSnapshotPayload(uid))
      batch.update(
        playlistRef,
        mapOf(
          "coverArtworkUrl" to nextCover,
          "trackCount" to currentCount + 1L,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()
      Result.success(true)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun removeTrackFromPlaylist(
    userId: String,
    playlistId: String,
    trackId: String,
    remainingTracks: List<Track>,
  ): Result<Unit> {
    val trackDocId = sanitizeTrackId(trackId)
    val path = "users/$userId/playlists/$playlistId/tracks/$trackDocId"
    return try {
      val uid = requireMatchingUserId(userId)
      val playlistRef =
        db.collection("users").document(uid).collection("playlists").document(playlistId)
      val trackRef = playlistRef.collection("tracks").document(trackDocId)
      val nextCover =
        remainingTracks.firstOrNull { sanitizeTrackId(it.id) != trackDocId }?.artworkUrl.orEmpty()
      val nextCount =
        remainingTracks.count { sanitizeTrackId(it.id) != trackDocId }.toLong().coerceIn(0L, 500L)

      val batch = db.batch()
      batch.delete(trackRef)
      batch.update(
        playlistRef,
        mapOf(
          "coverArtworkUrl" to nextCover.take(600),
          "trackCount" to nextCount,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun recordPlay(userId: String, track: Track): Result<Unit> {
    val trackDocId = sanitizeTrackId(track.id)
    val path = "users/$userId/history/$trackDocId"
    return try {
      val uid = requireMatchingUserId(userId)
      if (track.streamUrl.isBlank()) return Result.success(Unit)
      val docRef = db.collection("users").document(uid).collection("history").document(trackDocId)
      val snapshot = docRef.get().await()
      if (snapshot.exists()) {
        docRef.update(track.toHistoryUpdatePayload()).await()
      } else {
        docRef.set(track.toHistoryCreatePayload(uid)).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  private fun logFlowErrorAndRethrow(error: Throwable, userId: String, path: String) {
    val firestoreError =
      generateSequence(error) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
    if (firestoreError == null && error is CancellationException) throw error
    val exceptionToLog = firestoreError ?: (error as? Exception)
    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
      handleFirestoreError(exceptionToLog, OperationType.LIST, path)
    }
    throw error
  }
}
