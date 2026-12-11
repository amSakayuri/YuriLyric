package cn.amsakayuri.music.account

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.IOException
import top.fpsmaster.music.NeteaseMusicApi

internal fun NeteaseMusicApi.fetchRoamingTracks(): List<NeteasePlaylistTrack> =
    parseRoamingTracks(call("/weapi/v1/radio/get", emptyMap()).body)

internal fun parseRoamingTracks(body: String): List<NeteasePlaylistTrack> {
    val response = JsonParser.parseString(body) as? JsonObject ?: throw IOException("Invalid NetEase FM response")
    val code = response.get("code")?.takeIf { it.isJsonPrimitive }?.asString?.toIntOrNull()
    if (code != 200) throw IOException("NetEase FM request failed ($code)")
    val tracks = response.get("data") as? JsonArray ?: throw IOException("Missing NetEase FM tracks")
    return tracks.mapNotNull { (it as? JsonObject)?.toTrack()?.takeIf { song -> song.title.isNotBlank() } }
        .distinctBy { it.id }
}
