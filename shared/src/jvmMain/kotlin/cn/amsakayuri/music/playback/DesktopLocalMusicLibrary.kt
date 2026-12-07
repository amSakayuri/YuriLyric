package cn.amsakayuri.music.playback

import cn.amsakayuri.music.ui.LocalMusicLibrary
import cn.amsakayuri.music.ui.LocalMusicState
import cn.amsakayuri.music.ui.LocalMusicTrack
import java.io.IOException
import java.nio.file.FileVisitResult
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.SimpleFileVisitor
import java.nio.file.attribute.BasicFileAttributes
import java.util.prefs.Preferences
import kotlin.io.path.extension
import kotlin.io.path.nameWithoutExtension
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DesktopLocalMusicLibrary(private val scope: CoroutineScope) : LocalMusicLibrary {
    private val preferences = Preferences.userRoot().node("cn/amsakayuri/music/local-music")
    private val library = MutableStateFlow(LocalMusicState(directory = preferences.get("directory", null)))
    override val state = library.asStateFlow()
    private var scan: Job? = null

    override fun selectDirectory(directory: String) {
        preferences.put("directory", directory)
        library.value = LocalMusicState(directory = directory)
        refresh()
    }

    override fun refresh() {
        val directory = library.value.directory ?: return
        scan?.cancel()
        library.value = LocalMusicState(directory = directory, scanning = true)
        scan = scope.launch {
            library.value = try {
                val tracks = withContext(Dispatchers.IO) { indexLocalMusic(Path.of(directory)) }
                LocalMusicState(directory, tracks)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                LocalMusicState(directory, error = "无法读取音乐目录，请重新选择目录或刷新")
            }
        }
    }
}

private val localAudioExtensions = setOf("mp3", "wav", "m4a")

internal suspend fun indexLocalMusic(directory: Path): List<LocalMusicTrack> {
    val root = directory.toAbsolutePath().normalize()
    if (!Files.isDirectory(root)) throw IOException("Local music directory is unavailable")
    val context = currentCoroutineContext()
    val tracks = mutableListOf<LocalMusicTrack>()
    Files.walkFileTree(root, object : SimpleFileVisitor<Path>() {
        override fun preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult {
            context.ensureActive()
            return FileVisitResult.CONTINUE
        }

        override fun visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult {
            context.ensureActive()
            if (attrs.isRegularFile && file.extension.lowercase() in localAudioExtensions) {
                tracks += LocalMusicTrack(file.toString(), file.nameWithoutExtension, root.relativize(file).toString())
            }
            return FileVisitResult.CONTINUE
        }

        override fun visitFileFailed(file: Path, exc: IOException): FileVisitResult {
            context.ensureActive()
            if (file == root) throw exc
            return FileVisitResult.CONTINUE
        }
    })
    return tracks.sortedBy { it.relativePath.lowercase() }
}
