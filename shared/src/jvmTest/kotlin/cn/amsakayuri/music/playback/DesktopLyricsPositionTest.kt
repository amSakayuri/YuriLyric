package cn.amsakayuri.music.playback

import java.awt.Point
import java.util.UUID
import java.util.prefs.Preferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DesktopLyricsPositionTest {
    @Test
    fun restoresSignedCoordinatesAndIgnoresInvalidPositions() {
        val store = Preferences.userRoot().node("cn/amsakayuri/music/tests/${UUID.randomUUID()}")
        try {
            val settings = DesktopAppPreferences(store)
            assertNull(settings.loadLyricsPosition())
            settings.saveLyricsPosition(-1280, -24)
            assertEquals(Point(-1280, -24), DesktopAppPreferences(store).loadLyricsPosition())
            settings.saveLyricsPosition(0, 0)
            assertEquals(Point(0, 0), DesktopAppPreferences(store).loadLyricsPosition())
            for (invalid in listOf("42", "x,0", "0,", "0,1,2", "2147483648,0")) {
                store.put("lyricsPosition", invalid)
                assertNull(settings.loadLyricsPosition())
            }
        } finally {
            store.removeNode()
        }
    }
}
