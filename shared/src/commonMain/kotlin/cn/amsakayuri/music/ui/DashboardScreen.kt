package cn.amsakayuri.music.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.amsakayuri.music.account.NeteaseSongs
import org.jetbrains.compose.resources.painterResource
import yurilyric.shared.generated.resources.Res
import yurilyric.shared.generated.resources.lucide_chevron_right
import yurilyric.shared.generated.resources.lucide_list_music

@Composable
internal fun DashboardScreen(
    state: DashboardState,
    onOpenHistory: () -> Unit,
    onOpenNowPlaying: (() -> Unit)? = null,
    songs: NeteaseSongs? = null,
    onPlayTrack: ((DashboardTrack) -> Unit)? = null,
    durationStatistics: ListeningDurationStatistics? = null,
    genreDurations: List<ListeningGenreDuration> = emptyList(),
    discovery: @Composable () -> Unit = {},
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth < 640.dp
        val pageInset = if (compact) 16.dp else 32.dp
        val recentColumns = when {
            maxWidth >= 920.dp -> 3
            maxWidth >= 560.dp -> 2
            else -> 1
        }
        Box(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier.widthIn(max = 1160.dp).fillMaxWidth().padding(pageInset),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                NowPlayingBanner(state.currentTrack, compact, onOpenNowPlaying)
                discovery()
                ListeningStatistics(durationStatistics, genreDurations)
                RecentTracks(state.recentTracks, recentColumns, onOpenHistory, songs, onPlayTrack)
            }
        }
    }
}

@Composable
private fun NowPlayingBanner(track: DashboardTrack?, compact: Boolean, open: (() -> Unit)?) {
    val colors = MaterialTheme.colorScheme
    val padding = if (compact) 18.dp else 32.dp
    val coverSize = if (compact) 76.dp else 152.dp
    val titleStyle = if (compact) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.displaySmall

    Surface(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).then(
            if (track != null && open != null) Modifier.pointerHoverIcon(PointerIcon.Hand)
                .clickable(onClickLabel = "打开沉浸播放", onClick = open) else Modifier,
        ),
        shape = RoundedCornerShape(16.dp),
        color = colors.surface,
        contentColor = colors.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(padding),
            horizontalArrangement = Arrangement.spacedBy(padding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (track != null) Box(Modifier.size(5.dp).background(colors.tertiary, CircleShape))
                    Text("正在播放", style = MaterialTheme.typography.labelLarge, color = colors.primary)
                }
                Text(
                    text = track?.title ?: "暂无播放",
                    style = titleStyle,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (track != null) {
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            TrackArtwork(
                artwork = track?.artwork,
                modifier = Modifier.size(coverSize),
                cornerRadius = 12.dp,
            )
        }
    }
}

@Composable
private fun ListeningStatistics(statistics: ListeningDurationStatistics?, genreDurations: List<ListeningGenreDuration>) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 448.dp) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ListeningDurationChart(statistics, Modifier.weight(1f))
                ListeningGenreChart(genreDurations, Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ListeningDurationChart(statistics, Modifier.fillMaxWidth())
                ListeningGenreChart(genreDurations, Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun RecentTracks(
    tracks: List<DashboardTrack>,
    columns: Int,
    onOpenHistory: () -> Unit,
    songs: NeteaseSongs?,
    onPlayTrack: ((DashboardTrack) -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "最近听过",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            TextButton(onClick = onOpenHistory) {
                Text("全部记录")
                Spacer(Modifier.width(4.dp))
                Icon(painterResource(Res.drawable.lucide_chevron_right), null, Modifier.size(14.dp))
            }
        }
        if (tracks.isEmpty()) {
            Text(
                text = "暂无最近播放记录",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp, bottom = 12.dp),
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                tracks.take(6).chunked(columns).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        row.forEach { track -> RecentTrack(track, songs, Modifier.weight(1f), onPlayTrack) }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentTrack(
    track: DashboardTrack,
    songs: NeteaseSongs?,
    modifier: Modifier,
    onPlayTrack: ((DashboardTrack) -> Unit)?,
) {
    Row(
        modifier = modifier.clip(RoundedCornerShape(8.dp)).playRecentTrack(track, onPlayTrack),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TrackArtwork(track, songs, Modifier.size(44.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

internal fun Modifier.playRecentTrack(track: DashboardTrack, onPlayTrack: ((DashboardTrack) -> Unit)?): Modifier {
    if (onPlayTrack == null || (track.neteaseId ?: 0L) <= 0L) return this
    return pointerHoverIcon(PointerIcon.Hand).clickable(
        role = Role.Button,
        onClickLabel = "播放 ${track.title}",
    ) { onPlayTrack(track) }
}

@Composable
internal fun TrackArtwork(
    track: DashboardTrack,
    songs: NeteaseSongs?,
    modifier: Modifier,
    cornerRadius: Dp = 8.dp,
) {
    val url = track.coverUrl
    val artwork = if (track.artwork != null || songs == null || url.isNullOrBlank()) {
        track.artwork
    } else {
        key(url, songs) {
            produceState<ImageBitmap?>(null) { value = songs.loadTrackCover(url) }.value
        }
    }
    TrackArtwork(artwork, modifier, cornerRadius)
}

@Composable
internal fun TrackArtwork(
    artwork: ImageBitmap?,
    modifier: Modifier,
    cornerRadius: Dp,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier.clip(RoundedCornerShape(cornerRadius)).background(colors.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        if (artwork != null) {
            Image(
                bitmap = artwork,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Icon(
                painter = painterResource(Res.drawable.lucide_list_music),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(0.42f),
                tint = colors.onPrimaryContainer,
            )
        }
    }
}
