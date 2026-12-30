package cn.amsakayuri.music.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.amsakayuri.music.ui.nowplaying.NowPlayingPreferences
import cn.amsakayuri.music.account.NeteaseAccount
import cn.amsakayuri.music.account.SyncedLyricLine
import cn.amsakayuri.music.ui.nowplaying.LyricResult
import cn.amsakayuri.music.ui.nowplaying.TimedLyricText
import cn.amsakayuri.music.ui.nowplaying.rememberLyricClock
import cn.amsakayuri.music.ui.nowplaying.withEstimatedTiming
import cn.amsakayuri.music.ui.nowplaying.activeLyricIndex
import cn.amsakayuri.music.ui.nowplaying.rememberTrackLyrics
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import yurilyric.shared.generated.resources.Res
import yurilyric.shared.generated.resources.desktop_lyrics_align_center
import yurilyric.shared.generated.resources.desktop_lyrics_align_end
import yurilyric.shared.generated.resources.desktop_lyrics_align_start
import yurilyric.shared.generated.resources.desktop_lyrics_font_down
import yurilyric.shared.generated.resources.desktop_lyrics_font_up
import yurilyric.shared.generated.resources.desktop_lyrics_locked
import yurilyric.shared.generated.resources.desktop_lyrics_rows
import yurilyric.shared.generated.resources.desktop_lyrics_unlocked
import yurilyric.shared.generated.resources.lucide_pause
import yurilyric.shared.generated.resources.lucide_play
import yurilyric.shared.generated.resources.lucide_skip_back
import yurilyric.shared.generated.resources.lucide_skip_forward
import yurilyric.shared.generated.resources.lucide_x

enum class DesktopLyricLines(val label: String, val before: Int, val after: Int) {
    Single("单行", 0, 0),
    Double("双行", 0, 1),
    Triple("三行", 1, 1),
    Five("五行", 2, 2);

    internal fun next() = entries[(ordinal + 1) % entries.size]
}

enum class DesktopLyricAlignment(val label: String, internal val textAlign: TextAlign) {
    Left("左对齐", TextAlign.Left),
    Right("右对齐", TextAlign.Right),
    Center("居中", TextAlign.Center);

    internal fun next() = entries[(ordinal + 1) % entries.size]
}

data class DesktopLyricsOptions(
    val fontSize: Int = 28,
    val lines: DesktopLyricLines = DesktopLyricLines.Double,
    val alignment: DesktopLyricAlignment = DesktopLyricAlignment.Center,
    val locked: Boolean = false,
) {
    val windowHeight: Int get() = 80 + fontSize * 2 + (lines.before + lines.after) * (fontSize + 12)
}

private val lyricShadow = Shadow(Color.Black.copy(alpha = .9f), Offset(0f, 2f), blurRadius = 6f)
private val LyricScrollSpring = spring(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = 155f,
    visibilityThreshold = IntOffset(1, 1),
)

@Composable
fun DesktopLyrics(
    playback: PlaybackController,
    account: NeteaseAccount,
    theme: PlayerTheme,
    preferences: NowPlayingPreferences,
    hovered: Boolean,
    options: DesktopLyricsOptions,
    onOptions: (DesktopLyricsOptions) -> Unit,
    onClose: () -> Unit,
    dragArea: @Composable (Modifier) -> Unit,
) {
    val state = playback.state.collectAsState()
    val trackId by remember(state) { derivedStateOf { state.value.currentNeteaseTrackId } }
    val hasTrack by remember(state) { derivedStateOf { state.value.currentTrack != null } }
    val profile by account.profile.collectAsState()
    var retry by remember(trackId) { mutableIntStateOf(0) }
    val result = rememberTrackLyrics(trackId, account.takeIf { profile != null }, retry)
    val lines = remember(result, preferences.wordTiming, preferences.estimateTiming) {
        (result as? LyricResult.Ready)?.lines.orEmpty()
            .withEstimatedTiming(preferences.wordTiming && preferences.estimateTiming)
    }
    val playing by remember(state) { derivedStateOf { state.value.playing } }
    val raw = remember(state) { { state.value.positionMs } }
    val timed = preferences.wordTiming && remember(lines) { lines.any { it.words.isNotEmpty() } }
    val clock = rememberLyricClock(playing && timed && preferences.animated, preferences.fps, raw)
    val position = remember(clock, raw, preferences.offsetMs) {
        { (clock.value ?: raw()) + preferences.offsetMs }
    }
    val currentIndex by remember(lines, position) {
        derivedStateOf { activeLyricIndex(lines, position()) }
    }
    val colors = remember(theme) { theme.colorScheme(darkMode = true) }
    val background by animateColorAsState(
        colors.surface.copy(alpha = if (hovered && !options.locked) .91f else 0f),
        tween(140), label = "Desktop lyrics background",
    )
    MaterialTheme(colorScheme = colors, typography = DefaultPlayerTypography) {
        val panel = if (options.locked) Color.Transparent else background
        Box(Modifier.fillMaxSize().background(panel, RoundedCornerShape(16.dp))) {
            if (!options.locked) dragArea(Modifier.matchParentSize())
            val body = Modifier.fillMaxSize().padding(start = 28.dp, end = 28.dp, top = 47.dp, bottom = 10.dp)
            if (lines.isNotEmpty()) {
                DesktopLyricsTransition(lines, currentIndex, options, body, position.takeIf { timed }, preferences.animated)
            } else {
                Box(body, contentAlignment = Alignment.Center) {
                    val message = when {
                        !hasTrack -> "播放歌曲后显示歌词"
                        trackId != null && profile == null -> "登录网易云音乐后显示歌词"
                        result == LyricResult.Loading -> "正在加载歌词…"
                        else -> "暂无同步歌词"
                    }
                    if (result == LyricResult.Failed && hovered && !options.locked) {
                        TextButton(onClick = { retry++ }) { Text("歌词加载失败，点击重试") }
                    } else {
                        Text(
                            if (result == LyricResult.Failed) "歌词加载失败" else message,
                            style = MaterialTheme.typography.bodyMedium.copy(shadow = lyricShadow),
                            color = colors.onSurface,
                        )
                    }
                }
            }
            if (!options.locked) {
                AnimatedVisibility(
                    visible = hovered,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 4.dp),
                    enter = fadeIn(tween(120)),
                    exit = fadeOut(tween(120)),
                ) {
                    DesktopLyricsToolbar(state, playback::perform, options, onOptions, onClose)
                }
            }
        }
    }
}

