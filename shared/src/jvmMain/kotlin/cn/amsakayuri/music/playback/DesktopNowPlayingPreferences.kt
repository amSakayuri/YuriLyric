package cn.amsakayuri.music.playback

import cn.amsakayuri.music.ui.nowplaying.NowPlayingPreferences
import java.util.prefs.Preferences

class DesktopNowPlayingPreferences {
    private val store = Preferences.userRoot().node("cn/amsakayuri/music/now-playing")
    private var written = emptyMap<String, String>()

    fun load(): NowPlayingPreferences {
        val defaults = NowPlayingPreferences()
        return with(defaults) {
            copy(
                backdrop = choice("backdrop", backdrop),
                solidRgb = number("solidRgb", solidRgb, 0..0xffffff),
                blur = number("blur", blur, 0..100),
                darkness = number("darkness", darkness, 30..86),
                animationSpeed = number("animationSpeed", animationSpeed, 25..200),
                fps = store.getInt("fps", fps).takeIf { it in listOf(12, 24, 30, 60) } ?: fps,
                animated = store.getBoolean("animated", animated),
                typeface = choice("typeface", typeface),
                fontWeight = choice("fontWeight", fontWeight),
                fontSize = number("fontSize", fontSize, 18..56),
                spacing = number("spacing", spacing, 4..48),
                lyricRgb = number("lyricRgb", lyricRgb, 0..0xffffff),
                alignment = choice("alignment", alignment),
                offsetMs = number("offsetMs", offsetMs, -3000..3000),
                translation = store.getBoolean("translation", translation),
                romanization = store.getBoolean("romanization", romanization),
                harmony = store.getBoolean("harmony", harmony),
                wordTiming = store.getBoolean("wordTiming", wordTiming),
                estimateTiming = store.getBoolean("estimateTiming", estimateTiming),
            )
        }
    }

    fun save(settings: NowPlayingPreferences) = with(settings) {
        val values = mapOf(
            "backdrop" to backdrop.name,
            "blur" to blur.toString(),
            "darkness" to darkness.toString(),
            "animationSpeed" to animationSpeed.toString(),
            "fps" to fps.toString(),
            "animated" to animated.toString(),
            "typeface" to typeface.name,
            "fontWeight" to fontWeight.name,
            "fontSize" to fontSize.toString(),
            "spacing" to spacing.toString(),
            "alignment" to alignment.name,
            "offsetMs" to offsetMs.toString(),
            "translation" to translation.toString(),
            "romanization" to romanization.toString(),
            "harmony" to harmony.toString(),
            "wordTiming" to wordTiming.toString(),
            "estimateTiming" to estimateTiming.toString(),
        )
        for ((key, value) in values) {
            if (written[key] != value) store.put(key, value)
        }
        written = values
    }

    private fun number(key: String, fallback: Int, range: IntRange) = store.getInt(key, fallback).coerceIn(range)

    private inline fun <reified T : Enum<T>> choice(key: String, fallback: T): T {
        val stored = store.get(key, fallback.name)
        return enumValues<T>().firstOrNull { it.name == stored } ?: fallback
    }
}
