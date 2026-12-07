package cn.amsakayuri.music.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.amsakayuri.music.account.NeteaseAccount
import cn.amsakayuri.music.account.NeteaseArtistDetails
import cn.amsakayuri.music.account.NeteasePlaylistTrack
import cn.amsakayuri.music.account.NeteaseSearch
import cn.amsakayuri.music.account.NeteaseSearchHit
import kotlinx.coroutines.CancellationException

@Composable
internal fun NeteaseArtistDetailsScreen(
    artist: NeteaseSearchHit.Artist,
    search: NeteaseSearch,
    account: NeteaseAccount?,
    onPlay: (NeteasePlaylistTrack) -> Unit,
) {
    var attempt by remember { mutableIntStateOf(0) }
    var response by remember(search, artist.id, attempt) { mutableStateOf<Result<NeteaseArtistDetails>?>(null) }
    LaunchedEffect(search, artist.id, attempt) {
        response = try {
            Result.success(search.getArtistDetails(artist))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Result.failure(error)
        }
    }
    val details = response?.getOrNull()
    val current = details?.artist ?: artist
    val cover by produceState<ImageBitmap?>(null, account, current.coverUrl) {
        value = current.coverUrl?.let { account?.loadPlaylistCover(it) }
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                TrackArtwork(cover, Modifier.size(96.dp), cornerRadius = 14.dp)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(current.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                    if (current.aliases.isNotEmpty()) {
                        Text(current.aliases.joinToString(" / "), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        when {
            response == null -> item { Text("正在加载歌手详情…") }
            details == null -> item {
                Text("无法加载歌手详情")
                TextButton(onClick = { attempt++ }) { Text("重试") }
            }
            else -> {
                details.description?.let { description ->
                    item { Text(description, style = MaterialTheme.typography.bodyMedium) }
                }
                item { Text("热门歌曲", style = MaterialTheme.typography.titleMedium) }
                if (details.popularTracks.isEmpty()) item { Text("暂无热门歌曲") }
                items(details.popularTracks, key = { it.id }) { track ->
                    SearchHitRow(NeteaseSearchHit.Song(track), account) { onPlay(track) }
                }
            }
        }
    }
}
