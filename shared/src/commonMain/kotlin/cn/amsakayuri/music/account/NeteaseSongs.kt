package cn.amsakayuri.music.account

import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.flow.StateFlow

interface NeteaseSongs {
    val likedTrackIds: StateFlow<Set<Long>>
    suspend fun loadTrackCover(url: String): ImageBitmap?
    suspend fun loadAlbumCover(url: String): ImageBitmap? = loadTrackCover(url)
    suspend fun loadLyrics(trackId: Long): List<SyncedLyricLine> = emptyList()
    suspend fun toggleTrackLike(trackId: Long)
}

data class SyncedLyricWord(val startMs: Long, val durationMs: Long, val text: String)

enum class LyricVoice { Lead, Reply, Harmony }

data class SyncedLyricLine(
    val startMs: Long,
    val durationMs: Long,
    val text: String,
    val words: List<SyncedLyricWord>,
    val translation: String?,
    val romanization: String?,
    val voice: LyricVoice,
)
