package cn.amsakayuri.music.playback

import cn.amsakayuri.music.account.DesktopNeteaseAccount
import cn.amsakayuri.music.account.NeteasePlaylistTrack
import cn.amsakayuri.music.ui.LocalMusicTrack
import cn.amsakayuri.music.ui.PlaybackAction
import java.nio.file.Files
import java.nio.file.Path
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import top.fpsmaster.music.http.MusicHttp

class DesktopPlaybackResumeStoreTest {
    private val first = PlaybackResumeTrack(track = NeteasePlaylistTrack(1, "First", "Artist"))
    private val second = PlaybackResumeTrack(track = NeteasePlaylistTrack(2, "Second", "Artist"))

    @Test
    fun roundTripsQueuePositionAndPlaylist() = withResumeFile { path ->
        val resume = PlaybackResume(listOf(first, second), 1, 12_345, sourcePlaylistId = 42, nextIndex = 0)
        val store = DesktopPlaybackResumeStore(path)
        store.save(resume)

        assertEquals(resume, DesktopPlaybackResumeStore(path).load())
    }

    @Test
    fun readsTheOldSingleTrackFormat() = withResumeFile { path ->
        Files.writeString(path, """{"track":{"id":1,"title":"First","artist":"Artist"},"positionMs":4321}""")

        assertEquals(PlaybackResume(listOf(first), 0, 4_321), DesktopPlaybackResumeStore(path).load())
    }

    @Test
    fun opensAPlaylistAndRestoresItsQueueInTheController() = runBlocking {
        val scope = CoroutineScope(coroutineContext + Job())
        try {
            val account = DesktopNeteaseAccount(scope, MusicHttp())
            val original = DesktopPlaybackController(scope, account)
            original.perform(PlaybackAction.PlayNeteasePlaylist(
                listOf(checkNotNull(first.track), checkNotNull(second.track)),
                shuffle = false, startTrackId = 2, sourcePlaylistId = 42,
            ))
            val snapshot = assertNotNull(original.resumeSnapshot()).copy(positionMs = 4_321)
            val reopened = DesktopPlaybackController(scope, account, resume = snapshot)

            assertEquals(42L, reopened.resumeSnapshot()?.sourcePlaylistId)
            assertEquals(listOf(1L, 2L), reopened.state.value.queue.map { it.neteaseId })
            assertEquals(2L, reopened.state.value.currentTrack?.neteaseId)
            assertEquals(4_321L, reopened.state.value.positionMs)
            reopened.perform(PlaybackAction.Previous)
            assertEquals(1L, reopened.state.value.currentTrack?.neteaseId)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun startsRoamingFromTheSelectedSongInTheShownBatch() = runBlocking {
        val scope = CoroutineScope(coroutineContext + Job())
        try {
            val account = DesktopNeteaseAccount(scope, MusicHttp())
            val playback = DesktopPlaybackController(scope, account)
            val batch = listOf(checkNotNull(first.track), checkNotNull(second.track))
            playback.perform(PlaybackAction.PlayRoaming(batch, startTrackId = 2))

            val snapshot = assertNotNull(playback.resumeSnapshot())
            assertEquals(listOf(first, second), snapshot.queue)
            assertEquals(1, snapshot.currentIndex)
            assertTrue(snapshot.roaming)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun editsKeepCurrentAndNextTracksAcrossRestarts() = runBlocking {
        val scope = CoroutineScope(coroutineContext + Job())
        try {
            val account = DesktopNeteaseAccount(scope, MusicHttp())
            val third = PlaybackResumeTrack(track = NeteasePlaylistTrack(3, "Third", "Artist"))
            val initial = PlaybackResume(listOf(first, second, third), 1, 1234, sourcePlaylistId = 42)
            val player = DesktopPlaybackController(scope, account, resume = initial)
            player.perform(PlaybackAction.MoveQueueTrack(3, 1))
            assertEquals(listOf(third, first, second), player.resumeSnapshot()?.queue)
            player.perform(PlaybackAction.PlayNext(3))
            assertEquals(listOf(first, second, third), player.resumeSnapshot()?.queue)
            player.perform(PlaybackAction.RemoveQueueTrack(1))
            val snapshot = assertNotNull(player.resumeSnapshot())
            assertEquals(PlaybackResume(listOf(second, third), 0, 1234, sourcePlaylistId = 42, nextIndex = 1), snapshot)
            val restored = DesktopPlaybackController(scope, account, resume = snapshot)
            assertEquals(2L, restored.state.value.currentTrack?.queueId)
            assertEquals(3L, restored.state.value.nextTrackId)
            restored.perform(PlaybackAction.ClearQueue)
            assertTrue(restored.state.value.queue.isEmpty())
            assertEquals(null, restored.resumeSnapshot())
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun skipsMissingLocalTracksAndRemapsTheCurrentAndNextIndices() = withResumeFile { path ->
        val local = PlaybackResumeTrack(localTrack = LocalMusicTrack(path.resolveSibling("missing.flac").toString(), "Missing", "missing.flac"))
        val store = DesktopPlaybackResumeStore(path)
        store.save(PlaybackResume(listOf(first, local, second), 1, 9_000, nextIndex = 0))

        val restored = assertNotNull(store.load())
        assertEquals(PlaybackResume(listOf(first, second), 1, 0, nextIndex = 0), restored)
    }

    private fun withResumeFile(test: (Path) -> Unit) {
        val directory = createTempDirectory("yurilyric-resume-test-")
        val path = directory.resolve("playback-resume.json")
        try {
            test(path)
        } finally {
            Files.deleteIfExists(path)
            Files.deleteIfExists(directory)
        }
    }
}
