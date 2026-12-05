package cn.amsakayuri.music.account

import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow

data class NeteasePlaylist(
    val id: Long,
    val name: String,
    val coverUrl: String?,
    val trackCount: Int,
)

data class NeteasePlaylistState(
    val items: List<NeteasePlaylist> = emptyList(),
    val syncing: Boolean = false,
    val syncFailed: Boolean = false,
)

data class NeteasePlaylistTrack(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String = "",
    val coverUrl: String? = null,
    val durationMs: Long = 0,
)

data class NeteasePlaylistDetails(
    val playlist: NeteasePlaylist,
    val cover: ImageBitmap?,
    val tracks: List<NeteasePlaylistTrack>,
)

data class NeteasePlaylistTrackPage(val playlist: NeteasePlaylist, val tracks: List<NeteasePlaylistTrack>)

interface NeteasePlaylists {
    val playlistState: StateFlow<NeteasePlaylistState>
    suspend fun loadPlaylistCover(url: String): ImageBitmap?

    suspend fun refreshPlaylists()
    suspend fun getPlaylistDetails(playlistId: Long): NeteasePlaylistDetails
    fun playlistTrackPages(playlistId: Long): Flow<NeteasePlaylistTrackPage> = flow {
        val details = getPlaylistDetails(playlistId)
        emit(NeteasePlaylistTrackPage(details.playlist, details.tracks))
    }
    suspend fun createPlaylist(name: String, isPrivate: Boolean = false): Long
    suspend fun deletePlaylist(playlistId: Long)
    suspend fun addTracks(playlistId: Long, trackIds: List<Long>)
    suspend fun removeTracks(playlistId: Long, trackIds: List<Long>)
}
