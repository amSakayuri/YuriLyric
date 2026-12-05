package cn.amsakayuri.music.account

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.IOException
import top.fpsmaster.music.NeteaseMusicApi

internal fun NeteaseMusicApi.fetchTrackGenre(trackId: Long): String? =
    parseTrackGenre(call("/weapi/song/play/about/block/page", mapOf("songId" to trackId.toString())).body)

internal fun parseTrackGenre(response: String): String? {
    val root = JsonParser.parseString(response).asJsonObject
    if (root["code"]?.asInt != 200) throw IOException("NetEase track metadata request failed")
    val data = root.getAsJsonObject("data") ?: throw IOException("Missing NetEase track metadata")
    val blocks = data.getAsJsonArray("blocks") ?: throw IOException("Missing NetEase metadata blocks")
    val basic = blocks.asSequence().filter { it.isJsonObject }.map { it.asJsonObject }
        .firstOrNull { it.string("code") == "SONG_PLAY_ABOUT_SONG_BASIC" } ?: return null
    val creatives = basic.get("creatives")?.takeIf { it.isJsonArray }?.asJsonArray ?: return null
    return creatives.asSequence().filter { it.isJsonObject }.map { it.asJsonObject }
        .filter { it.string("creativeType") == "songTag" }
        .flatMap { it.get("resources")?.takeIf { resources -> resources.isJsonArray }?.asJsonArray?.asSequence().orEmpty() }
        .filter { it.isJsonObject }
        .map { it.asJsonObject }
        .filter { it.string("resourceType") == "melody_style" && it["valid"]?.takeIf { value -> value.isJsonPrimitive }?.asBoolean != false }
        .mapNotNull { it.objectOrNull("uiElement")?.objectOrNull("mainTitle")?.string("title") }
        .map { it.substringBefore('-').trim() }
        .firstOrNull { it.isNotEmpty() }
}

private fun JsonObject.string(key: String): String? =
    get(key)?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }?.asString

private fun JsonObject.objectOrNull(key: String): JsonObject? =
    get(key)?.takeIf { it.isJsonObject }?.asJsonObject
