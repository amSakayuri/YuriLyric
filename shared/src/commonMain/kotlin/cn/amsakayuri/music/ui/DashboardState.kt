package cn.amsakayuri.music.ui

import androidx.compose.ui.graphics.ImageBitmap
import cn.amsakayuri.music.account.NeteasePlaylistTrack

data class DashboardTrack(
    val title: String,
    val artist: String,
    val artwork: ImageBitmap? = null,
    val durationMs: Long = 0,
    val neteaseId: Long? = null,
    val coverUrl: String? = null,
    val album: String = "",
    val queueId: Long? = neteaseId,
)

internal fun DashboardTrack.toNeteaseTrack(): NeteasePlaylistTrack? =
    neteaseId?.takeIf { it > 0 }?.let { id ->
        NeteasePlaylistTrack(id, title, artist, album, coverUrl, durationMs)
    }

data class DashboardState(
    val currentTrack: DashboardTrack? = null,
    /** Daily totals in chronological order, ending today. Include zero for days without playback. */
    val listeningMinutesByDay: List<Int> = emptyList(),
    /** Most recently played track first. */
    val recentTracks: List<DashboardTrack> = emptyList(),
)
