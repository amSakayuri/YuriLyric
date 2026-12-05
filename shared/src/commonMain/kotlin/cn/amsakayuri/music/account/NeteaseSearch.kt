package cn.amsakayuri.music.account

enum class NeteaseSearchCategory(val label: String) {
    Songs("歌曲"), Playlists("歌单"), Artists("歌手"),
}

sealed interface NeteaseSearchHit {
    val id: Long

    data class Song(val track: NeteasePlaylistTrack) : NeteaseSearchHit {
        override val id: Long get() = track.id
    }
    data class Playlist(override val id: Long, val name: String, val coverUrl: String?, val trackCount: Int?) : NeteaseSearchHit
    data class Artist(override val id: Long, val name: String, val coverUrl: String?, val aliases: List<String>) : NeteaseSearchHit
}

data class NeteaseSearchPage(val hits: List<NeteaseSearchHit>, val hasMore: Boolean)

interface NeteaseSearch {
    suspend fun search(keyword: String, category: NeteaseSearchCategory, offset: Int, limit: Int): NeteaseSearchPage
}
