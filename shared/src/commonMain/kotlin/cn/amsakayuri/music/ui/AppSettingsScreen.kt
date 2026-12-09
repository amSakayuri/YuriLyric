package cn.amsakayuri.music.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cn.amsakayuri.music.account.NeteaseAccount
import cn.amsakayuri.music.account.NeteasePlaylistState
import cn.amsakayuri.music.account.NeteaseProfile
import cn.amsakayuri.music.ui.nowplaying.BackgroundSettings
import cn.amsakayuri.music.ui.nowplaying.LyricSettings
import cn.amsakayuri.music.ui.nowplaying.NowPlayingPreferences
import cn.amsakayuri.music.ui.nowplaying.resetDisplayOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
internal fun AppSettingsScreen(
    theme: AppThemeMode,
    usesMiSans: Boolean,
    onTheme: (AppThemeMode) -> Unit,
    playback: PlaybackController,
    nowPlaying: NowPlayingPreferences,
    onNowPlaying: (NowPlayingPreferences) -> Unit,
    account: NeteaseAccount?,
    profile: NeteaseProfile?,
    playlists: NeteasePlaylistState,
    onSignIn: () -> Unit,
    onOpenAudioOutput: (() -> Boolean)?,
    updateSettings: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("设置", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            SettingsSection("外观", colors.surface) {
                SettingChoice("明暗模式", theme, AppThemeMode.entries, { it.label }, onTheme)
                Text(
                    if (usesMiSans) "界面字体使用 MiSans（小米）" else "安装 MiSans 后重启应用即可启用",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                if (!usesMiSans) {
                    val uriHandler = LocalUriHandler.current
                    TextButton(onClick = { uriHandler.openUri("https://hyperos.mi.com/font/zh/download/") }) {
                        Text("下载 MiSans")
                    }
                }
            }
            SettingsSection("播放", colors.surface) {
                PlaybackSettings(playback, onOpenAudioOutput)
            }
            SettingsSection("歌词与背景", colors.surface) {
                Text("背景", style = MaterialTheme.typography.titleSmall)
                BackgroundSettings(nowPlaying, onNowPlaying)
                Text("歌词", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                LyricSettings(nowPlaying, onNowPlaying)
                TextButton(onClick = { onNowPlaying(nowPlaying.resetDisplayOptions()) }) { Text("恢复默认") }
            }
            if (account != null) {
                SettingsSection("网易云音乐", colors.surface) {
                    AccountSettings(account, profile, playlists, onSignIn)
                }
            }
            updateSettings()
            AboutSettings()
        }
    }
}

@Composable
private fun PlaybackSettings(playback: PlaybackController, onOpenAudioOutput: (() -> Boolean)?) {
    val preferences = remember(playback) {
        playback.state.map { it.preferences }.distinctUntilChanged()
    }.collectAsState(initial = playback.state.value.preferences).value
    SettingSlider("音量", (preferences.volume * 100).roundToInt(), 0..100, "%") {
        playback.perform(PlaybackAction.SetVolume(it / 100f))
    }
    SettingSwitch("静音", preferences.muted) { playback.perform(PlaybackAction.SetMuted(it)) }
    SettingChoice("播放顺序", preferences.order, PlaybackOrder.entries, { it.label }) {
        playback.perform(PlaybackAction.SetOrder(it))
    }
    SettingChoice("播放速度", preferences.speed, PlaybackSpeed.entries, { it.label }) {
        playback.perform(PlaybackAction.SetSpeed(it))
    }
    SettingChoice("网易云音质", preferences.quality, PlaybackQuality.entries, { it.label }) {
        playback.perform(PlaybackAction.SetQuality(it))
    }
    Text("下次加载歌曲时应用音质偏好", style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (onOpenAudioOutput != null) {
        var failed by remember { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("音频输出", Modifier.weight(1f))
            TextButton(onClick = { failed = !onOpenAudioOutput() }) { Text("Windows 音量混合器") }
        }
        if (failed) Text("无法打开 Windows 音量混合器", color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun AccountSettings(
    account: NeteaseAccount,
    profile: NeteaseProfile?,
    playlists: NeteasePlaylistState,
    onSignIn: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var refreshing by remember(account, profile) { mutableStateOf(false) }
    var signingOut by remember(account, profile) { mutableStateOf(false) }
    var actionError by remember(account, profile) { mutableStateOf<String?>(null) }
    val colors = MaterialTheme.colorScheme
    if (profile == null) {
        Text("登录后自动同步网易云歌单", color = colors.onSurfaceVariant)
        FilledTonalButton(onClick = onSignIn) { Text("登录网易云音乐") }
        return
    }

    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        NeteaseAvatar(profile, Modifier.size(34.dp))
        Text(profile.nickname, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
    val syncing = refreshing || playlists.syncing
    val status = when {
        signingOut -> "正在退出登录…"
        syncing -> "正在同步歌单…"
        actionError != null -> actionError.orEmpty()
        playlists.syncFailed -> "歌单同步失败，请重试"
        else -> "已同步 ${playlists.items.size} 个歌单"
    }
    Text(
        status,
        style = MaterialTheme.typography.bodyMedium,
        color = if (!syncing && !signingOut && (actionError != null || playlists.syncFailed)) colors.error else colors.onSurfaceVariant,
    )
    FilledTonalButton(
        enabled = !syncing && !signingOut,
        onClick = {
            refreshing = true
            actionError = null
            scope.launch {
                try {
                    account.refreshPlaylists()
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    actionError = "歌单同步失败，请重试"
                } finally {
                    refreshing = false
                }
            }
        },
    ) { Text("同步歌单") }
    TextButton(
        enabled = !signingOut && !refreshing,
        onClick = {
            signingOut = true
            actionError = null
            scope.launch {
                try {
                    account.signOut()
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    actionError = "未能退出登录，请重试"
                } finally {
                    signingOut = false
                }
            }
        },
    ) { Text("退出登录") }
}
