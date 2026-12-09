package cn.amsakayuri.music.update

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import java.io.IOException

class GitHubReleasesTest {
    @Test
    fun aSkippedVersionDoesNotSuppressTheNextVersion() {
        val current = AppVersion(1, 9, 0)
        val skippedVersion = AppVersion(1, 10, 0)
        val skipped = setOf(skippedVersion)

        assertEquals(UpdateCheckResult.Skipped, parseUpdate(release("1.10.0"), current, skipped, portable = false, architecture = "x64"))
        val manual = assertIs<UpdateCheckResult.Available>(parseUpdate(release("1.10.0"), current, emptySet(), portable = false, architecture = "x64"))
        assertEquals(skippedVersion, manual.update.version)
        for (version in listOf("1.9.0", "1.8.9")) {
            assertEquals(UpdateCheckResult.UpToDate, parseUpdate(release(version), current, skipped, portable = false, architecture = "x64"))
        }
        val result = assertIs<UpdateCheckResult.Available>(parseUpdate(release("1.10.1"), current, skipped, portable = false, architecture = "x64"))
        assertEquals(AppVersion(1, 10, 1), result.update.version)
        assertEquals("修复播放\n\n第二段", result.update.notes)
    }

    @Test
    fun acceptsOnlyTheMatchingVerifiedReleaseAsset() {
        val current = AppVersion(1, 2, 0)
        val zip = "YuriLyric-1.2.1-windows-x64.zip"
        val body = release("1.2.1", zip)
        val result = assertIs<UpdateCheckResult.Available>(parseUpdate(body, current, emptySet(), portable = true, architecture = "x64"))
        assertEquals(zip, result.update.fileName)
        val unavailable = UpdateCheckResult.NoCompatiblePackage
        assertEquals(unavailable, parseUpdate(body, current, emptySet(), portable = false, architecture = "x64"))
        assertEquals(unavailable, parseUpdate(body, current, emptySet(), portable = true, architecture = "arm64"))
        assertEquals(unavailable, parseUpdate(body.replace("sha256:", "sha1:"), current, emptySet(), portable = true, architecture = "x64"))
        assertEquals(unavailable, parseUpdate(body.replace("github.com", "example.org"), current, emptySet(), portable = true, architecture = "x64"))
        assertFailsWith<IOException> {
            parseUpdate(body.replace("\"prerelease\": false", "\"prerelease\": true"), current, emptySet(), portable = true, architecture = "x64")
        }
    }

    private fun release(version: String, file: String = "YuriLyric-$version.msi") = """
        {
          "tag_name": "v$version",
          "body": "修复播放\n\n第二段",
          "draft": false,
          "prerelease": false,
          "assets": [{
            "name": "$file",
            "state": "uploaded",
            "size": 123,
            "digest": "sha256:${"a".repeat(64)}",
            "browser_download_url": "https://github.com/amSakayuri/YuriLyric/releases/download/v$version/$file"
          }]
        }
    """.trimIndent()
}
