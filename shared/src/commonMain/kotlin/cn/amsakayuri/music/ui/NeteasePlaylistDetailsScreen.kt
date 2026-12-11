package cn.amsakayuri.music.ui

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.amsakayuri.music.account.NeteaseAccount
import cn.amsakayuri.music.account.NeteasePlaylist
import cn.amsakayuri.music.account.NeteasePlaylistTrack
import cn.amsakayuri.music.account.NeteasePlaylists
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.painterResource
import yurilyric.shared.generated.resources.Res
import yurilyric.shared.generated.resources.lucide_heart
import yurilyric.shared.generated.resources.lucide_heart_filled
import yurilyric.shared.generated.resources.lucide_pause
import yurilyric.shared.generated.resources.lucide_play
import yurilyric.shared.generated.resources.lucide_search
import yurilyric.shared.generated.resources.lucide_shuffle

private enum class TrackOrder(val label: String) {
    Playlist("默认顺序"),
    Title("按歌曲名"),
    Artist("按歌手"),
}

private data class PlayingTrack(val id: Long?, val playing: Boolean)

@Composable
internal fun NeteasePlaylistDetailsScreen(
    playlist: NeteasePlaylist,
    account: NeteaseAccount,
    playback: PlaybackController,
    onSignIn: (() -> Unit)? = null,
) {
    var current by remember(playlist.id) { mutableStateOf(playlist) }
    val loadedTracks = remember(playlist.id) { mutableStateListOf<NeteasePlaylistTrack>() }
    var complete by remember(playlist.id) { mutableStateOf(false) }
    var pendingPlay by remember(playlist.id) { mutableStateOf<PlaybackAction.PlayNeteasePlaylist?>(null) }
    var failed by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var attempt by remember { mutableIntStateOf(0) }
    LaunchedEffect(account, playlist.id, attempt) {
        failed = false
        loading = true
        val refreshing = complete
        val refreshed = mutableListOf<NeteasePlaylistTrack>()
        try {
            if (!refreshing) loadedTracks.clear()
            account.playlistTrackPages(playlist.id).collect { page ->
                current = page.playlist
                if (refreshing) refreshed.addAll(page.tracks) else loadedTracks.addAll(page.tracks)
            }
            if (refreshing) {
                loadedTracks.clear()
                loadedTracks.addAll(refreshed)
            }
            complete = true
            pendingPlay?.let { playback.perform(it.copy(tracks = loadedTracks.toList())) }
            pendingPlay = null
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            pendingPlay = null
            failed = true
        } finally {
            loading = false
        }
    }

    val tracks = loadedTracks.toList()
    NeteaseTrackListScreen(
        title = current.name,
        coverUrl = current.coverUrl,
        trackCount = current.trackCount,
        tracks = tracks,
        account = account,
        playback = playback,
        loading = loading,
        status = when {
            failed -> "无法加载歌单歌曲"
            pendingPlay != null -> "正在准备完整播放队列…"
            else -> null
        },
        onRefresh = { attempt++ },
        onRetry = if (failed) ({ attempt++ }) else null,
        onSignIn = onSignIn,
    ) { shuffle, startTrackId, startCover ->
        val command = PlaybackAction.PlayNeteasePlaylist(tracks, shuffle, startTrackId, startCover, sourcePlaylistId = current.id)
        if (complete) playback.perform(command)
        else if (loading) pendingPlay = command
    }
}

