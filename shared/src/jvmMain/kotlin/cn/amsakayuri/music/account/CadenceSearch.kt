package cn.amsakayuri.music.account

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.IOException
import top.fpsmaster.music.NeteaseMusicApi

internal fun NeteaseMusicApi.searchPage(
    keyword: String, category: NeteaseSearchCategory, offset: Int, limit: Int,
): NeteaseSearchPage {
    val (type, key, countKey) = when (category) {
        NeteaseSearchCategory.Songs -> Triple("1", "songs", "songCount")
        NeteaseSearchCategory.Playlists -> Triple("1000", "playlists", "playlistCount")
        NeteaseSearchCategory.Artists -> Triple("100", "artists", "artistCount")
    }
    val response = call("/weapi/cloudsearch/pc", mapOf(
        "s" to keyword, "type" to type, "offset" to offset.toString(), "limit" to limit.toString(), "total" to "true",
    ))
    val root = JsonParser.parseString(response.body).asJsonObject
    if (root.text("code") != "200") throw IOException("NetEase search request failed")
    val result = root["result"] as? JsonObject ?: throw IOException("Missing NetEase search result")
    val items = result[key] as? JsonArray
    val hits = items?.asList().orEmpty().mapNotNull { item ->
        val obj = item as? JsonObject ?: return@mapNotNull null
        val id = obj.text("id")?.toLongOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
        val name = obj.text("name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        when (category) {
            NeteaseSearchCategory.Songs -> {
                val album = obj["al"] as? JsonObject
                val artists = obj["ar"] as? JsonArray
                NeteaseSearchHit.Song(NeteasePlaylistTrack(id, name,
                    artists?.asList().orEmpty().mapNotNull { (it as? JsonObject)?.text("name") }.joinToString(" / "),
                    album = album?.text("name").orEmpty(), coverUrl = album?.text("picUrl"),
                    durationMs = obj.text("dt")?.toLongOrNull()?.coerceAtLeast(0) ?: 0L))
            }
            NeteaseSearchCategory.Playlists -> NeteaseSearchHit.Playlist(id, name, obj.text("coverImgUrl"),
                obj.text("trackCount")?.toIntOrNull()?.takeIf { it >= 0 })
            NeteaseSearchCategory.Artists -> NeteaseSearchHit.Artist(id, name, obj.text("picUrl") ?: obj.text("img1v1Url"),
                (obj["alias"] as? JsonArray)?.asList().orEmpty().filter { it.isJsonPrimitive }.map { it.asString })
        }
    }.distinctBy { it.id }
    val count = result.text(countKey)?.toLongOrNull()
    val rawCount = items?.size() ?: 0
    val hasMore = rawCount > 0 && (count?.let { offset.toLong() + rawCount < it } ?: (rawCount >= limit))
    return NeteaseSearchPage(hits, hasMore)
}

private fun JsonObject.text(key: String): String? = get(key)?.takeIf { it.isJsonPrimitive }?.asString

internal fun NeteaseMusicApi.fetchArtistDetails(artist: NeteaseSearchHit.Artist): NeteaseArtistDetails {
    val response = call("/weapi/v1/artist/${artist.id}", emptyMap())
    val root = JsonParser.parseString(response.body).asJsonObject
    if (root.text("code") != "200") throw IOException("NetEase artist request failed")
    val details = root["artist"] as? JsonObject ?: throw IOException("Missing NetEase artist details")
    val aliases = (details["alias"] as? JsonArray)?.filter { it.isJsonPrimitive }?.map { it.asString }
    val tracks = (root["hotSongs"] as? JsonArray)
        ?.mapNotNull { (it as? JsonObject)?.toTrack() }
        ?.distinctBy { it.id }
        .orEmpty()
    return NeteaseArtistDetails(
        artist = artist.copy(
            name = details.text("name")?.takeIf(String::isNotBlank) ?: artist.name,
            coverUrl = details.text("picUrl") ?: details.text("img1v1Url") ?: artist.coverUrl,
            aliases = aliases.orEmpty().ifEmpty { artist.aliases },
        ),
        description = details.text("briefDesc")?.takeIf(String::isNotBlank),
        popularTracks = tracks,
    )
}
