package cn.amsakayuri.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cn.amsakayuri.music.account.NeteaseAccount
import org.jetbrains.compose.resources.painterResource
import yurilyric.shared.generated.resources.Res
import yurilyric.shared.generated.resources.lucide_chevron_right

@Composable
internal fun DashboardDiscovery(
    account: NeteaseAccount,
    signedIn: Boolean,
    daily: DiscoveryTracks,
    roaming: DiscoveryTracks,
    onOpen: (DiscoveryPlaylist) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val coverSize = (maxWidth * .15f).coerceIn(80.dp, 164.dp)
        if (maxWidth < 536.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DiscoveryCard(account, DiscoveryPlaylist.Daily, daily, signedIn, Modifier.fillMaxWidth(), 80.dp, onOpen)
                DiscoveryCard(account, DiscoveryPlaylist.Roaming, roaming, signedIn, Modifier.fillMaxWidth(), 80.dp, onOpen)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                DiscoveryCard(account, DiscoveryPlaylist.Daily, daily, signedIn, Modifier.weight(1f), coverSize, onOpen)
                DiscoveryCard(account, DiscoveryPlaylist.Roaming, roaming, signedIn, Modifier.weight(1f), coverSize, onOpen)
            }
        }
    }
}

@Composable
private fun DiscoveryCard(
    account: NeteaseAccount,
    playlist: DiscoveryPlaylist,
    tracks: DiscoveryTracks,
    signedIn: Boolean,
    modifier: Modifier,
    coverSize: Dp,
    onOpen: (DiscoveryPlaylist) -> Unit,
) {
    val artwork = rememberPlaylistCover(account, tracks.coverUrl)
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val hovered by interaction.collectIsHoveredAsState()
    val accent = if (playlist == DiscoveryPlaylist.Daily) colors.secondaryFixed else colors.primaryFixed
    val tint = lerp(colors.surface, accent, if (hovered) .32f else .14f)
    Row(
        modifier.clip(shape)
            .background(Brush.linearGradient(listOf(colors.surface, tint)))
            .border(if (focused) 2.dp else 1.dp, if (focused) colors.primary else colors.outlineVariant.copy(alpha = .5f), shape)
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(
                interactionSource = interaction,
                role = Role.Button,
                onClickLabel = if (signedIn) "打开${playlist.title}" else "登录网易云音乐",
                onClick = { onOpen(playlist) },
            ).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (coverSize >= 104.dp) 20.dp else 12.dp),
    ) {
        TrackArtwork(artwork, Modifier.size(coverSize), cornerRadius = 8.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(playlist.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Medium)
            val description = when {
                !signedIn -> "登录后查看"
                playlist == DiscoveryPlaylist.Roaming -> "私人 FM"
                tracks.tracks.isNotEmpty() -> "今日精选 ${tracks.tracks.size} 首"
                else -> "每天更新"
            }
            Text(description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        Icon(painterResource(Res.drawable.lucide_chevron_right), null, Modifier.size(16.dp),
            tint = if (hovered || focused) colors.primary else colors.onSurfaceVariant)
    }
}
