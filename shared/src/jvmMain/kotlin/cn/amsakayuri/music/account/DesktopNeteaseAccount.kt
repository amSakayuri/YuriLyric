package cn.amsakayuri.music.account

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.IOException
import java.net.URI
import java.time.Duration
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.jetbrains.skia.Image
import cn.amsakayuri.music.ui.PlaybackQuality
import top.fpsmaster.music.MusicApiException
import top.fpsmaster.music.NeteaseMusicApi
import top.fpsmaster.music.QrLoginState
import top.fpsmaster.music.http.MusicHttp

class DesktopNeteaseAccount internal constructor(
    private val scope: CoroutineScope,
    private val http: MusicHttp,
    private val credentials: WindowsNeteaseCredentialStore?,
) : NeteaseAccount, NeteaseSearch {
    internal constructor(scope: CoroutineScope, http: MusicHttp) : this(scope, http, null)

    constructor(scope: CoroutineScope) : this(
        scope,
        MusicHttp(connectTimeoutMs = 8_000, readTimeoutMs = 8_000, totalTimeoutMs = 12_000),
        defaultNeteaseCredentialStore(),
    )

    private class Session(val client: NeteaseMusicApi, val userId: Long) {
        val playlists = CadencePlaylistRequests(client)
        val operations = Mutex()
    }

    private data class AccountInfo(val userId: Long, val profile: NeteaseProfile)

    private val account = MutableStateFlow<NeteaseProfile?>(null)
    override val profile = account.asStateFlow()
    private val playlists = MutableStateFlow(NeteasePlaylistState())
    override val playlistState = playlists.asStateFlow()
    private val liked = MutableStateFlow<Set<Long>>(emptySet())
    override val likedTrackIds = liked.asStateFlow()
    private val sessionLock = Mutex()
    private var session: Session? = null
    private val artworkRequests = Semaphore(4)
    private val artworkCache = LinkedHashMap<Pair<String, Int>, ImageBitmap>(32, 0.75f, true)
    private var artworkCacheBytes = 0L
    private val restoration = credentials?.let { scope.launch { restoreSession(it) } }

    private suspend fun restoreSession(store: WindowsNeteaseCredentialStore) {
        try {
            val cookie = withContext(Dispatchers.IO) { store.read() } ?: return
            val client = NeteaseMusicApi(http, initialCookie = cookie)
            val info = withContext(Dispatchers.IO) { fetchProfile(client) }
            sessionLock.withLock {
                currentCoroutineContext().ensureActive()
                if (session != null) return
                if (info == null) withContext(Dispatchers.IO) { store.clear() }
                else activateSession(client, info)
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // Keep the saved session when the service or local storage is temporarily unavailable.
        }
    }

    private fun activateSession(client: NeteaseMusicApi, info: AccountInfo) {
        val active = Session(client, info.userId)
        session = active
        playlists.value = NeteasePlaylistState(syncing = true)
        liked.value = emptySet()
        account.value = info.profile
        scope.launch {
            active.operations.withLock {
                synchronize(active)
                try {
                    val ids = withContext(Dispatchers.IO) { active.playlists.likedTracks(active.userId) }
                    sessionLock.withLock { if (session === active) liked.value = ids }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    // Playlist access is independent of the initial favorites request.
                }
            }
        }
    }

    override fun signIn() = flow {
        val client = NeteaseMusicApi(http)
        val challenge = withContext(Dispatchers.IO) { client.createQrCode() }
        val qr = qrImage(challenge.qrContent)
        var scanned = false
        emit(NeteaseQrStatus.Waiting(qr, scanned))
        val expiresAt = System.nanoTime() + Duration.ofMinutes(3).toNanos()
        while (System.nanoTime() < expiresAt) {
            delay(2_000)
            when (withContext(Dispatchers.IO) { client.checkQrCode(challenge) }) {
                QrLoginState.EXPIRED -> break
                QrLoginState.WAITING -> Unit
                QrLoginState.SCANNED -> if (!scanned) {
                    scanned = true
                    emit(NeteaseQrStatus.Waiting(qr, scanned))
                }
                QrLoginState.CONFIRMED -> {
                    val info = withContext(Dispatchers.IO) { fetchProfile(client) }
                        ?: throw IOException("NetEase did not confirm an authenticated session")
                    restoration?.cancel()
                    sessionLock.withLock {
                        currentCoroutineContext().ensureActive()
                        withContext(NonCancellable) {
                            withContext(Dispatchers.IO) { credentials?.save(client.cookie) }
                            activateSession(client, info)
                        }
                    }
                    emit(NeteaseQrStatus.SignedIn)
                    return@flow
                }
                QrLoginState.ERROR -> throw IOException("Unexpected QR status")
            }
        }
        emit(NeteaseQrStatus.Expired)
    }

    override suspend fun signOut() {
        restoration?.cancel()
        val previousSession = sessionLock.withLock {
            withContext(Dispatchers.IO) { credentials?.clear() }
            session.also {
                session = null
                playlists.value = NeteasePlaylistState()
                liked.value = emptySet()
                account.value = null
            }
        } ?: return
        previousSession.operations.withLock {
            try {
                withContext(Dispatchers.IO) { previousSession.client.call("/weapi/logout", emptyMap()) }
            } catch (_: MusicApiException) {
                // The app has already discarded its local session.
            } finally {
                previousSession.client.clearLogin()
            }
        }
    }

    override suspend fun refreshPlaylists() {
        val active = sessionLock.withLock { session } ?: return
        active.operations.withLock { synchronize(active) }
    }

    override suspend fun loadTrackCover(url: String): ImageBitmap? =
        loadCachedArtwork(url, size = 96)

    override suspend fun loadPlaylistCover(url: String): ImageBitmap? =
        loadCachedArtwork(url, size = 320)

    override suspend fun loadDailyRecommendations(): List<NeteasePlaylistTrack> = recommendationRequest {
        getDailyRecommendSongs().mapNotNull { track ->
            val id = track.id.toLongOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
            if (track.name.isBlank()) return@mapNotNull null
            NeteasePlaylistTrack(id, track.name, track.artists, track.album, track.coverUrl, track.durationMs.coerceAtLeast(0))
        }.distinctBy { it.id }
    }

    override suspend fun loadRoamingTracks(): List<NeteasePlaylistTrack> = recommendationRequest { fetchRoamingTracks() }

    private suspend fun recommendationRequest(request: NeteaseMusicApi.() -> List<NeteasePlaylistTrack>): List<NeteasePlaylistTrack> {
        val active = sessionLock.withLock { checkNotNull(session) { "NetEase account is signed out" } }
        val result = withContext(Dispatchers.IO) { active.client.request() }
        check(sessionLock.withLock { session === active }) { "NetEase account session changed" }
        return result
    }

    private suspend fun loadCachedArtwork(url: String, size: Int): ImageBitmap? {
        val key = url to size
        synchronized(artworkCache) { artworkCache[key] }?.let { return it }
        return artworkRequests.withPermit {
            synchronized(artworkCache) { artworkCache[key] }?.let { return@withPermit it }
            val image = withContext(Dispatchers.IO) { artwork(url, size) } ?: return@withPermit null
            synchronized(artworkCache) {
                artworkCache.put(key, image)?.let { artworkCacheBytes -= it.width.toLong() * it.height * 4 }
                artworkCacheBytes += image.width.toLong() * image.height * 4
                val entries = artworkCache.entries.iterator()
                while (artworkCacheBytes > 8 * 1024 * 1024 && entries.hasNext()) {
                    val removed = entries.next().value
                    artworkCacheBytes -= removed.width.toLong() * removed.height * 4
                    entries.remove()
                }
            }
            image
        }
    }

    override suspend fun loadAlbumCover(url: String): ImageBitmap? =
        withContext(Dispatchers.IO) { artwork(url, size = 768) }

    override suspend fun loadLyrics(trackId: Long): List<SyncedLyricLine> {
        val active = sessionLock.withLock { checkNotNull(session) { "NetEase account is signed out" } }
        val lyrics = withContext(Dispatchers.IO) { active.client.fetchSyncedLyrics(trackId) }
        check(sessionLock.withLock { session === active }) { "NetEase account session changed" }
        return lyrics
    }

    override suspend fun search(keyword: String, category: NeteaseSearchCategory, offset: Int, limit: Int): NeteaseSearchPage {
        val client = sessionLock.withLock { session?.client } ?: NeteaseMusicApi(http)
        return withContext(Dispatchers.IO) { client.searchPage(keyword, category, offset, limit) }
    }

    override suspend fun getArtistDetails(artist: NeteaseSearchHit.Artist): NeteaseArtistDetails {
        require(artist.id > 0) { "Invalid artist ID" }
        val client = sessionLock.withLock { session?.client } ?: NeteaseMusicApi(http)
        return withContext(Dispatchers.IO) { client.fetchArtistDetails(artist) }
    }

    suspend fun loadTrackGenre(trackId: Long): String? {
        require(trackId > 0) { "Invalid track ID" }
        val client = sessionLock.withLock { session?.client } ?: NeteaseMusicApi(http)
        return withContext(Dispatchers.IO) { client.fetchTrackGenre(trackId) }
    }

    override suspend fun toggleTrackLike(trackId: Long) {
        require(trackId > 0) { "Invalid track ID" }
        val active = sessionLock.withLock { checkNotNull(session) { "NetEase account is signed out" } }
        active.operations.withLock {
            check(sessionLock.withLock { session === active }) { "NetEase account session changed" }
            val ids = withContext(Dispatchers.IO) {
                val existing = active.playlists.likedTracks(active.userId)
                val shouldLike = trackId !in existing
                active.playlists.setLiked(trackId, shouldLike)
                if (shouldLike) existing + trackId else existing - trackId
            }
            sessionLock.withLock { if (session === active) liked.value = ids }
            synchronize(active)
        }
    }

    internal suspend fun resolvePlaybackUrl(trackId: Long, quality: PlaybackQuality): String? {
        val active = sessionLock.withLock { checkNotNull(session) { "NetEase account is signed out" } }
        val url = withContext(Dispatchers.IO) {
            active.client.playbackUrl(trackId, quality)
        }
        check(sessionLock.withLock { session === active }) { "NetEase account session changed" }
        return url
    }

    override suspend fun getPlaylistDetails(playlistId: Long): NeteasePlaylistDetails {
        var playlist: NeteasePlaylist? = null
        val tracks = buildList {
            playlistTrackPages(playlistId).collect { page ->
                playlist = page.playlist
                addAll(page.tracks)
            }
        }
        val result = checkNotNull(playlist)
        return NeteasePlaylistDetails(result, result.coverUrl?.let { loadPlaylistCover(it) }, tracks)
    }

    override fun playlistTrackPages(playlistId: Long) = flow {
        require(playlistId > 0) { "Invalid playlist ID" }
        val active = sessionLock.withLock { session }
        val requests = active?.playlists ?: CadencePlaylistRequests(NeteaseMusicApi(http))
        requests.trackPages(playlistId).collect { page ->
            if (active != null) {
                check(sessionLock.withLock { session === active }) { "NetEase account session changed" }
            }
            emit(page)
        }
    }.flowOn(Dispatchers.IO)

    override suspend fun createPlaylist(name: String, isPrivate: Boolean): Long {
        val title = name.trim()
        require(title.isNotEmpty()) { "Playlist name must not be blank" }
        return editPlaylists { create(title, isPrivate) }
    }

    override suspend fun deletePlaylist(playlistId: Long) {
        require(playlistId > 0) { "Invalid playlist ID" }
        editPlaylists { delete(playlistId) }
    }

    override suspend fun addTracks(playlistId: Long, trackIds: List<Long>) = changeTracks(playlistId, trackIds, add = true)

    override suspend fun removeTracks(playlistId: Long, trackIds: List<Long>) = changeTracks(playlistId, trackIds, add = false)

    private suspend fun changeTracks(playlistId: Long, trackIds: List<Long>, add: Boolean) {
        require(playlistId > 0 && trackIds.isNotEmpty() && trackIds.all { it > 0 }) { "Invalid playlist or track IDs" }
        editPlaylists { changeTracks(playlistId, trackIds, add) }
    }

    private suspend fun <T> editPlaylists(operation: CadencePlaylistRequests.() -> T): T {
        val active = sessionLock.withLock { checkNotNull(session) { "NetEase account is signed out" } }
        return active.operations.withLock {
            check(sessionLock.withLock { session === active }) { "NetEase account session changed" }
            val result = withContext(Dispatchers.IO) { active.playlists.operation() }
            synchronize(active)
            result
        }
    }

    private suspend fun synchronize(active: Session) {
        if (!updatePlaylists(active) { it.copy(syncing = true, syncFailed = false) }) return
        try {
            val items = withContext(Dispatchers.IO) { active.playlists.list(active.userId) }
            updatePlaylists(active) { NeteasePlaylistState(items = items) }
        } catch (error: CancellationException) {
            withContext(NonCancellable) { updatePlaylists(active) { it.copy(syncing = false) } }
            throw error
        } catch (_: Exception) {
            updatePlaylists(active) { it.copy(syncing = false, syncFailed = true) }
        }
    }

    private suspend fun updatePlaylists(
        active: Session,
        transform: (NeteasePlaylistState) -> NeteasePlaylistState,
    ): Boolean = sessionLock.withLock {
        if (session !== active) return@withLock false
        playlists.value = transform(playlists.value)
        true
    }

    private fun fetchProfile(client: NeteaseMusicApi): AccountInfo? {
        val response = client.call("/weapi/w/nuser/account/get", emptyMap())
        val body = JsonParser.parseString(response.body).asJsonObject
        val code = body.text("code")?.toIntOrNull()
        if (code == 301 || (code == 200 && body.get("profile")?.isJsonNull == true)) return null
        if (code != 200) throw IOException("NetEase account request failed")
        val profile = body.get("profile") as? JsonObject ?: throw IOException("Missing account profile")
        val nickname = profile.text("nickname") ?: throw IOException("Missing account nickname")
        val id = (profile.text("userId") ?: (body.get("account") as? JsonObject)?.text("id"))
            ?.toLongOrNull()?.takeIf { it > 0 } ?: throw IOException("Missing account ID")
        return AccountInfo(id, NeteaseProfile(nickname, profile.text("avatarUrl")?.let { artwork(it, size = 96) }))
    }

    private fun JsonObject.text(name: String): String? =
        get(name)?.takeIf { it.isJsonPrimitive }?.asString?.takeIf { it.isNotBlank() }

    private fun artwork(url: String, size: Int): ImageBitmap? {
        return try {
            val source = URI(url)
            val host = source.host ?: return null
            if (!host.endsWith(".music.126.net")) return null
            val response = http.get("https://$host${source.rawPath}", query = mapOf("param" to "${size}y$size"))
            if (response.status == 200) Image.makeFromEncoded(response.bytes).toComposeImageBitmap() else null
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
    }

    private fun qrImage(url: String): ImageBitmap {
        val matrix = QRCodeWriter().encode(url, BarcodeFormat.QR_CODE, 1, 1)
        val module = 8
        val size = matrix.width * module
        val image = ImageBitmap(size, size)
        val canvas = Canvas(image)
        val paint = Paint().apply {
            color = Color.White
            isAntiAlias = false
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        paint.color = Color.Black
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                if (matrix[x, y]) {
                    val left = (x * module).toFloat()
                    val top = (y * module).toFloat()
                    canvas.drawRect(left, top, left + module, top + module, paint)
                }
            }
        }
        return image
    }
}
