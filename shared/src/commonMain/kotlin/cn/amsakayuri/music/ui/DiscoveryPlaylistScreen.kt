package cn.amsakayuri.music.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import cn.amsakayuri.music.account.NeteaseAccount
import cn.amsakayuri.music.account.NeteasePlaylistTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

internal enum class DiscoveryPlaylist(val title: String) {
    Daily("每日推荐"),
    Roaming("漫游"),
}

internal data class DiscoveryTracks(
    val tracks: List<NeteasePlaylistTrack> = emptyList(),
    val loading: Boolean = false,
    val status: String? = null,
    val canRetry: Boolean = false,
) {
    val coverUrl: String? = tracks.firstNotNullOfOrNull { it.coverUrl?.takeIf(String::isNotBlank) }
}

@Composable
internal fun rememberDiscoveryTracks(account: NeteaseAccount, playlist: DiscoveryPlaylist, attempt: Int): DiscoveryTracks {
    return produceState(DiscoveryTracks(loading = true), account, playlist, attempt) {
        value = value.copy(loading = true, status = null, canRetry = false)
        try {
            val tracks = when (playlist) {
                DiscoveryPlaylist.Daily -> account.loadDailyRecommendations()
                DiscoveryPlaylist.Roaming -> account.loadRoamingTracks()
            }
            value = DiscoveryTracks(
                tracks = tracks,
                status = if (tracks.isEmpty()) "暂无推荐歌曲" else null,
                canRetry = tracks.isEmpty(),
            )
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            value = value.copy(loading = false, status = "无法加载${playlist.title}歌曲", canRetry = true)
        }
    }.value
}

@Composable
internal fun rememberActiveRoaming(playback: PlaybackController): DiscoveryTracks? {
    val state by remember(playback) {
        playback.state.distinctUntilChanged { previous, next ->
            previous.roaming == next.roaming && previous.queue === next.queue &&
                previous.roamingRequest == next.roamingRequest
        }.map { if (it.roaming) it.queue to it.roamingRequest else null }.distinctUntilChanged()
    }.collectAsState(playback.state.value.let { if (it.roaming) it.queue to it.roamingRequest else null })
    val (queue, request) = state ?: return null
    val tracks = remember(queue) { queue.mapNotNull(DashboardTrack::toNeteaseTrack) }
    return remember(tracks, request) {
        DiscoveryTracks(
            tracks = tracks,
            loading = request == RoamingRequest.Loading,
            status = when (request) {
                RoamingRequest.Idle -> null
                RoamingRequest.Loading -> "正在补充歌曲…"
                RoamingRequest.Empty -> "暂时没有新歌曲"
                RoamingRequest.Failed -> "无法补充漫游歌曲"
            },
            canRetry = request == RoamingRequest.Empty || request == RoamingRequest.Failed,
        )
    }
}

@Composable
internal fun DiscoveryPlaylistScreen(
    playlist: DiscoveryPlaylist,
    content: DiscoveryTracks,
    account: NeteaseAccount,
    playback: PlaybackController,
    onRefresh: (() -> Unit)?,
    onSignIn: (() -> Unit)?,
) {
    val roaming = playlist == DiscoveryPlaylist.Roaming
    NeteaseTrackListScreen(
        title = playlist.title,
        coverUrl = content.coverUrl,
        trackCount = content.tracks.size,
        tracks = content.tracks,
        account = account,
        playback = playback,
        loading = content.loading,
        status = content.status,
        onRefresh = onRefresh,
        onRetry = onRefresh.takeIf { content.canRetry },
        onSignIn = onSignIn,
        roaming = roaming,
    ) { shuffle, trackId, artwork ->
        val action = if (roaming) PlaybackAction.PlayRoaming(content.tracks, trackId, artwork)
        else PlaybackAction.PlayNeteasePlaylist(content.tracks, shuffle, trackId, artwork)
        playback.perform(action)
    }
}
