package cn.amsakayuri.music.ui.nowplaying

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.amsakayuri.music.account.NeteaseSongs
import cn.amsakayuri.music.ui.DashboardTrack
import cn.amsakayuri.music.ui.DefaultPlayerTypography
import cn.amsakayuri.music.ui.PlaybackAction
import cn.amsakayuri.music.ui.PlaybackController
import cn.amsakayuri.music.ui.PlaybackIconButton
import cn.amsakayuri.music.ui.TrackArtwork
import cn.amsakayuri.music.ui.ImmersiveColorRole
import cn.amsakayuri.music.ui.LocalCometTint
import cn.amsakayuri.music.ui.PlayerTheme
import cn.amsakayuri.music.ui.ThemeColorRole
import cn.amsakayuri.music.ui.themeColor
import yurilyric.shared.generated.resources.Res
import yurilyric.shared.generated.resources.lucide_arrow_left
import yurilyric.shared.generated.resources.lucide_captions
import yurilyric.shared.generated.resources.lucide_maximize
import yurilyric.shared.generated.resources.lucide_minimize
import yurilyric.shared.generated.resources.lucide_minus
import yurilyric.shared.generated.resources.lucide_settings
import yurilyric.shared.generated.resources.lucide_square
import yurilyric.shared.generated.resources.lucide_x

private enum class Pane { Lyrics, Queue, Settings }