@Composable
private fun DesktopLyricsTransition(
    lines: List<SyncedLyricLine>,
    currentIndex: Int,
    options: DesktopLyricsOptions,
    modifier: Modifier,
    position: (() -> Long)?,
    lift: Boolean,
) {
    if (options.lines != DesktopLyricLines.Single) {
        key(lines, options.lines) {
            ScrollingDesktopLyrics(lines, currentIndex, options, modifier, position, lift)
        }
        return
    }
    val distance = with(LocalDensity.current) {
        8.dp.roundToPx()
    }
    key(lines, options.lines) {
        AnimatedContent(
            targetState = currentIndex,
            modifier = modifier.clipToBounds(),
            transitionSpec = {
                val step = targetState - initialState
                val adjacent = initialState >= 0 && targetState >= 0 && (step == 1 || step == -1)
                val enter = fadeIn(tween(durationMillis = 145, delayMillis = 65))
                val exit = fadeOut(tween(durationMillis = 65))
                if (adjacent) {
                    val incoming = slideInVertically(LyricScrollSpring) { step * distance }
                    val outgoing = slideOutVertically(LyricScrollSpring) { -step * distance }
                    (enter + incoming) togetherWith (exit + outgoing)
                } else {
                    enter togetherWith exit
                }
            },
            label = "Desktop lyrics scroll",
        ) { index ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                DesktopLyricText(lines.getOrNull(index), 0, options, desktopLyricStyle(options), position, lift)
            }
        }
    }
}

@Composable
private fun ScrollingDesktopLyrics(
    lines: List<SyncedLyricLine>,
    current: Int,
    options: DesktopLyricsOptions,
    modifier: Modifier,
    position: (() -> Long)?,
    lift: Boolean,
) {
    val list = rememberLazyListState()
    var previous by remember { mutableIntStateOf(current) }
    val adjacent = remember(current) {
        previous >= 0 && current >= 0 && (current == previous + 1 || current == previous - 1)
    }
    SideEffect { previous = current }
    LaunchedEffect(current) { list.requestScrollToItem(0) }
    val start = current - options.lines.before
    val style = desktopLyricStyle(options)
    LazyColumn(modifier.clipToBounds(), state = list, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        items(options.lines.before + 1 + options.lines.after, key = { offset -> start + offset }) { offset ->
            val index = start + offset
            Column(
                Modifier.animateItem(
                    fadeInSpec = tween(durationMillis = 135, delayMillis = 50),
                    placementSpec = if (adjacent) LyricScrollSpring else null,
                    fadeOutSpec = tween(65, easing = LinearOutSlowInEasing),
                )
            ) {
                DesktopLyricText(lines.getOrNull(index), index - current, options, style, position, lift)
            }
        }
    }
}

@Composable
private fun desktopLyricStyle(options: DesktopLyricsOptions): TextStyle =
    MaterialTheme.typography.titleLarge.copy(
        fontSize = options.fontSize.sp,
        lineHeight = (options.fontSize + 8).sp,
        fontWeight = FontWeight.SemiBold,
        shadow = lyricShadow,
    )

