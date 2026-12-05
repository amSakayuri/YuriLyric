package cn.amsakayuri.music.ui.nowplaying

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.amsakayuri.music.account.NeteaseSongs
import cn.amsakayuri.music.ui.DashboardTrack
import cn.amsakayuri.music.ui.PlaybackAction
import cn.amsakayuri.music.ui.PlaybackIconButton
import cn.amsakayuri.music.ui.TrackArtwork
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.painterResource
import yurilyric.shared.generated.resources.Res
import yurilyric.shared.generated.resources.lucide_grip_vertical
import yurilyric.shared.generated.resources.lucide_more_horizontal

@Composable
internal fun NowPlayingQueue(
    queue: List<DashboardTrack>,
    songs: NeteaseSongs?,
    currentIndex: Int,
    nextTrackId: Long?,
    onAction: (PlaybackAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val state = rememberLazyListState()
    var draggedId by remember { mutableStateOf<Long?>(null) }
    var lineY by remember { mutableFloatStateOf(0f) }
    val edge = with(LocalDensity.current) { 42.dp.toPx() }
    val handleWidth = with(LocalDensity.current) { 39.dp.toPx() }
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
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("播放队列", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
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
                    try {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (draggedId == id) {
                                    change.consume()
                                    val target = targetIndex()?.let { latestQueue.getOrNull(it)?.neteaseId }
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
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            itemsIndexed(queue, key = { index, track -> track.neteaseId ?: "queue-$index" }) { index, track ->
                val id = track.neteaseId
                val isCurrent = index == currentIndex
                val highlighted = draggedId != null && (draggedId == id || targetIndex() == index)
                val shape = RoundedCornerShape(10.dp)
                Row(
                    Modifier.fillMaxWidth().height(61.dp).clip(shape)
                        .background(when {
                            highlighted -> MaterialTheme.colorScheme.primary.copy(alpha = .24f)
                            isCurrent -> MaterialTheme.colorScheme.onSurface.copy(alpha = .10f)
                            else -> Color.Transparent
                        })
                        .clickable(onClickLabel = "播放这首歌") { onAction(PlaybackAction.PlayQueueItem(index)) }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (id != null) {
                        Box(
                            Modifier.size(28.dp, 46.dp).semantics { contentDescription = "拖动排序" },
                            contentAlignment = Alignment.Center,
                        ) { Icon(painterResource(Res.drawable.lucide_grip_vertical), null, Modifier.size(16.dp)) }
                    }
                    TrackArtwork(track, songs, Modifier.size(38.dp), cornerRadius = 7.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium)
                        val subtitle = when {
                            isCurrent -> "当前曲目 · " + track.artist
                            id != null && id == nextTrackId -> "下一首 · " + track.artist
                            else -> track.artist
                        }
                        Text(subtitle, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                    if (id != null) {
                        QueueTrackMenu(id, isCurrent, queue.getOrNull(index - 1)?.neteaseId,
                            queue.getOrNull(index + 1)?.neteaseId, onAction)
                    }
                }
            }
        }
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