@Composable
internal fun NowPlayingScreen(
    playback: PlaybackController,
    theme: PlayerTheme,
    songs: NeteaseSongs?,
    settings: NowPlayingPreferences,
    updateSettings: (NowPlayingPreferences) -> Unit,
    fullscreen: Boolean,
    toggleFullscreen: (() -> Unit)?,
    close: () -> Unit,
    minimizeWindow: () -> Unit,
    toggleMaximizeWindow: () -> Unit,
    closeWindow: () -> Unit,
    windowDragArea: @Composable (Modifier) -> Unit,
    coverModifier: Modifier = Modifier,
) {
    val state = playback.state.collectAsState()
    val screenState by remember(state) { derivedStateOf { state.value.copy(positionMs = 0) } }
    val track = screenState.currentTrack
    val trackId = screenState.currentNeteaseTrackId
    val cover = screenState.albumArtwork
    val artwork = cover ?: track?.artwork
    val stageArtwork = if (songs == null || track?.coverUrl.isNullOrBlank()) artwork else cover
    var retry by remember(trackId) { mutableIntStateOf(0) }
    val lastLyrics = rememberTrackLyrics(trackId, songs, retry)
    val hasTimedWords = remember(lastLyrics) {
        (lastLyrics as? LyricResult.Ready)?.lines?.any { it.words.isNotEmpty() } == true
    }
    var pane by remember { mutableStateOf(Pane.Lyrics) }
    val action = playback::perform
    val listenFps = settings.fps.takeIf {
        settings.backdrop == PlayingBackdrop.Audio && settings.animated && screenState.playing
    }
    DisposableEffect(playback, listenFps) {
        playback.observeAudioEnergy(listenFps)
        onDispose { playback.observeAudioEnergy(null) }
    }
    val energy = playback.audioEnergy.collectAsState()
    val focus = remember { FocusRequester() }
    LaunchedEffect(fullscreen) { focus.requestFocus() }

    val colors = remember(theme) {
        val dark = theme.colorScheme(darkMode = true)
        dark.copy(primaryContainer = dark.onPrimaryContainer, onPrimaryContainer = dark.onPrimary)
    }
    MaterialTheme(colorScheme = colors, typography = DefaultPlayerTypography) {
        CompositionLocalProvider(
            LocalContentColor provides colors.onSurface,
            LocalCometTint provides themeColor(theme.rgb(ThemeColorRole.CometTint, darkMode = true)),
        ) {
            Box(
                Modifier.fillMaxSize()
                    .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
                    .onPreviewKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when (event.key) {
                            Key.F11 -> toggleFullscreen?.let { it(); true } ?: false
                            Key.Escape -> {
                                if (fullscreen && toggleFullscreen != null) toggleFullscreen()
                                else if (pane != Pane.Lyrics) pane = Pane.Lyrics
                                else close()
                                true
                            }
                            else -> false
                        }
                    }.focusRequester(focus).focusable(),
            ) {
                val palette = rememberBackdropPalette(artwork, themeColor(theme.rgb(ImmersiveColorRole.Backdrop)))
                NowPlayingBackground(artwork, settings, screenState.playing, palette) { energy.value }
                val shadowColor = if (settings.backdrop == PlayingBackdrop.Solid) Color.Black else palette.accent
                BoxWithConstraints(
                    Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    val horizontalInset = if (maxWidth >= 900.dp) 52.dp else if (maxWidth >= 550.dp) 30.dp else 16.dp
                    val dual = maxWidth >= 760.dp && maxHeight >= 485.dp
                    val shortWindow = maxHeight < 410.dp
                    val artworkLimit = if (dual) minOf(maxHeight * .55f, maxWidth * .35f, 465.dp)
                        else minOf(maxHeight * .31f, maxWidth * .56f, 245.dp)
                    val lyricsPosition = remember(state) { { state.value.positionMs } }
                    val lyricsSeek: ((Long) -> Unit)? = if (track != null && !screenState.loading) {
                        { action(PlaybackAction.Seek(it.coerceAtMost(track.durationMs.takeIf { ms -> ms > 0 } ?: Long.MAX_VALUE))) }
                    } else null
                    val content: @Composable (Modifier) -> Unit = { modifier ->
                        Box(modifier) {
                            when (pane) {
                                Pane.Lyrics -> key(trackId) {
                                    val clock = rememberLyricClock(screenState.playing && (hasTimedWords || settings.estimateTiming) && settings.wordTiming && settings.animated,
                                        settings.fps, lyricsPosition)
                                    val displayedPosition = remember(clock, lyricsPosition) { { clock.value ?: lyricsPosition() } }
                                    NowPlayingLyrics(lastLyrics, settings, displayedPosition, lyricsSeek, { retry++ }, Modifier.fillMaxSize())
                                }
                                Pane.Queue -> NowPlayingQueue(
                                    queue = screenState.queue,
                                    songs = songs,
                                    currentIndex = screenState.currentIndex,
                                    nextTrackId = screenState.nextTrackId,
                                    playing = screenState.playing,
                                    onClose = { pane = Pane.Lyrics },
                                    onAction = action,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                Pane.Settings -> NowPlayingSettings(settings, updateSettings, Modifier.fillMaxSize())
                            }
                        }
                    }
                    Column(
                        Modifier.widthIn(max = 1520.dp).fillMaxSize()
                            .padding(horizontal = horizontalInset, vertical = if (maxHeight < 500.dp) 8.dp else 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PlaybackIconButton(Res.drawable.lucide_arrow_left, "返回", close)
                            if (fullscreen) Box(Modifier.weight(1f))
                            else windowDragArea(Modifier.weight(1f).size(32.dp))
                            PlaybackIconButton(Res.drawable.lucide_captions, "同步歌词", { pane = Pane.Lyrics }, active = pane == Pane.Lyrics)
                            PlaybackIconButton(Res.drawable.lucide_settings, "显示设置", {
                                pane = if (pane == Pane.Settings) Pane.Lyrics else Pane.Settings
                            }, active = pane == Pane.Settings)
                            if (toggleFullscreen != null) {
                                PlaybackIconButton(
                                    if (fullscreen) Res.drawable.lucide_minimize else Res.drawable.lucide_maximize,
                                    if (fullscreen) "退出全屏" else "全屏播放", toggleFullscreen,
                                )
                            }
                            if (!fullscreen) {
                                PlaybackIconButton(Res.drawable.lucide_minus, "最小化窗口", minimizeWindow)
                                PlaybackIconButton(Res.drawable.lucide_square, "切换窗口最大化", toggleMaximizeWindow)
                                PlaybackIconButton(Res.drawable.lucide_x, "关闭窗口", closeWindow)
                            }
                        }
                        val stage = Modifier.weight(1f).fillMaxWidth().padding(vertical = if (dual) 18.dp else 8.dp)
                        val status = screenState.error ?: "正在加载音频…".takeIf { screenState.loading }
                        if (dual) {
                            Row(stage, horizontalArrangement = Arrangement.spacedBy(horizontalInset + 10.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                BoxWithConstraints(Modifier.weight(.89f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                                    if (pane == Pane.Settings) {
                                        NowPlayingLyricPreview(settings, Modifier.fillMaxWidth())
                                    } else {
                                        // Reserve room for two title lines and the artist even in short windows.
                                        val limit = minOf(artworkLimit, maxWidth, (maxHeight - 104.dp).coerceAtLeast(96.dp))
                                        AlbumStage(track, stageArtwork, limit, status, shadowColor, settings.animated, coverModifier, compact = false)
                                    }
                                }
                                content(Modifier.weight(1.11f).fillMaxHeight().padding(top = if (pane == Pane.Lyrics) 0.dp else 6.dp))
                            }
                        } else {
                            Column(stage, horizontalAlignment = Alignment.CenterHorizontally) {
                                if (pane == Pane.Lyrics) {
                                    if (shortWindow) {
                                        CompactAlbumStrip(track, artwork, status, coverModifier)
                                    } else {
                                        AlbumStage(track, stageArtwork, artworkLimit, status, shadowColor, settings.animated, coverModifier, compact = true)
                                    }
                                } else if (pane == Pane.Settings) {
                                    NowPlayingLyricPreview(settings, Modifier.weight(.65f).fillMaxWidth())
                                }
                                content(Modifier.weight(1f).fillMaxWidth().padding(top = 4.dp))
                            }
                        }
                        NowPlayingControls(state, action, pane == Pane.Queue, {
                            pane = if (pane == Pane.Queue) Pane.Lyrics else Pane.Queue
                        }, settings.animated, Modifier.widthIn(max = 900.dp).fillMaxWidth().padding(top = 6.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactAlbumStrip(track: DashboardTrack?, artwork: ImageBitmap?, status: String?, coverModifier: Modifier) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        TrackArtwork(artwork, coverModifier.size(55.dp), 10.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(track?.title ?: "暂无播放", fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (track != null) Text(status ?: track.artist, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun AlbumStage(
    track: DashboardTrack?,
    artwork: ImageBitmap?,
    size: Dp,
    status: String?,
    shadowColor: Color,
    animated: Boolean,
    coverModifier: Modifier,
    compact: Boolean,
) {
    val radius = if (compact) 12.dp else 18.dp
    val shape = RoundedCornerShape(radius)
    val small = compact || size < 340.dp
    val tint by animateColorAsState(shadowColor, tween(if (animated) 600 else 0))
    // Keep the artwork anchored when a title wraps onto a second line.
    Column(
        modifier = if (compact) Modifier else Modifier.heightIn(min = size + 104.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 16.dp),
    ) {
        Box(
            coverModifier.size(size)
                .dropShadow(shape, Shadow(radius = if (compact) 16.dp else 32.dp, color = tint,
                    offset = DpOffset(0.dp, 10.dp), alpha = .24f))
                .dropShadow(shape, Shadow(radius = 12.dp, offset = DpOffset(0.dp, 5.dp), alpha = .18f)),
        ) {
            if (animated && artwork != null) {
                Crossfade(artwork, animationSpec = tween(360), label = "Album cover") { image ->
                    TrackArtwork(image, Modifier.fillMaxSize(), radius)
                }
            } else {
                TrackArtwork(artwork, Modifier.fillMaxSize(), radius)
            }
        }
        Column(Modifier.widthIn(max = 450.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(track?.title ?: "暂无播放", color = MaterialTheme.colorScheme.onSurface,
                fontSize = if (compact) 18.sp else if (small) 24.sp else 30.sp,
                lineHeight = if (compact) 21.sp else if (small) 30.sp else 35.sp,
                fontWeight = FontWeight.SemiBold, maxLines = if (compact) 1 else 2, overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center)
            if (track != null) {
                val credits = listOf(track.artist, track.album).filter(String::isNotBlank).distinct().joinToString(" · ")
                Text(status ?: credits, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = if (compact) 12.sp else 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center)
            }
        }
    }
}
