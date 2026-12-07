package cn.amsakayuri.music.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.StateFlow
import org.jetbrains.compose.resources.painterResource
import yurilyric.shared.generated.resources.Res
import yurilyric.shared.generated.resources.lucide_folder_open
import yurilyric.shared.generated.resources.lucide_play
import yurilyric.shared.generated.resources.lucide_refresh_cw

data class LocalMusicTrack(val path: String, val title: String, val relativePath: String)

data class LocalMusicState(
    val directory: String? = null,
    val tracks: List<LocalMusicTrack> = emptyList(),
    val scanning: Boolean = false,
    val error: String? = null,
)

interface LocalMusicLibrary {
    val state: StateFlow<LocalMusicState>
    fun refresh()
    fun selectDirectory(directory: String)
}

@Composable
internal fun LocalMusicScreen(
    library: LocalMusicLibrary,
    chooseDirectory: (String?) -> String?,
    onPlay: (PlaybackAction.PlayLocalPlaylist) -> Unit,
) {
    val state by library.state.collectAsState()
    LaunchedEffect(library) { library.refresh() }
    BoxWithConstraints(Modifier.fillMaxSize().padding(20.dp)) {
        val compact = maxWidth < 410.dp
        val actions: @Composable () -> Unit = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PlaybackIconButton(Res.drawable.lucide_refresh_cw, "刷新本地音乐", library::refresh,
                    enabled = state.directory != null && !state.scanning)
                FilledTonalButton(onClick = { chooseDirectory(state.directory)?.let(library::selectDirectory) }) {
                    Icon(painterResource(Res.drawable.lucide_folder_open), null, Modifier.size(16.dp))
                    Text("选择目录", Modifier.padding(start = 6.dp))
                }
                Button(
                    onClick = { onPlay(PlaybackAction.PlayLocalPlaylist(state.tracks)) },
                    enabled = state.tracks.isNotEmpty() && !state.scanning,
                ) {
                    Icon(painterResource(Res.drawable.lucide_play), null, Modifier.size(16.dp))
                    Text("播放全部", Modifier.padding(start = 6.dp))
                }
            }
        }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (compact) {
                Text("本地音乐", style = MaterialTheme.typography.headlineSmall)
                actions()
            } else {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("本地音乐", style = MaterialTheme.typography.headlineSmall)
                    actions()
                }
            }
            when {
                state.scanning -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).size(24.dp))
                state.error != null -> Text(state.error.orEmpty(), Modifier.align(Alignment.CenterHorizontally),
                    color = MaterialTheme.colorScheme.error)
                state.tracks.isEmpty() -> Text("没有找到本地音乐", Modifier.align(Alignment.CenterHorizontally),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                else -> LazyColumn(Modifier.fillMaxWidth().weight(1f)) {
                    itemsIndexed(state.tracks, key = { _, track -> track.path }) { index, track ->
                        Row(
                            Modifier.fillMaxWidth().clickable(role = Role.Button, onClickLabel = "播放") {
                                onPlay(PlaybackAction.PlayLocalPlaylist(state.tracks, index))
                            }.padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(painterResource(Res.drawable.lucide_play), null, Modifier.size(16.dp))
                            Column {
                                Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(track.relativePath, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
