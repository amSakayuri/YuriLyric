package cn.amsakayuri.music.playback

import cn.amsakayuri.music.ui.AppThemeMode
import cn.amsakayuri.music.ui.AudioEffects
import cn.amsakayuri.music.ui.EqualizerFrequencies
import cn.amsakayuri.music.ui.EqualizerGainRange
import cn.amsakayuri.music.ui.FlatEqualizer
import cn.amsakayuri.music.ui.PlaybackPreferences
import java.awt.Point
import java.util.prefs.Preferences

class DesktopAppPreferences internal constructor(private val store: Preferences) {
    constructor() : this(Preferences.userRoot().node("cn/amsakayuri/music/app"))

    fun loadTheme(): AppThemeMode {
        val saved = store.get("theme", null) ?: return AppThemeMode.Light
        return AppThemeMode.entries.firstOrNull { it.name == saved } ?: AppThemeMode.System
    }

    fun saveTheme(mode: AppThemeMode) {
        store.put("theme", mode.name)
    }

    fun loadLyricsPosition(): Point? {
        val coordinates = store.get("lyricsPosition", null)?.split(',', limit = 2) ?: return null
        val x = coordinates.first().toIntOrNull() ?: return null
        val y = coordinates.getOrNull(1)?.toIntOrNull() ?: return null
        return Point(x, y)
    }

    fun saveLyricsPosition(x: Int, y: Int) {
        store.put("lyricsPosition", "$x,$y")
    }

    fun loadPlayback(): PlaybackPreferences {
        val defaults = PlaybackPreferences()
        val volume = store.getFloat("volume", defaults.volume)
            .takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: defaults.volume
        val storedGains = store.get("equalizerGains", "").split(',').map { it.toIntOrNull() }
        val gains = storedGains.takeIf {
            it.size == EqualizerFrequencies.size && it.all { gain -> gain != null && gain in EqualizerGainRange }
        }?.filterNotNull() ?: FlatEqualizer
        return PlaybackPreferences(
            volume = volume,
            muted = store.getBoolean("muted", defaults.muted),
            order = choice("order", defaults.order),
            quality = choice("quality", defaults.quality),
            speed = choice("speed", defaults.speed),
            effects = AudioEffects(choice("audioEffectPreset", defaults.effects.preset), gains),
        )
    }

    fun savePlayback(preferences: PlaybackPreferences, flush: Boolean = false) {
        if (preferences != loadPlayback()) {
            store.putFloat("volume", preferences.volume)
            store.putBoolean("muted", preferences.muted)
            store.put("order", preferences.order.name)
            store.put("quality", preferences.quality.name)
            store.put("speed", preferences.speed.name)
            store.put("audioEffectPreset", preferences.effects.preset.name)
            store.put("equalizerGains", preferences.effects.customGains.joinToString(","))
        }
        if (flush) store.flush()
    }

    private inline fun <reified T : Enum<T>> choice(key: String, fallback: T): T {
        val value = store.get(key, fallback.name)
        return enumValues<T>().firstOrNull { it.name == value } ?: fallback
    }
}
