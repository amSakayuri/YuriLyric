package cn.amsakayuri.music.playback

import cn.amsakayuri.music.account.NeteasePlaylistTrack
import cn.amsakayuri.music.ui.LocalMusicTrack
import com.google.gson.Gson
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

data class PlaybackResume(
    val track: NeteasePlaylistTrack?,
    val positionMs: Long,
    val localTrack: LocalMusicTrack? = null,
    val localDurationMs: Long = 0,
)

class DesktopPlaybackResumeStore(private val file: Path = playbackResumeFile()) {
    private val gson = Gson()

    fun load(): PlaybackResume? = runCatching {
        val saved = Files.newBufferedReader(file).use { gson.fromJson(it, PlaybackResume::class.java) }
        val local = saved.localTrack
        if (local != null) {
            require(!local.title.isNullOrBlank() && !local.path.isNullOrBlank() && Files.isRegularFile(Path.of(local.path)))
            saved.copy(track = null, positionMs = saved.positionMs.coerceAtLeast(0),
                localDurationMs = saved.localDurationMs.coerceAtLeast(0))
        } else {
            val track = requireNotNull(saved.track)
            require(track.id > 0 && !track.title.isNullOrBlank())
            saved.copy(
                track = track.copy(artist = track.artist.orEmpty(), album = track.album.orEmpty(),
                    durationMs = track.durationMs.coerceAtLeast(0)),
                positionMs = saved.positionMs.coerceAtLeast(0),
            )
        }
    }.getOrNull()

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