@Composable
internal fun NeteaseTrackListScreen(
    title: String,
    coverUrl: String?,
    trackCount: Int,
    tracks: List<NeteasePlaylistTrack>,
    account: NeteaseAccount,
    playback: PlaybackController,
    loading: Boolean,
    status: String?,
    onRefresh: (() -> Unit)?,
    onRetry: (() -> Unit)? = null,
    onSignIn: (() -> Unit)? = null,
    roaming: Boolean = false,
    onPlay: (shuffle: Boolean, startTrackId: Long?, startCover: ImageBitmap?) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var order by remember { mutableStateOf(TrackOrder.Playlist) }
    var likeError by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val likedTracks by account.likedTrackIds.collectAsState()
    val playing by remember(playback, roaming) {
        playback.state.map { state ->
            val trackId = if (!roaming || state.roaming) state.currentNeteaseTrackId else null
            PlayingTrack(trackId, state.playing)
        }.distinctUntilChanged()
    }.collectAsState(PlayingTrack(null, false))
    val cover = rememberPlaylistCover(account, coverUrl)
    fun playPlaylist(shuffle: Boolean, startTrackId: Long? = null, startCover: ImageBitmap? = null) {
        if (onSignIn != null) onSignIn() else onPlay(shuffle, startTrackId, startCover)
    }
    val displayed by produceState(tracks, tracks, query, order) {
        val term = query.trim()
        value = if (term.isEmpty() && order == TrackOrder.Playlist) tracks else withContext(Dispatchers.Default) {
            val matching = if (term.isEmpty()) tracks else tracks.filter {
                it.title.contains(term, ignoreCase = true) || it.artist.contains(term, ignoreCase = true) ||
                    it.album.contains(term, ignoreCase = true)
            }
            when (order) {
                TrackOrder.Playlist -> matching
                TrackOrder.Title -> matching.sortedBy { it.title.lowercase() }
                TrackOrder.Artist -> matching.sortedBy { it.artist.lowercase() }
            }
        }
    }
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 660.dp
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = if (wide) 28.dp else 16.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(if (wide) 24.dp else 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TrackArtwork(cover, Modifier.size(if (wide) 152.dp else 96.dp), cornerRadius = 14.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            title,
                            style = if (wide) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text("共 $trackCount 首歌曲", color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { playPlaylist(shuffle = false) },
                                enabled = tracks.isNotEmpty(),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                            ) {
                                Icon(painterResource(Res.drawable.lucide_play), null, Modifier.size(15.dp))
                                Text(if (roaming) "播放漫游" else "播放全部", Modifier.padding(start = 5.dp))
                            }
                            if (!roaming) {
                                FilledTonalButton(
                                    onClick = { playPlaylist(shuffle = true) },
                                    enabled = tracks.isNotEmpty(),
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                ) {
                                    Icon(painterResource(Res.drawable.lucide_shuffle), null, Modifier.size(15.dp))
                                    Text("随机", Modifier.padding(start = 5.dp))
                                }
                            }
                        }
                    }
                }
            }
            if (tracks.isNotEmpty()) {
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = { Text("在歌单中搜索", maxLines = 1) },
                            leadingIcon = { Icon(painterResource(Res.drawable.lucide_search), null, Modifier.size(16.dp)) },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = colors.surfaceContainerHigh,
                                unfocusedContainerColor = colors.surfaceContainer,
                                focusedIndicatorColor = Color.Transparent,
                                unfocusedIndicatorColor = Color.Transparent,
                            ),
                            shape = RoundedCornerShape(12.dp),
                        )
                        TrackOrderMenu(order) { order = it }
                        if (wide && onRefresh != null) TextButton(onClick = onRefresh, enabled = !loading) { Text("刷新") }
                    }
                }
            }
            if (status != null || displayed.isEmpty() || likeError) {
                item {
                    val label = status ?: when {
                        loading -> "正在加载歌曲…"
                        likeError -> "未能更新喜欢状态，请重试"
                        tracks.isEmpty() -> "此歌单暂无可显示的歌曲"
                        else -> "没有匹配的歌曲"
                    }
                    Text(label, Modifier.padding(vertical = 5.dp), color = colors.onSurfaceVariant)
                    if (onRetry != null) TextButton(onClick = onRetry) { Text("重试") }
                    if (onSignIn != null && tracks.isEmpty()) TextButton(onClick = onSignIn) { Text("登录网易云音乐") }
                    if (onRefresh != null && !loading && onRetry == null && tracks.isEmpty()) {
                        TextButton(onClick = onRefresh) { Text("刷新") }
                    }
                }
            }
            items(displayed) { track ->
                PlaylistTrackCard(
                    track = track,
                    account = account,
                    wide = wide,
                    selected = playing.id == track.id,
                    playing = playing.id == track.id && playing.playing,
                    liked = track.id in likedTracks,
                    onPlay = { artwork -> playPlaylist(shuffle = false, startTrackId = track.id, startCover = artwork) },
                    onPause = { playback.perform(PlaybackAction.TogglePlaying) },
                    onToggleLike = like@{
                        if (onSignIn != null) {
                            onSignIn()
                            return@like
                        }
                        scope.launch {
                            likeError = false
                            try {
                                account.toggleTrackLike(track.id)
                            } catch (error: CancellationException) {
                                throw error
                            } catch (_: Exception) {
                                likeError = true
                            }
                        }
                    },
                )
            }
        }
    }
}

@Composable
internal fun rememberPlaylistCover(account: NeteasePlaylists, coverUrl: String?): ImageBitmap? {
    val url = coverUrl?.takeIf(String::isNotBlank) ?: return null
    return key(account, url) {
        produceState<ImageBitmap?>(null) { value = account.loadPlaylistCover(url) }.value
    }
}

@Composable
private fun TrackOrderMenu(order: TrackOrder, onChange: (TrackOrder) -> Unit) {
    FloatingSelect("歌曲排序", order, TrackOrder.entries.map { SelectOption(it, it.label) }, onChange)
}

@Composable
private fun PlaylistTrackCard(
    track: NeteasePlaylistTrack,
    account: NeteaseAccount,
    wide: Boolean,
    selected: Boolean,
    playing: Boolean,
    liked: Boolean,
    onPlay: (ImageBitmap?) -> Unit,
    onPause: () -> Unit,
    onToggleLike: () -> Unit,
) {
    val cover = track.coverUrl?.let { url ->
        key(account, url) {
            produceState<ImageBitmap?>(null) { value = account.loadTrackCover(url) }.value
        }
    }
    val colors = MaterialTheme.colorScheme
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    Surface(
        onClick = { onPlay(cover) },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = when {
            selected -> colors.primaryContainer
            hovered -> colors.surfaceContainer
            else -> Color.Transparent
        },
        interactionSource = interactions,
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlaybackIconButton(
                icon = if (playing) Res.drawable.lucide_pause else Res.drawable.lucide_play,
                label = if (playing) "暂停 ${track.title}" else "播放 ${track.title}",
                onClick = { if (playing) onPause() else onPlay(cover) },
                active = selected,
            )
            TrackArtwork(cover, Modifier.size(42.dp), cornerRadius = 7.dp)
            Column(Modifier.weight(1.4f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(track.title, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val secondary = if (wide) track.artist else listOf(track.artist, track.album).filter { it.isNotBlank() }.joinToString(" · ")
                Text(secondary, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            PlaybackIconButton(
                icon = if (liked) Res.drawable.lucide_heart_filled else Res.drawable.lucide_heart,
                label = if (liked) "取消喜欢 ${track.title}" else "喜欢 ${track.title}",
                onClick = onToggleLike,
                tint = if (liked) colors.primary else Color.Unspecified,
            )
            if (wide) {
                Text(
                    text = track.album,
                    modifier = Modifier.weight(1f),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (wide) {
                val seconds = track.durationMs / 1000
                Text(
                    text = if (seconds > 0) "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}" else "",
                    modifier = Modifier.width(38.dp),
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}
