package cn.amsakayuri.music.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.amsakayuri.music.account.NeteaseAccount

@Composable
internal fun DashboardDiscovery(
    account: NeteaseAccount,
    signedIn: Boolean,
    daily: DiscoveryTracks,
    roaming: DiscoveryTracks,
    onOpen: (DiscoveryPlaylist) -> Unit,
) {
    Row(Modifier.widthIn(max = 416.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        DiscoveryCard(account, DiscoveryPlaylist.Daily, daily.coverUrl, signedIn, Modifier.weight(1f), onOpen)
        DiscoveryCard(account, DiscoveryPlaylist.Roaming, roaming.coverUrl, signedIn, Modifier.weight(1f), onOpen)
    }
}

@Composable
private fun DiscoveryCard(
    account: NeteaseAccount,
    playlist: DiscoveryPlaylist,
    coverUrl: String?,
    signedIn: Boolean,
    modifier: Modifier,
    onOpen: (DiscoveryPlaylist) -> Unit,
) {
    val artwork = rememberPlaylistCover(account, coverUrl)
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Column(
        modifier.pointerHoverIcon(PointerIcon.Hand).clickable(
            interactionSource = interaction,
            role = Role.Button,
            onClickLabel = if (signedIn) "打开${playlist.title}" else "登录网易云音乐",
            onClick = { onOpen(playlist) },
        ),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
            TrackArtwork(artwork, Modifier.matchParentSize(), cornerRadius = 12.dp)
            if (focused) Box(Modifier.matchParentSize().border(2.dp, colors.primary, shape))
        }
        Text(
            playlist.title,
            Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
        )
        val description = when {
            !signedIn -> "登录后查看"
            playlist == DiscoveryPlaylist.Roaming -> "私人 FM"
            else -> null
        }
        if (description != null) {
            Text(description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}
