package cn.amsakayuri.music.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import yurilyric.shared.generated.resources.lucide_play

@Composable
internal fun DashboardScreen(
    state: DashboardState,
    playbackLabel: String,
    onOpenHistory: () -> Unit,
    onOpenNowPlaying: (() -> Unit)? = null,
    songs: NeteaseSongs? = null,
    onPlayTrack: ((DashboardTrack) -> Unit)? = null,
    durationStatistics: ListeningDurationStatistics? = null,
    genreDurations: List<ListeningGenreDuration> = emptyList(),
    discovery: (@Composable () -> Unit)? = null,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val compact = maxWidth < 800.dp || maxHeight < 540.dp
        val pageInset = if (compact) 20.dp else 32.dp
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
                verticalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 24.dp),
            ) {
                if (discovery != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        DiscoveryHeading(state.currentTrack, playbackLabel, onOpenNowPlaying)
                        discovery()
                    }
                }
                RecentTracks(state.recentTracks, recentColumns, onOpenHistory, songs, onPlayTrack)
                ListeningStatistics(durationStatistics, genreDurations)
            }
        }
    }
}

internal data class DashboardPlayback(val track: DashboardTrack?, val label: String)

internal fun PlaybackState.dashboardPlayback() = DashboardPlayback(
    currentTrack,
    when {
        error != null -> "播放失败"
        loading -> "正在加载"
        playing -> "正在播放"
        else -> "已暂停"
    },
)

@Composable
private fun DiscoveryHeading(track: DashboardTrack?, label: String, open: (() -> Unit)?) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("为你推荐", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        if (track != null) {
            Spacer(Modifier.width(16.dp))
            Row(
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).then(
                    if (open != null) Modifier.pointerHoverIcon(PointerIcon.Hand)
                        .clickable(onClickLabel = "打开沉浸播放", onClick = open) else Modifier,
                ).padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = colors.primary)
                Text(track.title, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (open != null) Icon(painterResource(Res.drawable.lucide_chevron_right), null,
                    Modifier.size(14.dp), tint = colors.onSurfaceVariant)
            }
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
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val focused by interaction.collectIsFocusedAsState()
    Row(
        modifier = modifier.clip(RoundedCornerShape(8.dp)).playRecentTrack(track, onPlayTrack, interaction),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            TrackArtwork(track, songs, Modifier.fillMaxSize())
            if (hovered || focused) {
                Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = .55f), RoundedCornerShape(8.dp)))
                Icon(painterResource(Res.drawable.lucide_play), null, Modifier.size(20.dp), tint = Color.White)
            }
        }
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

internal fun Modifier.playRecentTrack(
    track: DashboardTrack,
    onPlayTrack: ((DashboardTrack) -> Unit)?,
    interactionSource: MutableInteractionSource? = null,
): Modifier {
    if (onPlayTrack == null || (track.neteaseId ?: 0L) <= 0L) return this
    return pointerHoverIcon(PointerIcon.Hand).clickable(
        interactionSource = interactionSource,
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
