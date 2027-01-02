package com.saurav.pixelmusic.data.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistTransitionDao {
    @Upsert
    suspend fun upsert(transition: PlaylistTransition)

    @Upsert
    suspend fun upsertAll(transitions: List<PlaylistTransition>)

    @Query("SELECT * FROM playlist_transition")
    suspend fun getAllOnce(): List<PlaylistTransition>

    @Query("SELECT id FROM playlists")
    suspend fun getExistingPlaylistIds(): List<String>

    @Query("SELECT * FROM playlist_transition WHERE playlistId = :playlistId")
    fun observeForPlaylist(playlistId: String): Flow<List<PlaylistTransition>>

    @Query("SELECT * FROM playlist_transition WHERE playlistId = :playlistId AND fromSongId = :fromSongId AND toSongId = :toSongId LIMIT 1")
    suspend fun getForPair(playlistId: String, fromSongId: String, toSongId: String): PlaylistTransition?

    @Query("DELETE FROM playlist_transition WHERE playlistId = :playlistId AND fromSongId = :fromSongId AND toSongId = :toSongId")
    suspend fun deletePair(playlistId: String, fromSongId: String, toSongId: String)

    @Query("DELETE FROM playlist_transition")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(transitions: List<PlaylistTransition>) {
        clearAll()
        if (transitions.isEmpty()) return
        val validPlaylistIds = getExistingPlaylistIds().toHashSet()
        val validTransitions = transitions.filter { it.playlistId in validPlaylistIds }
        if (validTransitions.isNotEmpty()) {
            upsertAll(validTransitions)
        }
    }
}
