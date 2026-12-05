package cn.amsakayuri.music.account

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonArray
import java.io.IOException
import java.net.URLEncoder
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.flow
import top.fpsmaster.music.NeteaseMusicApi

internal class CadencePlaylistRequests(private val client: NeteaseMusicApi, private val userId: Long) {
    fun list(): List<NeteasePlaylist> {
        val playlists = linkedMapOf<Long, NeteasePlaylist>()
        var offset = 0
        while (true) {
            val response = request(
                "/weapi/user/playlist",
                mapOf("uid" to userId.toString(), "limit" to "50", "offset" to offset.toString(), "includeVideo" to "false"),
            )
            val page = response.get("playlist")?.takeIf { it.isJsonArray }?.asJsonArray
                ?: throw IOException("Missing playlist list")
            val sizeBefore = playlists.size
            for (entry in page) {
                val item = entry as? JsonObject ?: continue
                val playlist = item.toPlaylist() ?: continue
                playlists[playlist.id] = playlist
            }
            val more = response.string("more")?.toBooleanStrictOrNull() ?: (page.size() >= 50)
            if (!more) return playlists.values.toList()
            if (playlists.size == sizeBefore) throw IOException("Playlist pagination made no progress")
            offset += page.size()
        }
    }

    fun trackPages(playlistId: Long) = flow {
        val preview = playlistData(playlistId, embeddedLimit = 40)
        val count = preview.string("trackCount")?.toIntOrNull() ?: 0
        val data = if (preview.array("trackIds") == null && count > (preview.array("tracks")?.size() ?: 0)) {
            playlistData(playlistId, embeddedLimit = 1000)
        } else preview
        val playlist = data.toPlaylist() ?: throw IOException("Missing playlist ID")
        val embeddedTracks = data.array("tracks")?.mapNotNull { (it as? JsonObject)?.toTrack() }.orEmpty()
        val orderedIds = data.array("trackIds")?.mapNotNull { (it as? JsonObject)?.positiveId() }
        if (orderedIds == null) {
            if (data.array("tracks") == null && playlist.trackCount > 0) throw IOException("Missing playlist tracks")
            emit(NeteasePlaylistTrackPage(playlist, embeddedTracks))
            return@flow
        }

        val tracksById = embeddedTracks.associateBy { it.id }.toMutableMap()
        if (orderedIds.isEmpty()) {
            emit(NeteasePlaylistTrackPage(playlist, emptyList()))
            return@flow
        }
        var offset = 0
        while (offset < orderedIds.size) {
            currentCoroutineContext().ensureActive()
            val end = minOf(offset + if (offset == 0) 40 else 100, orderedIds.size)
            val page = orderedIds.subList(offset, end)
            val missingIds = page.distinct().filterNot(tracksById::containsKey)
            if (missingIds.isNotEmpty()) {
                val entries = missingIds.joinToString(prefix = "[", postfix = "]") { "{\"id\":$it}" }
                val payload = request("/weapi/v3/song/detail", mapOf("c" to entries))
                val tracks = payload.array("songs") ?: throw IOException("Missing song details")
                for (entry in tracks) {
                    val track = (entry as? JsonObject)?.toTrack() ?: continue
                    tracksById[track.id] = track
                }
            }
            emit(NeteasePlaylistTrackPage(playlist, page.mapNotNull(tracksById::get)))
            offset = end
        }
    }

    private fun playlistData(playlistId: Long, embeddedLimit: Int): JsonObject =
        request(
            "/weapi/v6/playlist/detail",
            mapOf("id" to playlistId.toString(), "n" to embeddedLimit.toString(), "s" to "0"),
        ).get("playlist") as? JsonObject ?: throw IOException("Missing playlist details")

    fun create(name: String, isPrivate: Boolean): Long {
        val response = write(
            "/weapi/playlist/create",
            mapOf("name" to name, "privacy" to if (isPrivate) "10" else "0", "type" to "NORMAL"),
        )
        return (response.string("id") ?: (response.get("playlist") as? JsonObject)?.string("id"))
            ?.toLongOrNull()?.takeIf { it > 0 } ?: throw IOException("Missing new playlist ID")
    }

    fun delete(playlistId: Long) {
        write("/weapi/playlist/remove", mapOf("ids" to "[$playlistId]"))
    }

    fun likedTracks(): Set<Long> =
        request("/weapi/song/like/get", mapOf("uid" to userId.toString())).array("ids")
            ?.mapNotNull { it.takeIf { value -> value.isJsonPrimitive }?.asString?.toLongOrNull() }
            ?.toSet() ?: throw IOException("Missing NetEase liked tracks")

    fun setLiked(trackId: Long, liked: Boolean) {
        write("/weapi/radio/like", mapOf("alg" to "itembased", "trackId" to trackId.toString(), "like" to liked.toString(), "time" to "3"))
    }

    fun changeTracks(playlistId: Long, trackIds: List<Long>, add: Boolean) {
        val response = write(
            "/weapi/playlist/manipulate/tracks",
            mapOf(
                "op" to if (add) "add" else "del",
                "pid" to playlistId.toString(),
                "trackIds" to trackIds.distinct().joinToString(prefix = "[", postfix = "]") { "\"$it\"" },
                "imme" to "true",
            ),
        )
        val nestedCode = (response.get("body") as? JsonObject)?.string("code")?.toIntOrNull()
        if (nestedCode != null && nestedCode != 200) throw IOException("NetEase track change failed ($nestedCode)")
    }

    private fun write(path: String, parameters: Map<String, String>): JsonObject {
        val csrf = client.cookie.split(';').firstNotNullOfOrNull { part ->
            val cookie = part.trim()
            cookie.substringAfter("__csrf=", "").takeIf { cookie.startsWith("__csrf=") && it.isNotEmpty() }
        }.orEmpty()
        val encodedCsrf = URLEncoder.encode(csrf, Charsets.UTF_8)
        return request("$path?csrf_token=$encodedCsrf", parameters + ("csrf_token" to csrf))
    }

    private fun request(path: String, parameters: Map<String, String>): JsonObject {
        val result = client.call(path, parameters)
        val response = JsonParser.parseString(result.body).asJsonObject
        val code = response.string("code")?.toIntOrNull()
        if (code != 200) throw IOException("NetEase playlist request failed ($code)")
        return response
    }

    private fun JsonObject.string(name: String): String? =
        get(name)?.takeIf { it.isJsonPrimitive }?.asString

    private fun JsonObject.array(name: String): JsonArray? = get(name) as? JsonArray

    private fun JsonObject.positiveId(): Long? = string("id")?.toLongOrNull()?.takeIf { it > 0 }

    private fun JsonObject.toPlaylist(): NeteasePlaylist? {
        val id = positiveId() ?: return null
        return NeteasePlaylist(id, string("name").orEmpty(), string("coverImgUrl"), string("trackCount")?.toIntOrNull()?.coerceAtLeast(0) ?: 0)
    }

    private fun JsonObject.toTrack(): NeteasePlaylistTrack? {
        val id = positiveId() ?: return null
        val artist = (array("ar") ?: array("artists"))?.mapNotNull { (it as? JsonObject)?.string("name") }
            ?.joinToString(" / ").orEmpty()
        val album = (get("al") ?: get("album")) as? JsonObject
        return NeteasePlaylistTrack(
            id, string("name").orEmpty(), artist,
            album = album?.string("name").orEmpty(),
            coverUrl = album?.string("picUrl"),
            durationMs = (string("dt") ?: string("duration"))?.toLongOrNull()?.coerceAtLeast(0) ?: 0,
        )
    }
}
