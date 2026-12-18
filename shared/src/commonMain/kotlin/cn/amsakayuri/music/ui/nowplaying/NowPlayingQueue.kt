package cn.amsakayuri.music.ui.nowplaying

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.amsakayuri.music.account.NeteaseSongs
import cn.amsakayuri.music.ui.DashboardTrack
import cn.amsakayuri.music.ui.PlaybackAction
import cn.amsakayuri.music.ui.PlaybackIconButton
import cn.amsakayuri.music.ui.PlaybackTooltip
import cn.amsakayuri.music.ui.PlayingBars
import cn.amsakayuri.music.ui.TrackArtwork
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.painterResource
import yurilyric.shared.generated.resources.Res
import yurilyric.shared.generated.resources.lucide_grip_vertical
import yurilyric.shared.generated.resources.lucide_minus
import yurilyric.shared.generated.resources.lucide_more_horizontal
import yurilyric.shared.generated.resources.lucide_skip_forward
import yurilyric.shared.generated.resources.lucide_x

@Composable
internal fun NowPlayingQueue(
    queue: List<DashboardTrack>,
    songs: NeteaseSongs?,
    currentIndex: Int,
    nextTrackId: Long?,
    playing: Boolean,
    onClose: () -> Unit,
    onAction: (PlaybackAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (currentIndex - 2).coerceAtLeast(0))
    val colors = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val summary = remember(queue) { queueSummary(queue) }
    val current = queue.getOrNull(currentIndex)
    val rowHeight = with(LocalDensity.current) { 60.dp.roundToPx() }
    fun centerOffset() = -((state.layoutInfo.viewportEndOffset - rowHeight) / 2).coerceAtLeast(0)
    LaunchedEffect(current?.queueId) {
        if (current == null) return@LaunchedEffect
        snapshotFlow { state.layoutInfo.viewportEndOffset }.first { it > 0 }
        val visible = state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == currentIndex }
        if (visible == null || visible.offset < 0 || visible.offset + visible.size > state.layoutInfo.viewportEndOffset) {
            state.scrollToItem(currentIndex, centerOffset())
        }
    }
    var draggedId by remember { mutableStateOf<Long?>(null) }
    var lineY by remember { mutableFloatStateOf(0f) }
    val edge = with(LocalDensity.current) { 42.dp.toPx() }
    val handleWidth = with(LocalDensity.current) { 30.dp.toPx() }
    val latestAction by rememberUpdatedState(onAction)
    val latestQueue by rememberUpdatedState(queue)
    val targetIndex = fun(): Int? {
        val visible = state.layoutInfo.visibleItemsInfo
        return visible.minByOrNull { kotlin.math.abs(it.offset + it.size / 2 - lineY) }?.index
    }
    LaunchedEffect(draggedId) {
        if (draggedId == null) return@LaunchedEffect
        while (true) {
            val height = state.layoutInfo.viewportEndOffset.toFloat()
            val scroll = when {
                lineY < edge -> -edge / 4
                lineY > height - edge -> edge / 4
                else -> 0f
            }
            if (scroll != 0f) state.scrollBy(scroll)
            delay(16)
        }
    }
    Column(modifier) {
        QueueHeader(
            summary = summary,
            enabled = queue.isNotEmpty(),
            onLocate = if (current == null) null else ({
                scope.launch { state.animateScrollToItem(currentIndex, centerOffset()) }
            }),
            onClear = { onAction(PlaybackAction.ClearQueue) },
            onClose = onClose,
        )
        HorizontalDivider(Modifier.padding(bottom = 6.dp), color = colors.outlineVariant.copy(alpha = .5f))
        if (queue.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("队列中还没有歌曲") }
            return@Column
        }
        LazyColumn(
            state = state,
            modifier = Modifier.fillMaxSize().pointerInput(state, handleWidth) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (down.position.x > handleWidth) return@awaitEachGesture
                    val id = state.layoutInfo.visibleItemsInfo.firstOrNull {
                        down.position.y >= it.offset && down.position.y < it.offset + it.size
                    }?.key as? Long ?: return@awaitEachGesture
                    down.consume()
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (draggedId == id) {
                                    change.consume()
                                    val target = targetIndex()?.let { latestQueue.getOrNull(it)?.queueId }
                                    if (target != null && target != id) latestAction(PlaybackAction.MoveQueueTrack(id, target))
                                }
                                break
                            }
                            if (draggedId == id || kotlin.math.abs(change.position.y - down.position.y) > viewConfiguration.touchSlop) {
                                change.consume()
                                lineY = change.position.y.coerceIn(0f, state.layoutInfo.viewportEndOffset.toFloat())
                                draggedId = id
                            }
                        }
                    } finally {
                        draggedId = null
                    }
                }
            },
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            itemsIndexed(queue, key = { index, track -> track.queueId ?: "queue-$index" }) { index, track ->
                val id = track.queueId
                val isCurrent = index == currentIndex
                val highlighted = draggedId != null && (draggedId == id || targetIndex() == index)
                QueueRow(
                    track, songs, isCurrent, isCurrent && playing, id != null && id == nextTrackId,
                    highlighted, draggedId != null, queue.getOrNull(index - 1)?.queueId,
                    queue.getOrNull(index + 1)?.queueId, onAction,
                    onPlay = { onAction(PlaybackAction.PlayQueueItem(index)) },
                )
            }
        }
    }
}

