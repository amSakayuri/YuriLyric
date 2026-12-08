package cn.amsakayuri.music.update

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GitHubReleasesTest {
    @Test
    fun aSkippedVersionDoesNotSuppressTheNextVersion() {
        val current = AppVersion(1, 9, 0)
        val skippedVersion = AppVersion(1, 10, 0)
        val skipped = setOf(skippedVersion)

        assertNull(parseUpdate(release("1.10.0"), current, skipped, portable = false, architecture = "x64"))
        assertNull(parseUpdate(release("1.9.0"), current, skipped, portable = false, architecture = "x64"))
        assertNull(parseUpdate(release("1.8.9"), current, skipped, portable = false, architecture = "x64"))
        val update = parseUpdate(release("1.10.1"), current, skipped, portable = false, architecture = "x64")
        assertEquals(AppVersion(1, 10, 1), update?.version)
        assertEquals("修复播放\n\n第二段", update?.notes)
    }

    @Test
    fun acceptsOnlyTheMatchingVerifiedReleaseAsset() {
        val current = AppVersion(1, 2, 0)
        val zip = "YuriLyric-1.2.1-windows-x64.zip"
        val body = release("1.2.1", zip)
        assertEquals(zip, parseUpdate(body, current, emptySet(), portable = true, architecture = "x64")?.fileName)
        assertNull(parseUpdate(body, current, emptySet(), portable = false, architecture = "x64"))
        assertNull(parseUpdate(body, current, emptySet(), portable = true, architecture = "arm64"))
        assertNull(parseUpdate(body.replace("sha256:", "sha1:"), current, emptySet(), portable = true, architecture = "x64"))
        assertNull(parseUpdate(body.replace("github.com", "example.org"), current, emptySet(), portable = true, architecture = "x64"))
        assertNull(parseUpdate(body.replace("\"prerelease\": false", "\"prerelease\": true"), current, emptySet(), portable = true, architecture = "x64"))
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
