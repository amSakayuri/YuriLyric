package cn.amsakayuri.music.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DefaultPaletteTest {
    @Test
    fun upgradesOnlyTheOriginalMintPaletteAndKeepsCustomLyrics() {
        val mint = PlayerTheme(
            light = mapOf(ThemeColorRole.Primary to 0x006661, ThemeColorRole.Background to 0xF7F8FA),
            dark = mapOf(ThemeColorRole.Primary to 0x39C5BB),
            immersive = mapOf(ImmersiveColorRole.Lyrics to 0xABCDFF, ImmersiveColorRole.Solid to 0x24323A),
        )
        val upgraded = mint.upgradeMintDefault()
        assertEquals(0xF7F6FF, upgraded.rgb(ThemeColorRole.Background, false))
        assertEquals(0x0D1120, upgraded.rgb(ThemeColorRole.Background, true))
        assertEquals(0xABCDFF, upgraded.rgb(ImmersiveColorRole.Lyrics))
        assertEquals(0x0D1120, upgraded.rgb(ImmersiveColorRole.Solid))
        val edited = mint.copy(light = mint.light + (ThemeColorRole.Surface to 0xFFFFFE))
        assertEquals(edited, edited.upgradeMintDefault())
        val renamed = mint.copy(name = "自定义")
        assertEquals(renamed, renamed.upgradeMintDefault())
    }

    @Test
    fun defaultBodyAndControlTextStayReadableInBothModes() {
        fun checkPair(foreground: Color, background: Color) {
            val a = foreground.luminance()
            val b = background.luminance()
            assertTrue((maxOf(a, b) + .05f) / (minOf(a, b) + .05f) >= 4.5f, "$foreground on $background")
        }
        for (dark in listOf(false, true)) {
            with(defaultColorScheme(dark)) {
                checkPair(onBackground, background)
                checkPair(onSurface, surface)
                checkPair(onSurfaceVariant, surfaceContainerHigh)
                checkPair(primary, background)
                checkPair(onPrimary, primary)
                checkPair(onPrimaryContainer, primaryContainer)
                checkPair(onPrimaryFixed, primaryFixedDim)
                checkPair(onSecondaryContainer, secondaryContainer)
            }
        }
    }
}