@Composable
private fun DesktopLyricText(
    line: SyncedLyricLine?,
    distance: Int,
    options: DesktopLyricsOptions,
    style: TextStyle,
    position: (() -> Long)?,
    lift: Boolean,
) {
    val primary = MaterialTheme.colorScheme.onSurface
    val color by animateColorAsState(
        targetValue = primary.copy(alpha = when (distance) {
            0 -> 1f
            -1, 1 -> .66f
            else -> .42f
        }),
        animationSpec = tween(200), label = "Desktop lyric emphasis",
    )
    val alignment = options.alignment.textAlign
    if (distance != 0) {
        Text(
            line?.text.orEmpty(),
            Modifier.fillMaxWidth().height((options.fontSize + 8).dp),
            color = color,
            style = style, textAlign = alignment, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        return
    }
    if (line == null) return
    TimedLyricText(line, position, color, style, alignment, lift)
    val translation = line.translation?.takeUnless { it.isBlank() || it == line.text }
    if (translation != null) {
        val secondarySize = (options.fontSize * .62f).coerceAtLeast(12f)
        Text(
            translation, Modifier.fillMaxWidth().padding(top = 4.dp), color = primary.copy(alpha = .82f),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = secondarySize.sp, lineHeight = (secondarySize + 5).sp, shadow = lyricShadow,
            ),
            textAlign = alignment,
        )
    }
}

@Composable
private fun DesktopLyricsToolbar(
    state: State<PlaybackState>,
    onPlayback: (PlaybackAction) -> Unit,
    options: DesktopLyricsOptions,
    onOptions: (DesktopLyricsOptions) -> Unit,
    onClose: () -> Unit,
) {
    val playback by remember(state) { derivedStateOf { state.value.copy(positionMs = 0) } }
    val canSkip = playback.currentTrack != null && playback.queue.size > 1
    val nextLines = options.lines.next()
    val nextAlignment = options.alignment.next()
    val alignmentIcon = when (options.alignment) {
        DesktopLyricAlignment.Left -> Res.drawable.desktop_lyrics_align_start
        DesktopLyricAlignment.Right -> Res.drawable.desktop_lyrics_align_end
        DesktopLyricAlignment.Center -> Res.drawable.desktop_lyrics_align_center
    }
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
        DesktopLyricsControl(Res.drawable.lucide_skip_back, "上一首", enabled = canSkip) {
            onPlayback(PlaybackAction.Previous)
        }
        DesktopLyricsControl(
            if (playback.playing) Res.drawable.lucide_pause else Res.drawable.lucide_play,
            if (playback.playing) "暂停" else "播放",
            enabled = playback.currentTrack != null && !playback.loading,
        ) { onPlayback(PlaybackAction.TogglePlaying) }
        DesktopLyricsControl(Res.drawable.lucide_skip_forward, "下一首", enabled = canSkip || playback.roaming) {
            onPlayback(PlaybackAction.Next)
        }
        DesktopLyricsControl(Res.drawable.desktop_lyrics_font_down, "减小字号", enabled = options.fontSize > 18) {
            onOptions(options.copy(fontSize = (options.fontSize - 2).coerceAtLeast(18)))
        }
        DesktopLyricsControl(Res.drawable.desktop_lyrics_font_up, "增大字号", enabled = options.fontSize < 48) {
            onOptions(options.copy(fontSize = (options.fontSize + 2).coerceAtMost(48)))
        }
        DesktopLyricsControl(Res.drawable.desktop_lyrics_rows, "当前${options.lines.label}，切换为${nextLines.label}") {
            onOptions(options.copy(lines = nextLines))
        }
        DesktopLyricsControl(alignmentIcon, "当前${options.alignment.label}，切换为${nextAlignment.label}") {
            onOptions(options.copy(alignment = nextAlignment))
        }
        DesktopLyricsControl(Res.drawable.desktop_lyrics_unlocked, "锁定桌面歌词") {
            onOptions(options.copy(locked = true))
        }
        DesktopLyricsControl(Res.drawable.lucide_x, "关闭桌面歌词", onClick = onClose)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DesktopLyricsControl(
    icon: DrawableResource,
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
    ) {
        PlaybackIconButton(icon, label, onClick, enabled = enabled)
    }
}

@Composable
fun DesktopLyricsUnlockButton(theme: PlayerTheme, onUnlock: () -> Unit) {
    val colors = remember(theme) { theme.colorScheme(darkMode = true) }
    Box(
        // Windows passes clicks through zero-alpha pixels. Keep the entire hit area usable.
        Modifier.fillMaxSize().background(Color(0x01000000)).clickable(
            interactionSource = null,
            indication = null,
            role = Role.Button,
            onClick = onUnlock,
        ),
        contentAlignment = Alignment.Center,
    ) {
        val lock = painterResource(Res.drawable.desktop_lyrics_locked)
        Icon(
            lock,
            contentDescription = null,
            modifier = Modifier.padding(7.dp).offset(y = 1.dp),
            tint = Color.Black.copy(alpha = .8f),
        )
        Icon(
            lock,
            contentDescription = "解锁桌面歌词",
            modifier = Modifier.padding(7.dp),
            tint = colors.onSurface,
        )
    }
}
