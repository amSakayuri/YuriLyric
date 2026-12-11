package cn.amsakayuri.music.playback

import cn.amsakayuri.music.account.NeteasePlaylistTrack
import cn.amsakayuri.music.ui.LocalMusicTrack
import com.google.gson.Gson
import com.google.gson.JsonObject
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

data class PlaybackResume(
    val queue: List<PlaybackResumeTrack>,
    val currentIndex: Int,
    val positionMs: Long,
    val sourcePlaylistId: Long? = null,
    val nextIndex: Int? = null,
    val roaming: Boolean = false,
)

data class PlaybackResumeTrack(
    val track: NeteasePlaylistTrack? = null,
    val localTrack: LocalMusicTrack? = null,
    val localDurationMs: Long = 0,
)

private data class LegacyPlaybackResume(
    val track: NeteasePlaylistTrack?,
    val positionMs: Long,
    val localTrack: LocalMusicTrack? = null,
    val localDurationMs: Long = 0,
)

class DesktopPlaybackResumeStore(private val file: Path = playbackResumeFile()) {
    private val gson = Gson()

    fun load(): PlaybackResume? = runCatching {
        val data = Files.newBufferedReader(file).use { gson.fromJson(it, JsonObject::class.java) }
        val saved = if (data.has("queue")) gson.fromJson(data, PlaybackResume::class.java) else {
            val legacy = gson.fromJson(data, LegacyPlaybackResume::class.java)
            PlaybackResume(listOf(PlaybackResumeTrack(legacy.track, legacy.localTrack, legacy.localDurationMs)), 0, legacy.positionMs)
        }
        val entries = saved.queue.withIndex().mapNotNull { (index, entry) ->
            validTrack(entry)?.let { IndexedValue(index, it) }
        }
        if (entries.isEmpty()) return@runCatching null
        val currentIndex = entries.indexOfFirst { it.index == saved.currentIndex }
        val restoredIndex = if (currentIndex >= 0) currentIndex else
            entries.indexOfFirst { it.index > saved.currentIndex }.takeIf { it >= 0 } ?: entries.lastIndex
        saved.copy(
            queue = entries.map { it.value },
            currentIndex = restoredIndex,
            positionMs = if (currentIndex >= 0) saved.positionMs.coerceAtLeast(0) else 0,
            nextIndex = entries.indexOfFirst { it.index == saved.nextIndex }.takeIf { it >= 0 && it != restoredIndex },
        )
    }.getOrNull()

    private fun validTrack(entry: PlaybackResumeTrack?): PlaybackResumeTrack? {
        entry ?: return null
        val local = entry.localTrack
        if (local != null) {
            if (local.title.isNullOrBlank() || local.path.isNullOrBlank() ||
                !runCatching { Files.isRegularFile(Path.of(local.path)) }.getOrDefault(false)) return null
            return entry.copy(track = null, localDurationMs = entry.localDurationMs.coerceAtLeast(0))
        }
        val track = entry.track ?: return null
        if (track.id <= 0 || track.title.isNullOrBlank()) return null
        return entry.copy(track = track.copy(artist = track.artist.orEmpty(), album = track.album.orEmpty(),
            durationMs = track.durationMs.coerceAtLeast(0)))
    }

    fun save(resume: PlaybackResume?) {
        runCatching {
            if (resume == null) {
                Files.deleteIfExists(file)
                return
            }
            val parent = file.toAbsolutePath().parent
            Files.createDirectories(parent)
            val pending = Files.createTempFile(parent, "playback-", ".tmp")
            try {
                Files.newBufferedWriter(pending).use { gson.toJson(resume, it) }
                Files.move(pending, file, ATOMIC_MOVE, REPLACE_EXISTING)
            } finally {
                Files.deleteIfExists(pending)
            }
        }
    }
}

private fun playbackResumeFile(): Path {
    val directory = System.getenv("LOCALAPPDATA")?.takeIf(String::isNotBlank)?.let(Path::of)
        ?: Path.of(System.getProperty("user.home"), "AppData", "Local")
    return directory.resolve("YuriLyric").resolve("playback-resume.json")
}
