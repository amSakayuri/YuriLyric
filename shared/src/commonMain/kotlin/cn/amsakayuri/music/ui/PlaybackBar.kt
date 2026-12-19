package cn.amsakayuri.music.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import cn.amsakayuri.music.account.NeteaseSongs
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import yurilyric.shared.generated.resources.Res
import yurilyric.shared.generated.resources.lucide_captions
import yurilyric.shared.generated.resources.lucide_pause
import yurilyric.shared.generated.resources.lucide_play
import yurilyric.shared.generated.resources.lucide_skip_back
import yurilyric.shared.generated.resources.lucide_skip_forward

@Composable
internal fun PlaybackBar(
    state: PlaybackState,
    onAction: (PlaybackAction) -> Unit,
    modifier: Modifier = Modifier,
    onOpenNowPlaying: (() -> Unit)? = null,
    coverModifier: Modifier = Modifier,
    songs: NeteaseSongs? = null,
    desktopLyricsVisible: Boolean = false,
    onToggleDesktopLyrics: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier.widthIn(max = 1160.dp).fillMaxWidth().dropShadow(
            shape = shape,
            shadow = Shadow(radius = 24.dp, color = colors.outline, offset = DpOffset(0.dp, 4.dp), alpha = .17f),
        ),
        shape = shape,
        color = colors.surface,
    ) {
        BoxWithConstraints(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            val sideWidth = if (onToggleDesktopLyrics != null) 252.dp else 216.dp
            val wideLayout = sideWidth * 2 + 244.dp
            if (maxWidth >= wideLayout) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    PlaybackTrack(state.currentTrack, state.albumArtwork, state.error, state.loading, Modifier.width(sideWidth), onOpenNowPlaying, coverModifier)
                    TransportControls(state, onAction, Modifier.weight(1f))
                    Box(Modifier.width(sideWidth), contentAlignment = Alignment.CenterEnd) {
                        PlaybackOptions(
                            state, onAction, songs = songs,
                            desktopLyricsVisible = desktopLyricsVisible, onToggleDesktopLyrics = onToggleDesktopLyrics,
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PlaybackTrack(state.currentTrack, state.albumArtwork, state.error, state.loading, Modifier.weight(1f), onOpenNowPlaying, coverModifier)
                        PlaybackOptions(
                            state, onAction, songs = songs,
                            desktopLyricsVisible = desktopLyricsVisible, onToggleDesktopLyrics = onToggleDesktopLyrics,
                        )
                    }
                    TransportControls(state, onAction, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun PlaybackTrack(
    track: DashboardTrack?,
    albumArtwork: ImageBitmap?,
    error: String?,
    loading: Boolean,
    modifier: Modifier,
    open: (() -> Unit)?,
    coverModifier: Modifier,
) {
    val target = if (track != null && open != null) {
        modifier.clip(RoundedCornerShape(8.dp)).pointerHoverIcon(PointerIcon.Hand)
            .clickable(onClickLabel = "打开沉浸播放", onClick = open)
    } else modifier
    Row(
        modifier = target,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TrackArtwork(albumArtwork ?: track?.artwork, coverModifier.size(44.dp), cornerRadius = 8.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = track?.title ?: "未播放",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (track != null) {
                Text(
                    text = error ?: if (loading) "正在加载音频…" else track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun TransportControls(
    state: PlaybackState,
    onAction: (PlaybackAction) -> Unit,
    modifier: Modifier = Modifier,
    inactiveTrack: Color = Color.Unspecified,
    animatePlayIcon: Boolean = false,
    animateProgress: Boolean = true,
) {
    val track = state.currentTrack
    val duration = track?.durationMs?.coerceAtLeast(0) ?: 0
    val recordedPosition = state.positionMs.coerceIn(0, duration)
    var scrubber by remember(track, state.currentIndex) { mutableStateOf<Float?>(null) }
    val progress = scrubber ?: if (duration > 0) (recordedPosition.toDouble() / duration).toFloat() else 0f
    val canSkip = state.queue.size > 1 && track != null
    val canSeek = duration > 0
    val colors = MaterialTheme.colorScheme
    val timeWidth = if (duration >= 3_600_000L) 50.dp else 34.dp
    val progressInteractions = remember { MutableInteractionSource() }
    val hovered by progressInteractions.collectIsHoveredAsState()
    val dragged by progressInteractions.collectIsDraggedAsState()
    val focused by progressInteractions.collectIsFocusedAsState()
    val dampDrag = animateProgress && dragged && scrubber != null
    val dampedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = if (dampDrag) spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
            visibilityThreshold = .001f,
        ) else snap(),
        label = "Playback drag preview",
    )
    val shownPosition = scrubber?.let {
        ((if (dampDrag) dampedProgress.coerceIn(0f, 1f) else it).toDouble() * duration).toLong()
    } ?: recordedPosition
    val emphasis = animateFloatAsState(
        if (canSeek && (hovered || dragged || focused)) 1f else 0f,
        animationSpec = tween(if (animateProgress) 160 else 0),
        label = "Playback progress emphasis",
    )

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PlaybackIconButton(Res.drawable.lucide_skip_back, "上一首", { onAction(PlaybackAction.Previous) }, enabled = canSkip)
            PlaybackIconButton(
                icon = if (state.playing) Res.drawable.lucide_pause else Res.drawable.lucide_play,
                label = if (state.playing) "暂停" else "播放",
                onClick = { onAction(PlaybackAction.TogglePlaying) },
                enabled = track != null && !state.loading,
                active = true,
                animateIcon = animatePlayIcon,
                prominent = true,
            )
            PlaybackIconButton(Res.drawable.lucide_skip_forward, "下一首", { onAction(PlaybackAction.Next) }, enabled = canSkip || state.roaming)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PlaybackTime(shownPosition, Modifier.width(timeWidth), TextAlign.End)
            Slider(
                value = progress,
                onValueChange = { scrubber = it },
                onValueChangeFinished = {
                    scrubber?.let { onAction(PlaybackAction.Seek((it.toDouble() * duration).toLong())) }
                    scrubber = null
                },
                modifier = Modifier.weight(1f).height(26.dp).hoverable(progressInteractions, enabled = canSeek),
                enabled = canSeek,
                interactionSource = progressInteractions,
                thumb = {},
                track = { slider ->
                    CometProgressTrack(
                        progress = if (dampDrag) dampedProgress else slider.value,
                        enabled = canSeek,
                        emphasis = emphasis,
                        active = colors.primary,
                        inactive = when {
                            !canSeek -> colors.outlineVariant
                            inactiveTrack != Color.Unspecified -> inactiveTrack
                            else -> colors.surfaceContainer
                        },
                    )
                },
            )
            PlaybackTime(duration, Modifier.width(timeWidth), TextAlign.Start)
        }
    }
}

@Composable
private fun CometProgressTrack(
    progress: Float,
    enabled: Boolean,
    emphasis: State<Float>,
    active: Color,
    inactive: Color,
) {
    val colors = MaterialTheme.colorScheme
    val start = colors.primaryFixedDim
    val end = colors.secondaryFixed
    val highlight = LocalCometTint.current
    val trailTint = lerp(end, highlight, .76f)
    Canvas(Modifier.fillMaxWidth().height(12.dp)) {
        if (size.width <= 0f) return@Canvas
        val engagement = if (enabled) emphasis.value else 0f
        val trackRadius = (2f + 1.5f * engagement).dp.toPx()
        val trackTop = Offset(0f, center.y - trackRadius)
        val trackSize = Size(size.width, trackRadius * 2f)
        val corners = CornerRadius(trackRadius)
        val direction = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f

        scale(scaleX = direction, scaleY = 1f) {
            drawRoundRect(inactive, trackTop, trackSize, corners)
            if (!enabled) return@scale

            val position = size.width * progress.coerceIn(0f, 1f)
            clipRect(right = position) {
                drawRoundRect(Brush.horizontalGradient(listOf(start, end), endX = position.coerceAtLeast(1f)),
                    trackTop, trackSize, corners)
            }

            val headRadius = (3f + 1.5f * engagement).dp.toPx()
            val headLeft = (position - headRadius).coerceAtLeast(0f)
            val headRight = (position + headRadius).coerceAtMost(size.width)
            val headCenter = (headLeft + headRight) / 2f
            val tailStart = (position - (36f + 20f * engagement).dp.toPx()).coerceAtLeast(0f)
            if (position > 0f && headCenter > tailStart) {
                val wrapRadiusX = headRadius + 2.dp.toPx()
                val wrapRadiusY = headRadius + (1.15f + .3f * engagement).dp.toPx()
                val shoulder = (headCenter - headRadius - 4.dp.toPx()).coerceAtLeast(tailStart)
                val shoulderRadius = if (shoulder > tailStart) trackRadius * .8f else 0f
                val tipControl = (tailStart + shoulder) / 2f
                val joinControl = (shoulder + headCenter) / 2f
                val middle = center.y
                val wrap = Rect(headCenter - wrapRadiusX, middle - wrapRadiusY,
                    headCenter + wrapRadiusX, middle + wrapRadiusY)
                val trail = Path().apply {
                    moveTo(tailStart, middle)
                    cubicTo(tipControl, middle, tipControl, middle - shoulderRadius, shoulder, middle - shoulderRadius)
                    cubicTo(joinControl, middle - shoulderRadius, joinControl, wrap.top, headCenter, wrap.top)
                    arcTo(wrap, -90f, 180f, false)
                    cubicTo(joinControl, wrap.bottom, joinControl, middle + shoulderRadius, shoulder, middle + shoulderRadius)
                    cubicTo(tipControl, middle + shoulderRadius, tipControl, middle, tailStart, middle)
                    close()
                }
                clipRect {
                    drawPath(trail, Brush.horizontalGradient(
                        0f to trailTint.copy(alpha = 0f),
                        .5f to trailTint.copy(alpha = .2f),
                        .88f to trailTint.copy(alpha = .6f),
                        1f to trailTint.copy(alpha = 0f),
                        startX = tailStart,
                        endX = wrap.right,
                    ))
                }
            }
            drawCircle(active.copy(alpha = .28f), headRadius + 2.dp.toPx(), Offset(headCenter, center.y))
            drawCircle(highlight, headRadius + 1.dp.toPx(), Offset(headCenter, center.y))
        }
    }
}

@Composable
internal fun PlaybackSliderColors() = SliderDefaults.colors(
    activeTrackColor = MaterialTheme.colorScheme.primary,
    inactiveTrackColor = MaterialTheme.colorScheme.primaryContainer,
    disabledInactiveTrackColor = MaterialTheme.colorScheme.outlineVariant,
)

@Composable
private fun PlaybackTime(milliseconds: Long, modifier: Modifier, alignment: TextAlign) {
    val seconds = milliseconds / 1000
    val hours = seconds / 3600
    val minutes = seconds / 60 % 60
    val tail = (seconds % 60).toString().padStart(2, '0')
    val label = if (hours == 0L) "$minutes:$tail" else "$hours:${minutes.toString().padStart(2, '0')}:$tail"
    Text(label, modifier = modifier, textAlign = alignment, maxLines = 1,
        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaybackTooltip(label: String, enabled: Boolean = true, content: @Composable () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
        enableUserInput = enabled,
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaybackOptions(
    state: PlaybackState,
    onAction: (PlaybackAction) -> Unit,
    animateIcons: Boolean = true,
    songs: NeteaseSongs? = null,
    desktopLyricsVisible: Boolean = false,
    onToggleDesktopLyrics: (() -> Unit)? = null,
    queue: @Composable () -> Unit = { PlaybackQueue(state, onAction, songs) },
) {
    val orderLabel = if (state.roaming) "漫游顺序播放" else state.order.label
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        val likeLabel = if (state.liked) "取消喜欢" else "喜欢"
        PlaybackTooltip(likeLabel, enabled = state.currentNeteaseTrackId != null) {
            PlaybackIconButton(
                label = likeLabel,
                onClick = { onAction(PlaybackAction.ToggleLike) },
                enabled = state.currentNeteaseTrackId != null,
            ) {
                PlaybackHeartIcon(state.liked, animateIcons)
            }
        }
        PlaybackTooltip(orderLabel) {
            PlaybackIconButton(
                label = orderLabel,
                onClick = { onAction(PlaybackAction.CycleOrder) },
                active = !state.roaming && state.order != PlaybackOrder.Sequential,
                enabled = !state.roaming,
            ) {
                PlaybackOrderIcon(state.order, animateIcons)
            }
        }
        PlaybackQualityButton(state.quality, state.loadedQuality) { onAction(PlaybackAction.SetQuality(it)) }
        PlaybackEffectsButton(state.effects, onAction)
        PlaybackVolume(state, onAction, animateIcons)
        if (onToggleDesktopLyrics != null) {
            val label = if (desktopLyricsVisible) "关闭桌面歌词" else "打开桌面歌词"
            PlaybackTooltip(label) {
                PlaybackIconButton(Res.drawable.lucide_captions, label, onToggleDesktopLyrics, active = desktopLyricsVisible)
            }
        }
        queue()
    }
}

@Composable
internal fun PlaybackIconButton(
    icon: DrawableResource,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    tint: Color = Color.Unspecified,
    animateIcon: Boolean = false,
    prominent: Boolean = false,
) {
    PlaybackIconButton(label, onClick, modifier, enabled, active, tint, prominent) {
        val iconSize = if (prominent) 22.dp else 18.dp
        if (animateIcon) {
            Crossfade(icon, animationSpec = tween(160), modifier = Modifier.size(iconSize)) { drawable ->
                Icon(painterResource(drawable), null, Modifier.size(iconSize))
            }
        } else {
            Icon(painterResource(icon), null, Modifier.size(iconSize))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaybackIconButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
    tint: Color = Color.Unspecified,
    prominent: Boolean = false,
    icon: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val focused by interactions.collectIsFocusedAsState()
    val selection by animateFloatAsState(
        if (active && !prominent) 1f else 0f,
        animationSpec = tween(120),
        label = "Playback button selection",
    )
    val hover by animateFloatAsState(
        if (enabled && !prominent && (hovered || focused)) .55f else 0f,
        animationSpec = tween(120),
        label = "Playback button hover",
    )
    val clickFeedback = remember { Animatable(0f) }
    LaunchedEffect(interactions, prominent) {
        if (prominent) return@LaunchedEffect
        interactions.interactions.filterIsInstance<PressInteraction>().collectLatest { event ->
            when (event) {
                is PressInteraction.Press -> clickFeedback.animateTo(.65f, tween(70))
                is PressInteraction.Release -> {
                    clickFeedback.animateTo(1f, tween(50))
                    clickFeedback.animateTo(0f, tween(150))
                }
                is PressInteraction.Cancel -> clickFeedback.animateTo(0f, tween(100))
            }
        }
    }
    val background = when {
        !enabled -> colors.outlineVariant.copy(alpha = .45f)
        prominent -> colors.primaryFixedDim
        else -> colors.primaryContainer
    }
    val indicatorModifier = if (prominent) {
        val pressed by interactions.collectIsPressedAsState()
        val fill by animateColorAsState(
            when {
                !active -> Color.Transparent
                enabled && pressed -> lerp(background, colors.onPrimaryContainer, .16f)
                enabled && (hovered || focused) -> lerp(background, colors.onPrimaryContainer, .09f)
                else -> background
            },
            animationSpec = tween(120),
            label = "Play and pause button background",
        )
        Modifier.drawBehind { drawCircle(fill) }
    } else {
        Modifier.drawBehind {
            val pulse = clickFeedback.value
            val accent = maxOf(selection, pulse)
            val indicator = maxOf(hover, accent)
            if (indicator > 0f) {
                val diameter = (22f + indicator * 2f + pulse * 1.5f).dp.toPx().coerceAtMost(size.minDimension)
                drawCircle(
                    color = lerp(colors.surfaceContainerHighest, background, accent),
                    radius = diameter / 2f,
                    alpha = indicator,
                )
            }
        }
    }
    CompositionLocalProvider(LocalRippleConfiguration provides null) {
        IconButton(
            onClick = onClick,
            modifier = modifier.size(if (prominent) 48.dp else 34.dp)
                .then(indicatorModifier).semantics { contentDescription = label },
            enabled = enabled,
            interactionSource = interactions,
            shape = CircleShape,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = Color.Transparent,
                contentColor = when {
                    tint != Color.Unspecified -> tint
                    prominent -> colors.onPrimaryFixed
                    active -> colors.onPrimaryContainer
                    else -> colors.onSurfaceVariant
                },
                disabledContainerColor = Color.Transparent,
            ),
            content = icon,
        )
    }
}

