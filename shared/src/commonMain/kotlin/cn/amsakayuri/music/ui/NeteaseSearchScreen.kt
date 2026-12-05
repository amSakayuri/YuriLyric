package cn.amsakayuri.music.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.amsakayuri.music.account.NeteaseAccount
import cn.amsakayuri.music.account.NeteasePlaylistTrack
import cn.amsakayuri.music.account.NeteaseSearch
import cn.amsakayuri.music.account.NeteaseSearchCategory
import cn.amsakayuri.music.account.NeteaseSearchHit
import cn.amsakayuri.music.account.NeteaseSearchPage
import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.painterResource
import yurilyric.shared.generated.resources.Res
import yurilyric.shared.generated.resources.lucide_chevron_right
import yurilyric.shared.generated.resources.lucide_play
import yurilyric.shared.generated.resources.lucide_search

private const val searchPageSize = 24

@Composable
internal fun NeteaseSearchScreen(
    search: NeteaseSearch?,
    account: NeteaseAccount?,
    onPlay: (NeteasePlaylistTrack) -> Unit,
) {
    var input by rememberSaveable { mutableStateOf("") }
    var keyword by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf(NeteaseSearchCategory.Songs) }
    var offset by rememberSaveable { mutableStateOf(0) }
    var attempt by remember { mutableStateOf(0) }
    val response = remember(search, keyword, category, offset, attempt) { mutableStateOf<Result<NeteaseSearchPage>?>(null) }
    val page = response.value?.getOrNull()
    val uriHandler = LocalUriHandler.current
    var openFailed by remember { mutableStateOf(false) }
    fun submit() {
        val value = input.trim().takeIf(String::isNotEmpty) ?: return
        keyword = value
        offset = 0
        attempt++
        openFailed = false
    }
    LaunchedEffect(response) {
        if (search == null || keyword.isBlank()) return@LaunchedEffect
        response.value = try {
            Result.success(search.search(keyword, category, offset, searchPageSize))
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Result.failure(error)
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 960.dp).fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("搜索", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("搜索网易云音乐") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    leadingIcon = { Icon(painterResource(Res.drawable.lucide_search), null, Modifier.size(16.dp)) },
                    modifier = Modifier.weight(1f).onPreviewKeyEvent {
                        if (it.key == Key.Enter && it.type == KeyEventType.KeyDown && input.isNotBlank() && search != null) {
                            submit()
                            true
                        } else false
                    },
                )
                Button(onClick = ::submit, enabled = input.isNotBlank() && search != null) { Text("搜索") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (option in NeteaseSearchCategory.entries) {
                    FilterChip(selected = category == option, onClick = {
                        if (category != option) {
                            category = option
                            offset = 0
                            openFailed = false
                        }
                    }, label = { Text(option.label) })
                }
            }
            if (openFailed) Text("无法打开网易云音乐页面", color = MaterialTheme.colorScheme.error)
            when {
                search == null -> SearchMessage("网易云音乐搜索暂不可用", Modifier.weight(1f))
                keyword.isBlank() -> SearchMessage("输入关键词搜索歌曲、歌单或歌手", Modifier.weight(1f))
                response.value == null -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(28.dp))
                }
                page == null -> Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("搜索失败，请检查网络后重试")
                        TextButton(onClick = { attempt++ }) { Text("重试") }
                    }
                }
                page.hits.isEmpty() && offset == 0 -> SearchMessage("没有找到相关${category.label}", Modifier.weight(1f))
                else -> key(keyword, category, offset) {
                    LazyColumn(Modifier.fillMaxWidth().weight(1f), contentPadding = PaddingValues(bottom = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        if (page.hits.isEmpty()) item { SearchMessage("这一页暂无结果", Modifier) }
                        items(page.hits, key = { it.id }) { hit ->
                            SearchHitRow(hit, account) {
                                when (hit) {
                                    is NeteaseSearchHit.Song -> onPlay(hit.track)
                                    is NeteaseSearchHit.Playlist, is NeteaseSearchHit.Artist -> {
                                        val kind = if (hit is NeteaseSearchHit.Playlist) "playlist" else "artist"
                                        openFailed = runCatching { uriHandler.openUri("https://music.163.com/#/$kind?id=${hit.id}") }.isFailure
                                    }
                                }
                            }
                        }
                    }
                    if (offset > 0 || page.hasMore) {
                        Row(Modifier.align(Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { offset -= searchPageSize }, enabled = offset > 0) { Text("上一页") }
                            Text("第 ${offset / searchPageSize + 1} 页", style = MaterialTheme.typography.labelMedium)
                            TextButton(onClick = { offset += searchPageSize }, enabled = page.hasMore) { Text("下一页") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchMessage(text: String, modifier: Modifier) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SearchHitRow(hit: NeteaseSearchHit, account: NeteaseAccount?, onClick: () -> Unit) {
    val (name, detail, url) = when (hit) {
        is NeteaseSearchHit.Song -> with(hit.track) {
            Triple(title, listOf(artist, album).filter { it.isNotBlank() }.joinToString(" · "), coverUrl)
        }
        is NeteaseSearchHit.Playlist -> Triple(hit.name, hit.trackCount?.let { "$it 首" }.orEmpty(), hit.coverUrl)
        is NeteaseSearchHit.Artist -> Triple(hit.name, hit.aliases.joinToString(" / "), hit.coverUrl)
    }
    val artwork by produceState<ImageBitmap?>(null, url, account) {
        value = if (account != null && !url.isNullOrBlank()) account.loadTrackCover(url) else null
    }
    val song = hit is NeteaseSearchHit.Song
    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.fillMaxWidth().clickable(role = Role.Button,
            onClickLabel = if (song) "播放" else "在网易云音乐网页查看", onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            TrackArtwork(artwork, Modifier.size(38.dp), cornerRadius = 6.dp)
            Column(Modifier.weight(1f)) {
                Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                if (detail.isNotBlank()) Text(detail, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(painterResource(if (song) Res.drawable.lucide_play else Res.drawable.lucide_chevron_right),
                contentDescription = null, modifier = Modifier.size(15.dp))
        }
    }
}
