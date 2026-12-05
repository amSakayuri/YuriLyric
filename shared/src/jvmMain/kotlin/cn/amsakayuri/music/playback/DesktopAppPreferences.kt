package cn.amsakayuri.music.playback

import cn.amsakayuri.music.ui.AppThemeMode
import cn.amsakayuri.music.ui.PlaybackPreferences
import java.util.prefs.Preferences

class DesktopAppPreferences internal constructor(private val store: Preferences) {
    constructor() : this(Preferences.userRoot().node("cn/amsakayuri/music/app"))

    fun loadTheme(): AppThemeMode = choice("theme", AppThemeMode.System)

    fun saveTheme(mode: AppThemeMode) {
        store.put("theme", mode.name)
    }

    fun loadPlayback(): PlaybackPreferences {
        val defaults = PlaybackPreferences()
        val volume = store.getFloat("volume", defaults.volume)
            .takeIf(Float::isFinite)?.coerceIn(0f, 1f) ?: defaults.volume
        return PlaybackPreferences(
            volume = volume,
            muted = store.getBoolean("muted", defaults.muted),
            order = choice("order", defaults.order),
            quality = choice("quality", defaults.quality),
            speed = choice("speed", defaults.speed),
        )
    }

    fun savePlayback(preferences: PlaybackPreferences) {
        if (preferences == loadPlayback()) return
        store.putFloat("volume", preferences.volume)
        store.putBoolean("muted", preferences.muted)
        store.put("order", preferences.order.name)
        store.put("quality", preferences.quality.name)
        store.put("speed", preferences.speed.name)
    }

    private inline fun <reified T : Enum<T>> choice(key: String, fallback: T): T {
        val value = store.get(key, fallback.name)
        return enumValues<T>().firstOrNull { it.name == value } ?: fallback
    }
}
