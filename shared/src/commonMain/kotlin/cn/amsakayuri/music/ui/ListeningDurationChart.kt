package cn.amsakayuri.music.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private enum class ListeningPeriod(val label: String, val currentLabel: String, val previousLabel: String) {
    Day("日", "今天", "昨天"),
    Week("周", "本周", "上周"),
    Month("月", "本月", "上月"),
}

@Composable
internal fun ListeningDurationChart(statistics: ListeningDurationStatistics?, modifier: Modifier = Modifier) {
    var period by rememberSaveable { mutableStateOf(ListeningPeriod.Day) }
    val data = statistics ?: ListeningDurationStatistics()
    val durations = when (period) {
        ListeningPeriod.Day -> listOf(data.day)
        ListeningPeriod.Week -> data.week
        ListeningPeriod.Month -> data.month
    }
    val colors = MaterialTheme.colorScheme
    val comparisonColor = colors.secondaryContainer
    val title: @Composable () -> Unit = {
        Text("听歌时长统计", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
    val controls: @Composable () -> Unit = {
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            ListeningPeriod.entries.forEach { candidate ->
                val selected = period == candidate
                val shape = RoundedCornerShape(6.dp)
                Text(
                    candidate.label,
                    Modifier.clip(shape)
                        .background(if (selected) colors.primaryContainer else colors.surfaceContainerLow)
                        .selectable(selected, role = Role.RadioButton, onClick = { period = candidate })
                        .padding(horizontal = 7.dp, vertical = 5.dp),
                    color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
    Surface(modifier.height(232.dp), shape = RoundedCornerShape(16.dp), color = colors.surface) {
        BoxWithConstraints(Modifier.padding(12.dp)) {
            val compact = maxWidth < 206.dp
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (compact) {
                    title()
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { controls() }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        title()
                        controls()
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    DurationLegend(period.currentLabel, durations.sumOf { it.currentMs }, colors.primary)
                    DurationLegend(period.previousLabel, durations.sumOf { it.previousMs }, comparisonColor)
                }
                if (durations.none { it.currentMs > 0 || it.previousMs > 0 }) {
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text("暂无听歌时长记录", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                } else {
                    DurationPlot(period, durations, compact, Modifier.fillMaxWidth().weight(1f))
                }
            }
        }
    }
}

private data class DurationBar(val bucket: Int, val current: Boolean, val durationMs: Long, val bounds: Rect)

@Composable
private fun DurationPlot(
    period: ListeningPeriod,
    durations: List<ListeningDurationComparison>,
    compact: Boolean,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    var plotSize by remember { mutableStateOf(IntSize.Zero) }
    val baseline = with(density) { (plotSize.height - 20.dp.toPx()).coerceAtLeast(0f) }
    val step = plotSize.width.toFloat() / durations.size
    val bars = remember(period, durations, density, baseline, step) {
        val peak = durations.maxOf { maxOf(it.currentMs, it.previousMs) }
        val gap = with(density) { (if (period == ListeningPeriod.Month) 1.dp else 4.dp).toPx() }
        val width = (step - gap).coerceIn(0f, with(density) { 52.dp.toPx() })
        val currentWidth = width * if (period == ListeningPeriod.Month) .76f else .64f
        buildList {
            durations.forEachIndexed { index, pair ->
                val center = (index + .5f) * step
                fun addBar(durationMs: Long, barWidth: Float, current: Boolean) {
                    if (durationMs <= 0 || barWidth <= 0 || baseline <= 0) return
                    val height = (durationMs.toDouble() / peak * baseline).toFloat()
                    val bounds = Rect(center - barWidth / 2, baseline - height, center + barWidth / 2, baseline)
                    add(DurationBar(index, current, durationMs, bounds))
                }
                addBar(pair.previousMs, width, current = false)
                addBar(pair.currentMs, currentWidth, current = true)
            }
        }
    }
    // Test front bars first, leaving the visible edges and tops of comparison bars selectable.
    val hitOrder = remember(bars) { bars.asReversed() }
    var hovered by remember(period, bars) { mutableStateOf<DurationBar?>(null) }
    val measurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = colors.onSurfaceVariant)
    val description = remember(period, durations) {
        durations.mapIndexed { index, pair ->
            "${bucketLabel(period, index)}，${period.currentLabel} ${chartDuration(pair.currentMs)}，" +
                "${period.previousLabel} ${chartDuration(pair.previousMs)}"
        }.joinToString("。")
    }
    Box(modifier.onSizeChanged { plotSize = it }.pointerInput(period, bars) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                when (event.type) {
                    PointerEventType.Enter, PointerEventType.Move -> {
                        val position = event.changes.first().position
                        hovered = hitOrder.firstOrNull { it.bounds.contains(position) }
                    }
                    PointerEventType.Exit -> hovered = null
                }
            }
        }
    }) {
        Canvas(Modifier.matchParentSize().semantics { contentDescription = description }) {
            val highlighted = hovered
            drawLine(colors.outlineVariant, Offset(0f, baseline), Offset(size.width, baseline), 1.dp.toPx())
            for (bar in bars) {
                val base = if (bar.current) colors.primary else colors.secondaryContainer
                val color = when {
                    highlighted == null -> base
                    bar == highlighted -> lerp(base, if (bar.current) colors.onSurface else colors.primary, .24f)
                    else -> lerp(base, colors.surface, .30f)
                }
                val bounds = bar.bounds
                drawRoundRect(color, bounds.topLeft, Size(bounds.width, bounds.height),
                    CornerRadius(minOf(bounds.width / 3, 4.dp.toPx())))
            }
            val labelStride = if (compact) 10 else 5
            for (index in durations.indices) {
                val day = index + 1
                if (period == ListeningPeriod.Month && day != 1 && index != durations.lastIndex &&
                    (day % labelStride != 0 || durations.size - day < 4)) continue
                val label = measurer.measure(bucketLabel(period, index), labelStyle)
                val x = ((index + .5f) * step - label.size.width / 2f)
                    .coerceIn(0f, (size.width - label.size.width).coerceAtLeast(0f))
                drawText(label, topLeft = Offset(x, baseline + 4.dp.toPx()))
            }
        }
        hovered?.let { bar ->
            val series = if (bar.current) period.currentLabel else period.previousLabel
            val label = when (period) {
                ListeningPeriod.Day -> series
                ListeningPeriod.Week -> "$series${bucketLabel(period, bar.bucket)}"
                ListeningPeriod.Month -> "$series ${bar.bucket + 1} 日"
            }
            Surface(
                Modifier.layout { measurable, constraints ->
                    val tooltip = measurable.measure(constraints)
                    val x = (bar.bounds.center.x - tooltip.width / 2f).roundToInt()
                        .coerceIn(0, (plotSize.width - tooltip.width).coerceAtLeast(0))
                    val y = (bar.bounds.top.roundToInt() - tooltip.height - 5.dp.roundToPx()).coerceAtLeast(0)
                    layout(tooltip.width, tooltip.height) { tooltip.place(x, y) }
                },
                shape = RoundedCornerShape(6.dp),
                color = colors.inverseSurface,
                contentColor = colors.inverseOnSurface,
            ) {
                Text(
                    "$label · ${chartDuration(bar.durationMs, includeSeconds = true)}",
                    Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                )
            }
        }
    }
}

@Composable
private fun DurationLegend(label: String, duration: Long, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).background(color, CircleShape))
        Text("$label ${chartDuration(duration)}", style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun bucketLabel(period: ListeningPeriod, index: Int): String = when (period) {
    ListeningPeriod.Day -> "今日 / 昨日"
    ListeningPeriod.Week -> "一二三四五六日"[index].toString()
    ListeningPeriod.Month -> (index + 1).toString()
}

internal fun chartDuration(milliseconds: Long, includeSeconds: Boolean = false): String {
    if (milliseconds == 0L) return "0 分"
    if (milliseconds < 60_000) return "${(milliseconds / 1_000).coerceAtLeast(1)} 秒"
    val minutes = milliseconds / 60_000
    val duration = if (minutes < 60) "$minutes 分" else "${minutes / 60} 小时 ${minutes % 60} 分"
    val seconds = (milliseconds / 1_000) % 60
    return if (includeSeconds && seconds > 0) "$duration $seconds 秒" else duration
}
