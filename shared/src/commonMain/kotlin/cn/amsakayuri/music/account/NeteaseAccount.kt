package cn.amsakayuri.music.account

import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

data class NeteaseProfile(val nickname: String, val avatar: ImageBitmap? = null)

sealed interface NeteaseQrStatus {
    data class Waiting(val image: ImageBitmap, val scanned: Boolean) : NeteaseQrStatus
    data object Expired : NeteaseQrStatus
    data object SignedIn : NeteaseQrStatus
}

interface NeteaseAccount : NeteasePlaylists, NeteaseSongs {
    val profile: StateFlow<NeteaseProfile?>
    fun signIn(): Flow<NeteaseQrStatus>
    suspend fun signOut()
    suspend fun loadDailyRecommendations(): List<NeteasePlaylistTrack>
    suspend fun loadRoamingTracks(): List<NeteasePlaylistTrack>
}