internal fun queueSummary(queue: List<DashboardTrack>): String {
    val count = "${queue.size} 首"
    var durationMs = 0L
    var partial = false
    for (track in queue) {
        if (track.durationMs > 0) durationMs += track.durationMs else partial = true
    }
    if (durationMs == 0L) return count
    val seconds = durationMs / 1000
    val duration = when {
        seconds >= 3600 -> "${seconds / 3600} 小时 ${seconds / 60 % 60} 分"
        seconds >= 60 -> "${seconds / 60} 分 ${seconds % 60} 秒"
        else -> "$seconds 秒"
    }
    val prefix = if (partial) "已知 " else ""
    return "$count · $prefix$duration"
}

@Composable
private fun QueueHeader(
    summary: String,
    enabled: Boolean,
    onLocate: (() -> Unit)?,
    onClear: () -> Unit,
    onClose: () -> Unit,
) {
    var confirming by remember(enabled) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().height(64.dp).padding(start = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(if (confirming) "清空队列？" else "播放队列",
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(if (confirming) "将停止播放" else summary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        if (confirming) {
            TextButton(onClick = { confirming = false }) { Text("取消") }
            TextButton(onClick = { confirming = false; onClear() }) { Text("确认清空", color = colors.error) }
        } else {
            if (onLocate != null) TextButton(onClick = onLocate) { Text("定位") }
            if (enabled) TextButton(onClick = { confirming = true }) { Text("清空") }
            PlaybackIconButton(Res.drawable.lucide_x, "关闭队列", onClose)
        }
    }
}

@Composable
private fun QueueRow(
    track: DashboardTrack,
    songs: NeteaseSongs?,
    current: Boolean,
    playing: Boolean,
    next: Boolean,
    highlighted: Boolean,
    dragging: Boolean,
    above: Long?,
    below: Long?,
    action: (PlaybackAction) -> Unit,
    onPlay: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val id = track.queueId
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val focused by interactions.collectIsFocusedAsState()
    val showActions = (hovered || focused) && !dragging
    val background = when {
        highlighted -> colors.primary.copy(alpha = .22f)
        current -> colors.primary.copy(alpha = .11f)
        showActions -> colors.onSurface.copy(alpha = .06f)
        else -> Color.Transparent
    }
    Row(
        Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(10.dp)).background(background)
            .drawBehind {
                if (current) drawRoundRect(colors.primary, Offset(0f, center.y - 12.dp.toPx()),
                    Size(3.dp.toPx(), 24.dp.toPx()), CornerRadius(2.dp.toPx()))
            }
            .semantics { selected = current }
            .clickable(interactionSource = interactions, onClickLabel = "播放这首歌", onClick = onPlay)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(22.dp, 44.dp), contentAlignment = Alignment.Center) {
            if (id != null) Icon(painterResource(Res.drawable.lucide_grip_vertical), "拖动排序",
                Modifier.size(15.dp), tint = colors.onSurfaceVariant.copy(alpha = .65f))
        }
        TrackArtwork(track, songs, Modifier.size(40.dp), cornerRadius = 7.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = if (current) colors.primary else colors.onSurface,
                style = MaterialTheme.typography.bodyMedium, fontWeight = if (current) FontWeight.SemiBold else FontWeight.Medium)
            val subtitle = when {
                next -> "下一首"
                current && !playing -> "已暂停"
                else -> ""
            }
            Text(listOf(subtitle, track.artist).filter(String::isNotBlank).joinToString(" · "),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
        if (showActions && id != null) {
            if (!current) PlaybackTooltip("设为下一首") {
                PlaybackIconButton(Res.drawable.lucide_skip_forward, "设为下一首",
                    { action(PlaybackAction.PlayNext(id)) }, active = next)
            }
            PlaybackTooltip("从队列移除") {
                PlaybackIconButton(Res.drawable.lucide_minus, "从队列移除",
                    { action(PlaybackAction.RemoveQueueTrack(id)) })
            }
        } else if (playing) {
            PlayingBars()
        } else if (track.durationMs > 0) {
            val seconds = track.durationMs / 1000
            Text("${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}",
                style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        }
        if (id != null) QueueTrackMenu(id, current, above, below, action)
    }
}

@Composable
private fun QueueTrackMenu(id: Long, current: Boolean, above: Long?, below: Long?, action: (PlaybackAction) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Box {
        PlaybackIconButton(Res.drawable.lucide_more_horizontal, "队列歌曲选项", { menu = true })
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            val items = buildList {
                if (!current) add("设为下一首" to PlaybackAction.PlayNext(id))
                if (above != null) add("上移" to PlaybackAction.MoveQueueTrack(id, above))
                if (below != null) add("下移" to PlaybackAction.MoveQueueTrack(id, below))
                add("从队列移除" to PlaybackAction.RemoveQueueTrack(id))
            }
            for ((label, command) in items) {
                DropdownMenuItem(text = { Text(label) }, onClick = { menu = false; action(command) })
            }
        }
    }
}
