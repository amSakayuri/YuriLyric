package cn.amsakayuri.music

import cn.amsakayuri.music.update.AppVersion
import cn.amsakayuri.music.update.GitHubReleases
import cn.amsakayuri.music.update.GitHubUpdate
import cn.amsakayuri.music.update.UpdateCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.util.Base64
import java.util.Properties
import java.util.prefs.Preferences
import java.util.zip.ZipInputStream
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.deleteRecursively

private const val portableMarker = ".yurilyric-portable"
private val portableEntries = setOf("YuriLyric.exe", "app", "runtime", portableMarker)

internal class WindowsUpdater private constructor(
    val currentVersion: AppVersion,
    private val directory: Path,
    private val portable: Boolean,
) {
    private val releases = GitHubReleases()
    private val architecture = when (System.getProperty("os.arch")) {
        "amd64", "x86_64" -> "x64"
        "aarch64", "arm64" -> "arm64"
        else -> ""
    }
    private val preferences = Preferences.userRoot().node("cn/amsakayuri/music/skipped-updates")

    suspend fun check(manual: Boolean): UpdateCheckResult {
        val skipped = if (manual) emptySet() else withContext(Dispatchers.IO) {
            preferences.keys().mapNotNull(AppVersion::parse).toSet()
        }
        return releases.findUpdate(currentVersion, skipped, portable, architecture)
    }

    suspend fun skip(version: AppVersion) = withContext(Dispatchers.IO) {
        preferences.putBoolean(version.toString(), true)
        preferences.flush()
    }

    suspend fun prepare(update: GitHubUpdate, progress: (Float) -> Unit): PreparedWindowsUpdate {
        var staging: Path? = null
        try {
            val folder = withContext(Dispatchers.IO) {
                val created = if (portable) Files.createTempDirectory(directory, ".yurilyric-update-")
                else Files.createTempDirectory("yurilyric-update-")
                staging = created
                created
            }
            val packageFile = folder.resolve(update.fileName)
            update.downloadTo(packageFile, progress)
            if (portable) runInterruptible(Dispatchers.IO) { extractPortableUpdate(packageFile, folder) }
            return PreparedWindowsUpdate(folder, directory, packageFile, portable)
        } catch (failure: Exception) {
            staging?.let { removeStaging(it) }
            throw failure
        }
    }

    companion object {
        fun readVersion(): AppVersion? =
            WindowsUpdater::class.java.getResourceAsStream("/yurilyric-build.properties")?.use {
                val properties = Properties().apply { load(it) }
                AppVersion.parse(properties.getProperty("version", ""))
            }

        fun forPackagedApplication(version: AppVersion): WindowsUpdater? {
            val launcher = System.getProperty("jpackage.app-path") ?: return null
            val directory = Path.of(launcher).toAbsolutePath().normalize().parent ?: return null
            return WindowsUpdater(version, directory, Files.isRegularFile(directory.resolve(portableMarker)))
        }
    }
}

internal class PreparedWindowsUpdate(
    private val staging: Path,
    private val directory: Path,
    private val packageFile: Path,
    private val portable: Boolean,
) {
    fun startInstaller() {
        val script = PreparedWindowsUpdate::class.java.getResource("/install-update.ps1")?.readText()
            ?: throw IOException("Missing Windows update installer")
        val command = Base64.getEncoder().encodeToString(script.toByteArray(Charsets.UTF_16LE))
        val powershell = Path.of(System.getenv("SystemRoot"), "System32", "WindowsPowerShell", "v1.0", "powershell.exe")
        ProcessBuilder(powershell.toString(), "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-EncodedCommand", command)
            .apply {
                environment()["YURILYRIC_UPDATE_HOME"] = directory.toString()
                environment()["YURILYRIC_UPDATE_STAGE"] = staging.toString()
                environment()["YURILYRIC_UPDATE_PACKAGE"] = packageFile.toString()
                environment()["YURILYRIC_UPDATE_PORTABLE"] = portable.toString()
                environment()["YURILYRIC_UPDATE_PARENT"] = ProcessHandle.current().pid().toString()
                redirectOutput(ProcessBuilder.Redirect.DISCARD)
                redirectError(ProcessBuilder.Redirect.DISCARD)
            }
            .start()
    }

    suspend fun discard() = removeStaging(staging)
}

@OptIn(ExperimentalPathApi::class)
private suspend fun removeStaging(folder: Path) = withContext(Dispatchers.IO + NonCancellable) {
    runCatching { folder.deleteRecursively() }
    Unit
}

internal fun extractPortableUpdate(packageFile: Path, staging: Path) {
    val unpacked = staging.resolve("YuriLyric")
    Files.createDirectory(unpacked)
    val buffer = ByteArray(64 * 1024)
    var expandedSize = 0L
    ZipInputStream(Files.newInputStream(packageFile).buffered()).use { archive ->
        while (true) {
            val entry = archive.nextEntry ?: break
            if (entry.name == "YuriLyric/" && entry.isDirectory) continue
            val relative = entry.name.removePrefix("YuriLyric/").trimEnd('/')
            val parts = relative.split('/')
            if (!entry.name.startsWith("YuriLyric/") || parts[0] !in portableEntries ||
                parts.any { it.isEmpty() || it == "." || it == ".." || '\\' in it || ':' in it }) {
                throw IOException("Unexpected portable package entry")
            }
            val destination = unpacked.resolve(relative).normalize()
            if (!destination.startsWith(unpacked)) throw IOException("Portable package entry escapes its directory")
            if (entry.isDirectory) {
                Files.createDirectories(destination)
                continue
            }
            Files.createDirectories(destination.parent)
            Files.newOutputStream(destination, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE).buffered().use { file ->
                while (true) {
                    if (Thread.currentThread().isInterrupted) throw InterruptedException()
                    val read = archive.read(buffer)
                    if (read == -1) break
                    expandedSize += read
                    if (expandedSize > 2L * 1024 * 1024 * 1024) throw IOException("Portable package exceeds its extracted size limit")
                    file.write(buffer, 0, read)
                }
            }
        }
    }
    if (!Files.isRegularFile(unpacked.resolve("YuriLyric.exe")) || !Files.isRegularFile(unpacked.resolve(portableMarker)) ||
        !Files.isRegularFile(unpacked.resolve("app/YuriLyric.cfg")) || !Files.isRegularFile(unpacked.resolve("runtime/bin/server/jvm.dll"))) {
        throw IOException("Portable package is incomplete")
    }
    Files.delete(packageFile)
}
