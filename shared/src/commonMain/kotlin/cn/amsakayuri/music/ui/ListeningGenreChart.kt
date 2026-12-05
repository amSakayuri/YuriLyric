package cn.amsakayuri.music.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private data class GenreSlice(val label: String, val listenedMs: Long, val color: Color)

@Composable
internal fun ListeningGenreChart(durations: List<ListeningGenreDuration>, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val accents = LocalGenreAccents.current
    val palette = remember(colors.primary, colors.tertiary, accents) { listOf(colors.primary, colors.tertiary) + accents }
    val slices = remember(durations, palette, colors.secondary, colors.outline) {
        val known = durations.filter { it.genre != null && it.listenedMs > 0 }
            .sortedWith(compareByDescending<ListeningGenreDuration> { it.listenedMs }.thenBy { it.genre })
        buildList {
            known.take(palette.size).forEachIndexed { index, duration ->
                add(GenreSlice(checkNotNull(duration.genre), duration.listenedMs, palette[index]))
            }
            val other = known.drop(palette.size).sumOf { it.listenedMs }
            if (other > 0) add(GenreSlice("其他曲风", other, colors.secondary))
            val unknown = durations.filter { it.genre == null }.sumOf { it.listenedMs }
            if (unknown > 0) add(GenreSlice("未分类", unknown, colors.outline))
        }
    }
    val total = slices.sumOf { it.listenedMs }
    Surface(modifier.height(232.dp), shape = RoundedCornerShape(16.dp), color = colors.surface) {
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("听歌种类时长统计", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (slices.isEmpty()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Text("暂无曲风时长记录", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            } else {
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    val wide = maxWidth >= 328.dp
                    val diameter = if (wide) 132.dp else 96.dp
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(diameter), contentAlignment = Alignment.Center) {
                            Canvas(Modifier.fillMaxSize()) {
                                val stroke = (if (wide) 16.dp else 12.dp).toPx()
                                val origin = Offset(stroke / 2, stroke / 2)
                                val arcSize = Size(size.width - stroke, size.height - stroke)
                                var start = -90f
                                for (slice in slices) {
                                    val sweep = (slice.listenedMs.toDouble() / total * 360).toFloat()
                                    val gap = if (slices.size == 1) 0f else minOf(2f, sweep * .25f)
                                    drawArc(slice.color, start + gap / 2, sweep - gap, useCenter = false,
                                        topLeft = origin, size = arcSize, style = Stroke(stroke))
                                    start += sweep
                                }
                            }
                            Column(Modifier.padding(horizontal = if (wide) 21.dp else 15.dp),
                                horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(chartDuration(total), textAlign = TextAlign.Center, maxLines = 2,
                                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                Text("累计听歌", maxLines = 1, style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant)
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            for (slice in slices) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(7.dp).background(slice.color, CircleShape))
                                    Text(slice.label, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                                        style = MaterialTheme.typography.labelMedium)
                                    val duration = chartDuration(slice.listenedMs, includeSeconds = wide)
                                    val detail = if (wide) "$duration · ${genreShare(slice.listenedMs, total)}" else duration
                                    Text(detail, maxLines = 1, style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun genreShare(duration: Long, total: Long): String {
    val tenths = (duration.toDouble() / total * 1_000).roundToInt()
    return when {
        tenths == 0 -> "<0.1%"
        tenths % 10 == 0 -> "${tenths / 10}%"
        else -> "${tenths / 10}.${tenths % 10}%"
    }
}
