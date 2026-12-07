package cn.amsakayuri.music.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.amsakayuri.music.AppPage
import cn.amsakayuri.music.account.NeteasePlaylist
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import yurilyric.shared.generated.resources.Res
import yurilyric.shared.generated.resources.lucide_chevron_right
import yurilyric.shared.generated.resources.lucide_clock
import yurilyric.shared.generated.resources.lucide_house
import yurilyric.shared.generated.resources.lucide_list_music
import yurilyric.shared.generated.resources.lucide_search

private data class SidebarDestination(
    val page: AppPage,
    val label: String,
    val icon: DrawableResource,
)

private val SidebarDestinations = listOf(
    SidebarDestination(AppPage.Dashboard, "主页", Res.drawable.lucide_house),
    SidebarDestination(AppPage.Search, "搜索", Res.drawable.lucide_search),
    SidebarDestination(AppPage.Playlists, "歌单", Res.drawable.lucide_list_music),
    SidebarDestination(AppPage.LocalPlaylists, "本地歌单", Res.drawable.lucide_list_music),
    SidebarDestination(AppPage.RecentlyPlayed, "最近播放", Res.drawable.lucide_clock),
)

@Composable
internal fun NavigationSidebar(
    currentPage: AppPage,
    onOpenPage: (AppPage) -> Unit,
    playlists: List<NeteasePlaylist>,
    selectedPlaylistId: Long?,
    onOpenPlaylist: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var playlistsExpanded by remember { mutableStateOf(currentPage == AppPage.Playlists) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (playlistsExpanded) 90f else 0f,
        animationSpec = tween(180),
        label = "Playlist chevron",
    )
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SidebarDestinations.forEach { destination ->
            val isPlaylistGroup = destination.page == AppPage.Playlists
            SidebarItem(
                label = destination.label,
                selected = currentPage == destination.page && !(isPlaylistGroup && playlistsExpanded),
                onClick = {
                    if (isPlaylistGroup) {
                        playlistsExpanded = !playlistsExpanded
                    } else {
                        onOpenPage(destination.page)
                    }
                },
                restingColor = colors.surfaceContainerLow,
                modifier = Modifier.height(50.dp).semantics {
                    if (isPlaylistGroup) {
                        stateDescription = if (playlistsExpanded) "已展开" else "已收起"
                    }
                },
                icon = destination.icon,
                badge = if (isPlaylistGroup) {
                    {
                        Icon(
                            painter = painterResource(Res.drawable.lucide_chevron_right),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = chevronRotation },
                        )
                    }
                } else {
                    null
                },
            )

            if (isPlaylistGroup) {
                AnimatedVisibility(
                    visible = playlistsExpanded,
                    enter = expandVertically(tween(180), expandFrom = Alignment.Top),
                    exit = shrinkVertically(tween(180), shrinkTowards = Alignment.Top),
                ) {
                    Column(
                        Modifier.padding(start = 24.dp).fillMaxWidth()
                            .background(colors.surfaceContainer, RoundedCornerShape(10.dp)).padding(3.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        SidebarItem(
                            label = "全部歌单",
                            selected = currentPage == AppPage.Playlists && selectedPlaylistId == null,
                            onClick = { onOpenPage(AppPage.Playlists) },
                            restingColor = colors.surfaceContainer,
                            modifier = Modifier.height(40.dp),
                        )
                        playlists.forEach { playlist ->
                            key(playlist.id) {
                                SidebarItem(
                                    label = playlist.name,
                                    selected = selectedPlaylistId == playlist.id,
                                    onClick = { onOpenPlaylist(playlist.id) },
                                    restingColor = colors.surfaceContainer,
                                    modifier = Modifier.height(40.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SidebarItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    restingColor: Color,
    modifier: Modifier = Modifier,
    icon: DrawableResource? = null,
    badge: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = tween(if (pressed) 80 else 140),
        label = "Sidebar button press",
    )
    val selection by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(160),
        label = "Sidebar selection",
    )
    val containerColor = lerp(restingColor, colors.primaryContainer, selection)
    val iconColor = lerp(colors.onSurfaceVariant, colors.onPrimaryContainer, selection)
    val textColor = lerp(colors.onSurface, colors.onPrimaryContainer, selection)

    NavigationDrawerItem(
        selected = selected,
        onClick = onClick,
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        shape = RoundedCornerShape(8.dp),
        colors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = containerColor,
            unselectedContainerColor = containerColor,
            selectedIconColor = iconColor,
            unselectedIconColor = iconColor,
            selectedTextColor = textColor,
            unselectedTextColor = textColor,
        ),
        interactionSource = interactions,
        icon = if (icon == null) null else {
            {
                Icon(
                    painter = painterResource(icon),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
            }
        },
        badge = badge,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontSize = if (icon == null) 14.sp else 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}
