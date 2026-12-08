package cn.amsakayuri.music.playback

import cn.amsakayuri.music.ui.AudioEffectPreset
import cn.amsakayuri.music.ui.AudioEffects
import cn.amsakayuri.music.ui.FlatEqualizer
import cn.amsakayuri.music.ui.IdlePlaybackController
import cn.amsakayuri.music.ui.PlaybackAction
import java.util.UUID
import java.util.prefs.Preferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AudioEffectsTest {
    @Test
    fun presetCurvesAndHeadroom() {
        assertEquals(listOf(4, 4, 3, 1, 0, 0, 0, 0, 0, 0), AudioEffectPreset.BassBoost.gains)
        assertEquals(listOf(-2, -2, -1, 0, 1, 2, 3, 2, 0, -1), AudioEffectPreset.ClearVocals.gains)
        assertEquals(listOf(0, 0, 0, 0, 0, 0, 1, 2, 3, 2), AudioEffectPreset.BrightTreble.gains)
        val effects = AudioEffects(AudioEffectPreset.BassBoost)
        assertTrue(effects.appliedGains().all { it <= 0 })
        assertEquals(effects.gains.map { it - 4 }, effects.appliedGains())
    }

    @Test
    fun editingAndResettingCustomCurve() {
        val playback = IdlePlaybackController()
        playback.perform(PlaybackAction.SetEffectPreset(AudioEffectPreset.BassBoost))
        playback.perform(PlaybackAction.SetEqualizerBand(0, 6))
        val custom = playback.state.value.effects
        assertEquals(AudioEffectPreset.Custom, custom.preset)
        assertEquals(listOf(6, 4, 3, 1, 0, 0, 0, 0, 0, 0), custom.customGains)
        playback.perform(PlaybackAction.SetEqualizerBand(1, 7))
        playback.perform(PlaybackAction.SetEqualizerBand(10, 2))
        assertEquals(custom, playback.state.value.effects)
        playback.perform(PlaybackAction.SetEffectPreset(AudioEffectPreset.Original))
        assertEquals(FlatEqualizer, playback.state.value.effects.gains)
        playback.perform(PlaybackAction.SetEffectPreset(AudioEffectPreset.Custom))
        assertEquals(custom, playback.state.value.effects)
        playback.perform(PlaybackAction.ResetEqualizer)
        assertEquals(AudioEffects(AudioEffectPreset.Custom), playback.state.value.effects)
    }

    @Test
    fun preferencesRestorePresetAndCustomCurve() {
        val node = Preferences.userRoot().node("yurilyric-test/${UUID.randomUUID()}")
        try {
            val preferences = DesktopAppPreferences(node)
            val defaults = preferences.loadPlayback()
            assertEquals(AudioEffects(), defaults.effects)
            val effects = AudioEffects(AudioEffectPreset.Custom, FlatEqualizer.mapIndexed { index, gain ->
                if (index == 3) -2 else gain
            })
            preferences.savePlayback(defaults.copy(effects = effects.copy(preset = AudioEffectPreset.BrightTreble)), flush = true)
            assertEquals(effects.copy(preset = AudioEffectPreset.BrightTreble), DesktopAppPreferences(node).loadPlayback().effects)
            node.put("equalizerGains", "1,0,0,0,0,0,0,0,0,0,invalid")
            assertEquals(FlatEqualizer, preferences.loadPlayback().effects.customGains)
        } finally {
            node.removeNode()
        }
    }
}
