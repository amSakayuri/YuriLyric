package cn.amsakayuri.music.account

import cn.amsakayuri.music.ui.PlaybackQuality
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.IOException
import top.fpsmaster.music.NeteaseMusicApi

internal fun NeteaseMusicApi.playbackUrl(trackId: Long, quality: PlaybackQuality): String? {
    val level = when (quality) {
        PlaybackQuality.Standard -> "standard"
        PlaybackQuality.Higher -> "higher"
        PlaybackQuality.High -> "exhigh"
        PlaybackQuality.Lossless -> "lossless"
        PlaybackQuality.HiRes -> "hires"
        PlaybackQuality.Enhanced -> "jyeffect"
        PlaybackQuality.DolbyAtmos -> "dolby"
        PlaybackQuality.Vivid -> "vivid"
        PlaybackQuality.Master -> "jymaster"
        PlaybackQuality.Surround -> "sky"
    }
    val parameters = mutableMapOf(
        "ids" to "[$trackId]",
        "level" to level,
        "encodeType" to if (quality == PlaybackQuality.Vivid) "mp3" else "flac",
    )
    if (quality == PlaybackQuality.Surround) parameters["immerseType"] = "ste"

    val cookieOverride = if (quality == PlaybackQuality.Vivid) "$cookie; os=android; appver=9.5.61" else null
    val response = call("/weapi/song/enhance/player/url/v1", parameters, cookieOverride)
    val result = JsonParser.parseString(response.body).asJsonObject
    val code = result.getAsJsonPrimitive("code")?.asInt
    if (code == 301 || code == 401 || code == -460) throw IOException("NetEase playback request failed ($code)")
    if (code != 200) return null
    val item = (result["data"] as? JsonArray)?.firstOrNull() as? JsonObject ?: return null
    val delivered = item.get("level")?.takeIf { it.isJsonPrimitive }?.asString
    if (!delivered.isNullOrBlank() && delivered != level) return null
    if (quality != PlaybackQuality.Standard && item.get("freeTrialInfo")?.isJsonObject == true) return null
    return item.get("url")?.takeIf { it.isJsonPrimitive }?.asString?.takeIf(String::isNotBlank)
}
