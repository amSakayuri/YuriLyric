package cn.amsakayuri.music.account

enum class NeteaseSearchCategory(val label: String) {
    Songs("歌曲"), Playlists("歌单"), Artists("歌手"),
}

sealed interface NeteaseSearchHit {
    val id: Long

    data class Song(val track: NeteasePlaylistTrack) : NeteaseSearchHit {
        override val id: Long get() = track.id
    }
    sealed interface Detail : NeteaseSearchHit

    data class Playlist(override val id: Long, val name: String, val coverUrl: String?, val trackCount: Int?) : Detail
    data class Artist(override val id: Long, val name: String, val coverUrl: String?, val aliases: List<String>) : Detail
}

data class NeteaseSearchPage(val hits: List<NeteaseSearchHit>, val hasMore: Boolean)

data class NeteaseArtistDetails(
    val artist: NeteaseSearchHit.Artist,
    val description: String?,
    val popularTracks: List<NeteasePlaylistTrack>,
)

interface NeteaseSearch {
    suspend fun search(keyword: String, category: NeteaseSearchCategory, offset: Int, limit: Int): NeteaseSearchPage
    suspend fun getArtistDetails(artist: NeteaseSearchHit.Artist): NeteaseArtistDetails
}
