package cn.amsakayuri.music.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.amsakayuri.music.account.NeteasePlaylistState
import cn.amsakayuri.music.account.NeteasePlaylists
import cn.amsakayuri.music.account.NeteasePlaylist

@Composable
internal fun NeteasePlaylistsScreen(
    signedIn: Boolean,
    state: NeteasePlaylistState,
    account: NeteasePlaylists?,
    onSignIn: (() -> Unit)?,
    onRefresh: () -> Unit,
    onOpenPlaylist: (Long) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = if (maxWidth < 520.dp) 148.dp else 188.dp),
            modifier = Modifier.widthIn(max = 1160.dp).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalArrangement = Arrangement.spacedBy(26.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("全部歌单", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                        if (signedIn) {
                            TextButton(onClick = onRefresh, enabled = !state.syncing) { Text("刷新") }
                        }
                    }
                    Text(
                        text = when {
                            !signedIn -> "登录网易云音乐后自动同步歌单"
                            state.syncing -> "正在同步网易云歌单…"
                            state.syncFailed -> "歌单同步失败，请重试"
                            state.items.isEmpty() -> "暂无网易云歌单"
                            else -> "网易云音乐 · ${state.items.size} 个歌单"
                        },
                        modifier = Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                    if (!signedIn && onSignIn != null) {
                        TextButton(onClick = onSignIn) { Text("登录网易云音乐") }
                    }
                }
            }
            if (signedIn) {
                items(state.items, key = { it.id }) { playlist ->
                    PlaylistCard(playlist, account) {
                        onOpenPlaylist(playlist.id)
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaylistCard(
    playlist: NeteasePlaylist,
    account: NeteasePlaylists?,
    onClick: () -> Unit,
) {
    val cover by produceState<ImageBitmap?>(null, account, playlist.coverUrl) {
        value = null
        val url = playlist.coverUrl
        if (url != null) value = account?.loadPlaylistCover(url)
    }
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val focused by interactions.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (hovered) 1.025f else 1f, tween(180), label = "Playlist cover hover")
    val coverShape = RoundedCornerShape(12.dp)
    val focusOutline = if (focused) {
        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, coverShape)
    } else Modifier
    Column(
        modifier = Modifier.fillMaxWidth().pointerHoverIcon(PointerIcon.Hand).clickable(
            interactionSource = interactions,
            indication = null,
            role = Role.Button,
            onClickLabel = "打开歌单",
            onClick = onClick,
        ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).graphicsLayer {
            scaleX = scale
            scaleY = scale
        }) {
            TrackArtwork(cover, Modifier.fillMaxSize(), cornerRadius = 12.dp)
            Box(Modifier.matchParentSize().then(focusOutline))
        }
        Text(
            text = playlist.name,
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            minLines = 2,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
