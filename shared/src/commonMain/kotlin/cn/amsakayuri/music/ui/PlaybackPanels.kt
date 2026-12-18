package cn.amsakayuri.music.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.VerticalSlider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import cn.amsakayuri.music.account.NeteaseSongs
import cn.amsakayuri.music.ui.nowplaying.NowPlayingQueue
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import yurilyric.shared.generated.resources.Res
import yurilyric.shared.generated.resources.lucide_audio_lines
import yurilyric.shared.generated.resources.lucide_list_music
import yurilyric.shared.generated.resources.lucide_volume
import yurilyric.shared.generated.resources.lucide_volume_1
import yurilyric.shared.generated.resources.lucide_volume_2
import yurilyric.shared.generated.resources.lucide_volume_3
import yurilyric.shared.generated.resources.lucide_volume_4
import yurilyric.shared.generated.resources.lucide_volume_x

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlaybackVolume(state: PlaybackState, onAction: (PlaybackAction) -> Unit, animated: Boolean) {
    val buttonInteractions = remember { MutableInteractionSource() }
    val panelInteractions = remember { MutableInteractionSource() }
    val sliderInteractions = remember { MutableInteractionSource() }
    val buttonHovered by buttonInteractions.collectIsHoveredAsState()
    val panelHovered by panelInteractions.collectIsHoveredAsState()
    val sliderDragged by sliderInteractions.collectIsDraggedAsState()
    var expanded by remember { mutableStateOf(false) }
    val heldOpen = buttonHovered || panelHovered || sliderDragged
    LaunchedEffect(heldOpen) {
        if (heldOpen) {
            expanded = true
        } else if (expanded) {
            delay(220)
            expanded = false
        }
    }

    val dispatch by rememberUpdatedState(onAction)
    val volumeScroll = Modifier.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.type != PointerEventType.Scroll) continue
                val wheel = event.changes.firstOrNull { !it.isConsumed && it.scrollDelta.y != 0f } ?: continue
                wheel.consume()
                dispatch(PlaybackAction.AdjustVolume(-wheel.scrollDelta.y * .01f))
            }
        }
    }
    val level = state.audibleVolume
    val icon = when {
        level == 0f -> Res.drawable.lucide_volume_x
        level >= .8f -> Res.drawable.lucide_volume_4
        level >= .6f -> Res.drawable.lucide_volume_3
        level >= .4f -> Res.drawable.lucide_volume_2
        level >= .2f -> Res.drawable.lucide_volume_1
        else -> Res.drawable.lucide_volume
    }
    val colors = MaterialTheme.colorScheme
    Box(Modifier.hoverable(buttonInteractions).then(volumeScroll)) {
        PlaybackIconButton(
            icon = icon,
            label = if (level == 0f) "取消静音" else "静音",
            onClick = { onAction(PlaybackAction.ToggleMute) },
            animateIcon = animated,
        )
        if (expanded) {
            Popup(
                popupPositionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above, 4.dp),
                properties = PopupProperties(focusable = false, dismissOnClickOutside = false),
            ) {
                Surface(
                    modifier = Modifier.hoverable(panelInteractions).then(volumeScroll),
                    shape = RoundedCornerShape(12.dp),
                    color = colors.surfaceContainerHigh,
                    shadowElevation = 4.dp,
                ) {
                    Column(
                        modifier = Modifier.width(48.dp).padding(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("${(level * 100).roundToInt()}%", style = MaterialTheme.typography.labelSmall)
                        val slider = remember { SliderState(level) }
                        val sliderColors = PlaybackSliderColors()
                        SideEffect {
                            slider.value = level
                            slider.onValueChange = { onAction(PlaybackAction.SetVolume(it)) }
                        }
                        VerticalSlider(
                            state = slider,
                            modifier = Modifier.height(108.dp).semantics { contentDescription = "音量" },
                            reverseDirection = true,
                            interactionSource = sliderInteractions,
                            colors = sliderColors,
                            thumb = { Spacer(Modifier.width(22.dp).height(4.dp)) },
                            track = { sliderState ->
                                val displayedLevel by animateFloatAsState(
                                    targetValue = sliderState.value,
                                    animationSpec = if (animated) spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = if (sliderDragged) Spring.StiffnessHigh else Spring.StiffnessMediumLow,
                                    ) else snap(),
                                    visibilityThreshold = .0005f,
                                    label = "Volume slider feedback",
                                )
                                Canvas(Modifier.width(22.dp).fillMaxHeight()) {
                                    val trackWidth = 5.dp.toPx()
                                    val trackStart = Offset((size.width - trackWidth) / 2, 0f)
                                    val trackSize = Size(trackWidth, size.height)
                                    val trackCorners = CornerRadius(trackWidth / 2)
                                    val thumbY = (1f - displayedLevel.coerceIn(0f, 1f)) * size.height
                                    drawRoundRect(colors.primaryContainer, trackStart, trackSize, trackCorners)
                                    clipRect(top = thumbY) {
                                        drawRoundRect(colors.primary, trackStart, trackSize, trackCorners)
                                    }
                                    val thumbHeight = 4.dp.toPx()
                                    drawRoundRect(
                                        colors.primary,
                                        topLeft = Offset(0f, thumbY - thumbHeight / 2),
                                        size = Size(size.width, thumbHeight),
                                        cornerRadius = CornerRadius(thumbHeight / 2),
                                    )
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PlaybackQualityButton(
    quality: PlaybackQuality,
    loadedQuality: PlaybackQuality?,
    onSelect: (PlaybackQuality) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val label = if (loadedQuality != null && loadedQuality != quality) {
        "音质：${loadedQuality.label}（首选 ${quality.label}）"
    } else "音质：${quality.label}"
    Box {
        PlaybackTooltip(label, enabled = !expanded) {
            PlaybackIconButton(
                icon = Res.drawable.lucide_audio_lines,
                label = label,
                onClick = { expanded = true },
                active = expanded,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            offset = DpOffset(0.dp, (-24).dp),
            modifier = Modifier.heightIn(max = 320.dp),
            shape = RoundedCornerShape(14.dp),
            containerColor = colors.surfaceContainerHigh,
        ) {
            for (option in PlaybackQuality.entries) {
                val selectedQuality = option == quality
                DropdownMenuItem(
                    text = {
                        Text(
                            option.label,
                            color = if (selectedQuality) colors.onPrimaryContainer else colors.onSurface,
                        )
                    },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                    modifier = Modifier
                        .then(if (selectedQuality) Modifier.background(colors.primaryContainer) else Modifier)
                        .semantics { selected = selectedQuality },
                )
            }
        }
    }
}

@Composable
internal fun PlaybackQueue(state: PlaybackState, onAction: (PlaybackAction) -> Unit, songs: NeteaseSongs?) {
    var expanded by remember { mutableStateOf(false) }
    val window = LocalWindowInfo.current.containerSize
    val panelWidth = with(LocalDensity.current) { (window.width.toDp() - 24.dp).coerceIn(240.dp, 380.dp) }
    val available = with(LocalDensity.current) { (window.height.toDp() - 160.dp).coerceIn(148.dp, 442.dp) }
    val panelHeight = minOf(available, 76.dp + 60.dp * state.queue.size.coerceIn(1, 6))
    val colors = MaterialTheme.colorScheme
    Box {
        val label = "播放队列"
        PlaybackTooltip(label, enabled = !expanded) {
            PlaybackIconButton(
                icon = Res.drawable.lucide_list_music,
                label = label,
                onClick = { expanded = true },
                active = expanded,
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            offset = DpOffset(0.dp, (-16).dp),
            shape = RoundedCornerShape(16.dp),
            containerColor = colors.surfaceContainerHigh,
        ) {
            // Bound the lazy list inside the menu's intrinsically measured scroll container.
            Box(Modifier.size(panelWidth, panelHeight).padding(horizontal = 10.dp)) {
                NowPlayingQueue(
                    queue = state.queue,
                    songs = songs,
                    currentIndex = state.currentIndex,
                    nextTrackId = state.nextTrackId,
                    playing = state.playing,
                    onAction = onAction,
                    onClose = { expanded = false },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
