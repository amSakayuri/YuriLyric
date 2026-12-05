package cn.amsakayuri.music.account

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import top.fpsmaster.music.NeteaseMusicApi
import top.fpsmaster.music.lyric.LyricParser
import java.io.IOException
import kotlin.math.abs

internal fun NeteaseMusicApi.fetchSyncedLyrics(trackId: Long): List<SyncedLyricLine> {
    require(trackId > 0)
    val response = call(
        "/weapi/song/lyric",
        mapOf("id" to trackId.toString(), "lv" to "-1", "kv" to "-1", "tv" to "-1",
            "rv" to "-1", "yv" to "-1", "ytv" to "-1", "yrv" to "-1"),
    )
    val data = JsonParser.parseString(response.body).asJsonObject
    if (data.get("code")?.asInt != 200) throw IOException("NetEase lyrics request failed")
    return parseSyncedLyrics(data)
}

private val VoicePrefix = Regex("^(v[12]|bg|男|女|合|和声)[：:]\\s*", RegexOption.IGNORE_CASE)
private val WrappedHarmony = Regex("^(?:\\(.*\\)|（.*）)$")

internal fun parseSyncedLyrics(data: JsonObject): List<SyncedLyricLine> {
    fun channel(name: String) = (data.get(name) as? JsonObject)?.get("lyric")
        ?.takeIf { it.isJsonPrimitive }?.asString?.takeIf(String::isNotBlank)

    val lrc = channel("lrc")
    val translation = channel("tlyric")
    val yrc = channel("yrc")
    val main = LyricParser.parse(lrc, translation, yrc).filter { !it.isMetadata && it.text.isNotBlank() }
        .ifEmpty { LyricParser.parse(lrc, translation).filter { it.text.isNotBlank() } }
    val translatedWords = LyricParser.parse(null, yrc = channel("ytlrc")).filter { !it.isMetadata }
    val romanized = LyricParser.parse(channel("romalrc"), yrc = channel("yromalrc"))
        .filter { !it.isMetadata && it.text.isNotBlank() }
    val legacyVoices = LyricParser.parse(lrc).filter { VoicePrefix.containsMatchIn(it.text) }
    return main.map { line ->
        val tag = VoicePrefix.find(line.text)
        val legacy = legacyVoices.minByOrNull { abs(it.startMs - line.startMs) }
            ?.takeIf { abs(it.startMs - line.startMs) < 380 }
        val voice = when ((tag ?: legacy?.let { VoicePrefix.find(it.text) })?.groupValues?.get(1)?.lowercase()) {
            "v2", "女" -> LyricVoice.Reply
            "bg", "合", "和声" -> LyricVoice.Harmony
            else -> if (WrappedHarmony.matches(line.text.trim())) LyricVoice.Harmony else LyricVoice.Lead
        }
        var prefixLength = tag?.value?.length ?: 0
        SyncedLyricLine(
            line.startMs, line.durationMs, line.text.drop(prefixLength),
            line.words.mapNotNull { word ->
                val removed = prefixLength.coerceAtMost(word.text.length)
                prefixLength -= removed
                word.text.drop(removed).takeIf(String::isNotEmpty)
                    ?.let { SyncedLyricWord(word.startMs, word.durationMs, it) }
            },
            line.translation ?: translatedWords.minByOrNull { abs(it.startMs - line.startMs) }
                ?.takeIf { abs(it.startMs - line.startMs) < 500 }?.text,
            romanized.minByOrNull { abs(it.startMs - line.startMs) }
                ?.takeIf { abs(it.startMs - line.startMs) < 500 }?.text,
            voice,
        )
    }.filter { it.text.isNotBlank() }
}
