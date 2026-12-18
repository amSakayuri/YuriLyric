package cn.amsakayuri.music.ui.nowplaying

import cn.amsakayuri.music.account.LyricVoice
import cn.amsakayuri.music.account.SyncedLyricLine
import cn.amsakayuri.music.account.SyncedLyricWord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class TimedLyricTest {
    private val line = SyncedLyricLine(500, 0, "微光", emptyList(), null, null, LyricVoice.Lead)

    @Test
    fun estimatesOnlyMissingTimingsWithAKnownEnd() {
        val timed = line.copy(startMs = 2500, words = listOf(SyncedLyricWord(2600, 530, "微光")))
        val lines = listOf(line, timed, line.copy(startMs = 4000, durationMs = 700), line.copy(startMs = 6000))
        assertSame(lines, lines.withEstimatedTiming(false))
        val result = lines.withEstimatedTiming(true)
        assertEquals(SyncedLyricWord(500, 2000, "微光"), result.first().words.single())
        assertSame(timed, result[1])
        assertEquals(700L, result[2].words.single().durationMs)
        assertTrue(result.last().words.isEmpty())
    }

    @Test
    fun progressFollowsSeeksAndInstantWords() {
        val word = WordFragment(0, 12f, 80f, 500.0, 2500.0)
        assertEquals(0f, word.progress(200))
        assertEquals(1f, word.progress(3000))
        assertEquals(.5f, word.progress(1500))
        assertEquals(1f, word.copy(end = 500.0).progress(500))
    }

    @Test
    fun liftEasesOutAndHoldsEvenForShortWords() {
        val word = WordFragment(0, 0f, 30f, 500.0, 580.0)
        assertEquals(0f, word.liftFraction(500))
        val early = word.liftFraction(620)
        val late = word.liftFraction(740)
        assertTrue(early in 0.5f..0.7f)
        assertTrue(late > early && late - early > 1f - late)
        assertEquals(1f, word.liftFraction(860))
        assertEquals(1f, word.liftFraction(3000))
        assertEquals(0f, word.liftFraction(200))
    }
}
