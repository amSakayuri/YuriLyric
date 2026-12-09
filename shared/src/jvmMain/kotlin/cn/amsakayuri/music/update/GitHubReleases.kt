package cn.amsakayuri.music.update

import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest
import java.util.HexFormat

data class AppVersion(val major: Int, val minor: Int, val patch: Int) : Comparable<AppVersion> {
    override fun compareTo(other: AppVersion): Int = compareValuesBy(this, other, AppVersion::major, AppVersion::minor, AppVersion::patch)

    override fun toString(): String = "$major.$minor.$patch"

    companion object {
        fun parse(text: String): AppVersion? {
            val parts = text.removePrefix("v").split('.')
            if (parts.size != 3 || parts.any { it.isEmpty() || it.any { char -> char !in '0'..'9' } }) return null
            val numbers = parts.map { it.toIntOrNull() ?: return null }
            return AppVersion(numbers[0], numbers[1], numbers[2])
        }
    }
}

class GitHubUpdate internal constructor(
    val version: AppVersion,
    val notes: String,
    val fileName: String,
    private val downloadUri: URI,
    private val size: Long,
    private val digest: String,
) {
    suspend fun downloadTo(file: Path, onProgress: (Float) -> Unit) = runInterruptible(Dispatchers.IO) {
        val checksum = MessageDigest.getInstance("SHA-256")
        downloadUri.readGitHubResponse(accept = "application/octet-stream", allowedHosts = downloadHosts) { connection ->
            connection.inputStream.buffered().use { source ->
                Files.newOutputStream(file).buffered().use { target ->
                    val buffer = ByteArray(64 * 1024)
                    var downloaded = 0L
                    var percent = 0
                    while (true) {
                        if (Thread.currentThread().isInterrupted) throw InterruptedException()
                        val read = source.read(buffer)
                        if (read == -1) break
                        downloaded += read
                        if (downloaded > size) throw IOException("Update exceeds the published file size")
                        checksum.update(buffer, 0, read)
                        target.write(buffer, 0, read)
                        val nextPercent = (downloaded * 100 / size).toInt()
                        if (nextPercent != percent) {
                            percent = nextPercent
                            onProgress(percent / 100f)
                        }
                    }
                    if (downloaded != size || HexFormat.of().formatHex(checksum.digest()) != digest) {
                        throw IOException("Update does not match its published checksum or size")
                    }
                }
            }
        }
    }
}

private const val repository = "amSakayuri/YuriLyric"
private val latestRelease = URI.create("https://api.github.com/repos/$repository/releases/latest")
private val downloadHosts = setOf("github.com", "release-assets.githubusercontent.com", "objects.githubusercontent.com")

sealed interface UpdateCheckResult {
    data class Available(val update: GitHubUpdate) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data object NoCompatiblePackage : UpdateCheckResult
    data object Skipped : UpdateCheckResult
}

class GitHubReleases {
    suspend fun findUpdate(
        current: AppVersion,
        skipped: Set<AppVersion>,
        portable: Boolean,
        architecture: String,
    ): UpdateCheckResult = runInterruptible(Dispatchers.IO) {
        latestRelease.readGitHubResponse("application/vnd.github+json", setOf("api.github.com")) { connection ->
            val body = connection.inputStream.use { it.readNBytes(1024 * 1024 + 1) }
            if (body.size > 1024 * 1024) throw IOException("Release metadata is too large")
            parseUpdate(body.decodeToString(), current, skipped, portable, architecture)
        }
    }
}

internal fun parseUpdate(
    body: String,
    current: AppVersion,
    skipped: Set<AppVersion>,
    portable: Boolean,
    architecture: String,
): UpdateCheckResult {
    val release = Gson().fromJson(body, Release::class.java) ?: throw IOException("Missing release metadata")
    val tag = release.tag_name.orEmpty()
    val version = AppVersion.parse(tag) ?: throw IOException("Invalid release version")
    if (release.draft || release.prerelease || tag != "v$version") throw IOException("Unexpected release")
    if (version <= current) return UpdateCheckResult.UpToDate
    if (version in skipped) return UpdateCheckResult.Skipped

    val fileName = when {
        portable && architecture in setOf("x64", "arm64") -> "YuriLyric-$version-windows-$architecture.zip"
        !portable && architecture == "x64" -> "YuriLyric-$version.msi"
        else -> return UpdateCheckResult.NoCompatiblePackage
    }
    val url = "https://github.com/$repository/releases/download/$tag/$fileName"
    val asset = release.assets.orEmpty().filterNotNull().firstOrNull {
        it.name == fileName && it.state == "uploaded" && it.browser_download_url == url
    } ?: return UpdateCheckResult.NoCompatiblePackage
    val digest = asset.digest?.takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:")?.lowercase()
    if (digest == null || !digest.matches(Regex("[0-9a-f]{64}")) || asset.size !in 1..(1024L * 1024 * 1024)) {
        return UpdateCheckResult.NoCompatiblePackage
    }
    return UpdateCheckResult.Available(GitHubUpdate(version, release.body.orEmpty(), fileName, URI.create(url), asset.size, digest))
}

private fun <T> URI.readGitHubResponse(
    accept: String,
    allowedHosts: Set<String>,
    read: (HttpURLConnection) -> T,
): T {
    var address = this
    repeat(5) {
        if (address.scheme != "https" || address.host !in allowedHosts || address.userInfo != null ||
            address.port !in setOf(-1, 443)) throw IOException("Unexpected GitHub update URL")
        val connection = address.toURL().openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 5000
            connection.readTimeout = 10000
            connection.setRequestProperty("Accept", accept)
            connection.setRequestProperty("User-Agent", "YuriLyric")
            when (val status = connection.responseCode) {
                200 -> return read(connection)
                in 300..399 -> address = address.resolve(connection.getHeaderField("Location") ?: throw IOException("Missing redirect URL"))
                else -> throw IOException("GitHub update request returned HTTP $status")
            }
        } finally {
            connection.disconnect()
        }
    }
    throw IOException("Too many GitHub update redirects")
}

private class Release(
    val tag_name: String?,
    val body: String?,
    val draft: Boolean,
    val prerelease: Boolean,
    val assets: List<Asset?>?,
)

private class Asset(
    val name: String?,
    val state: String?,
    val size: Long,
    val digest: String?,
    val browser_download_url: String?,
)
