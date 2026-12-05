package cn.amsakayuri.music.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.amsakayuri.music.account.NeteaseSongs

@Composable
internal fun ListeningHistoryScreen(
    history: ListeningHistoryState,
    songs: NeteaseSongs?,
    onPlayTrack: ((DashboardTrack) -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = 1080.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("最近播放", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    val summary = if (history.entries.isEmpty()) "暂无听歌记录" else {
                        val plays = history.entries.sumOf { it.playCount.toLong() }
                        val duration = history.entries.sumOf { it.listenedMs }
                        "${history.entries.size} 首 · ${plays} 次 · ${listeningDuration(duration)}"
                    }
                    Text(summary, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                }
            }
            itemsIndexed(history.entries, key = { index, entry -> entry.track.neteaseId ?: "history-$index" }) { _, entry ->
                Surface(shape = RoundedCornerShape(10.dp), color = colors.surface) {
                    Row(
                        Modifier.fillMaxWidth().playRecentTrack(entry.track, onPlayTrack)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TrackArtwork(entry.track, songs, Modifier.size(44.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(entry.track.title, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val subtitle = listOf(entry.track.artist, entry.lastPlayedLabel)
                                .filter(String::isNotBlank).joinToString(" · ")
                            Text(subtitle, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("${entry.playCount} 次", style = MaterialTheme.typography.labelLarge)
                            Text(listeningDuration(entry.listenedMs), color = colors.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}

private fun listeningDuration(ms: Long): String {
    if (ms < 1000) return "不足 1 秒"
    val seconds = ms / 1000
    val hours = seconds / 3600
    val minutes = seconds / 60 % 60
    return buildString {
        if (hours > 0) append("$hours 小时 ")
        if (minutes > 0) append("$minutes 分 ")
        append("${seconds % 60} 秒")
    }
}
