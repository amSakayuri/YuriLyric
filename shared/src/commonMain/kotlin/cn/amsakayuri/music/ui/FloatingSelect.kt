package cn.amsakayuri.music.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.flow.first
import org.jetbrains.compose.resources.painterResource
import yurilyric.shared.generated.resources.Res
import yurilyric.shared.generated.resources.lucide_check
import yurilyric.shared.generated.resources.lucide_chevron_right
import kotlin.math.roundToInt

internal data class SelectOption<T : Any>(val value: T, val label: String, val enabled: Boolean = true)

private val OptionHeight = 38.dp
private val PanelInset = 4.dp
private val PanelGap = 5.dp
private val ShadowInset = 8.dp
private val SelectShape = RoundedCornerShape(11.dp)

@Composable
internal fun <T : Any> FloatingSelect(
    label: String,
    value: T?,
    options: List<SelectOption<T>>,
    onChange: (T) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "请选择",
    enabled: Boolean = true,
    minPanelWidth: Dp = Dp.Unspecified,
) {
    val available = enabled && options.any { it.enabled }
    val selectedIndex = options.indexOfFirst { it.value == value }
    val open = remember { MutableTransitionState(false) }
    val expanded = open.targetState
    val transition = rememberTransition(open, label = "Select")
    val progress by transition.animateFloat(
        transitionSpec = {
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium,
                visibilityThreshold = .003f)
        },
        label = "Select reveal",
    ) { if (it) 1f else 0f }
    var cursor by remember { mutableStateOf(-1) }
    var keyboardNavigation by remember { mutableStateOf(false) }
    var restoreFocus by remember { mutableStateOf(false) }
    var anchorSize by remember { mutableStateOf(IntSize.Zero) }
    var anchorTop by remember { mutableStateOf(0) }
    val triggerFocus = remember { FocusRequester() }
    val panelFocus = remember { FocusRequester() }
    val triggerInteractions = remember { MutableInteractionSource() }
    val hovered by triggerInteractions.collectIsHoveredAsState()
    val focused by triggerInteractions.collectIsFocusedAsState()
    val pressed by triggerInteractions.collectIsPressedAsState()
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val windowSize = LocalWindowInfo.current.containerSize
    val selectedLabel = options.getOrNull(selectedIndex)?.label
    val fill by animateColorAsState(
        when {
            !available -> colors.surfaceContainerLow
            pressed -> colors.surfaceContainerHighest
            hovered || expanded -> colors.surfaceContainerHigh
            else -> colors.surfaceContainerLow
        },
        tween(135),
    )
    val outline by animateColorAsState(
        if (available && (focused || expanded)) colors.primary else colors.outlineVariant.copy(alpha = .7f),
        tween(135),
    )
    val arrowTint by animateColorAsState(
        when {
            !available -> colors.onSurfaceVariant.copy(alpha = .38f)
            expanded || focused -> colors.primary
            else -> colors.onSurfaceVariant
        },
        tween(135),
    )

    fun show(fromEnd: Boolean = false) {
        val selected = selectedIndex.takeIf { options.getOrNull(it)?.enabled == true }
        cursor = selected ?: if (fromEnd) options.indexOfLast { it.enabled } else options.indexOfFirst { it.enabled }
        keyboardNavigation = false
        restoreFocus = false
        open.targetState = true
    }

    fun dismiss(returnFocus: Boolean) {
        if (!open.targetState) return
        restoreFocus = returnFocus
        open.targetState = false
    }

    fun pick(index: Int) {
        if (!available || !open.targetState) return
        val option = options.getOrNull(index)?.takeIf { it.enabled } ?: return
        dismiss(returnFocus = true)
        if (option.value != value) onChange(option.value)
    }

    LaunchedEffect(available) { if (!available) dismiss(returnFocus = false) }
    LaunchedEffect(expanded) {
        if (!expanded && restoreFocus) {
            restoreFocus = false
            if (available) triggerFocus.requestFocus()
        }
    }

    Box(modifier.width(IntrinsicSize.Min), propagateMinConstraints = true) {
        Row(
            Modifier
                .widthIn(min = 128.dp)
                .heightIn(min = 40.dp)
                .onGloballyPositioned {
                    anchorSize = it.size
                    anchorTop = it.boundsInWindow(clipBounds = false).top.roundToInt()
                }
                .background(fill, SelectShape)
                .border(1.dp, outline, SelectShape)
                .clip(SelectShape)
                .focusRequester(triggerFocus)
                .onPreviewKeyEvent { event ->
                    if (!available || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.DirectionDown, Key.DirectionUp -> {
                            show(fromEnd = event.key == Key.DirectionUp)
                            true
                        }
                        else -> false
                    }
                }
                .clickable(
                    interactionSource = triggerInteractions,
                    indication = null,
                    enabled = available,
                    role = Role.DropdownList,
                    onClick = { if (expanded) dismiss(returnFocus = true) else show() },
                )
                .semantics {
                    contentDescription = label
                    stateDescription = "${selectedLabel ?: placeholder}，${if (expanded) "已展开" else "已收起"}"
                }
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                selectedLabel ?: placeholder,
                Modifier.weight(1f),
                color = when {
                    !available -> colors.onSurface.copy(alpha = .38f)
                    selectedLabel == null -> colors.onSurfaceVariant
                    expanded -> colors.primary
                    else -> colors.onSurface
                },
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                painterResource(Res.drawable.lucide_chevron_right), null,
                Modifier.size(16.dp).graphicsLayer { rotationZ = 90f + progress * 180f },
                tint = arrowTint,
            )
        }

        if (anchorSize.width > 0 && (expanded || !open.isIdle)) {
            val preferredHeight = OptionHeight * options.size.coerceAtMost(6) + PanelInset * 2
            val position = with(density) {
                SelectPosition(PanelGap.roundToPx(), ShadowInset.roundToPx(), preferredHeight.roundToPx())
            }
            val roomAbove = anchorTop - position.gap - position.inset
            val roomBelow = windowSize.height - anchorTop - anchorSize.height - position.gap - position.inset
            val above = windowSize.height > 0 && position.opensAbove(roomAbove, roomBelow)
            val height = with(density) {
                if (windowSize.height > 0) preferredHeight.coerceAtMost(
                    (if (above) roomAbove else roomBelow).coerceAtLeast(1).toDp(),
                ) else preferredHeight
            }
            val width = with(density) {
                val preferred = maxOf(anchorSize.width, if (minPanelWidth.isSpecified) minPanelWidth.roundToPx() else 0)
                if (windowSize.width > 0) minOf(preferred, (windowSize.width - position.inset * 2).coerceAtLeast(1)).toDp()
                else preferred.toDp()
            }
            val listState = rememberLazyListState()
            LaunchedEffect(expanded, cursor, options) {
                if (!expanded || cursor !in options.indices) return@LaunchedEffect
                snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it > 0 }
                val layout = listState.layoutInfo
                val item = layout.visibleItemsInfo.firstOrNull { it.index == cursor }
                if (item == null || item.offset < layout.viewportStartOffset ||
                    item.offset + item.size > layout.viewportEndOffset
                ) listState.scrollToItem(cursor)
            }
            Popup(
                popupPositionProvider = position,
                onDismissRequest = { dismiss(returnFocus = false) },
                properties = PopupProperties(
                    focusable = expanded,
                    dismissOnBackPress = false,
                    dismissOnClickOutside = expanded,
                ),
            ) {
                LaunchedEffect(expanded) { if (expanded) panelFocus.requestFocus() }
                Box(
                    Modifier.graphicsLayer {
                        val remaining = 1f - progress
                        alpha = progress
                        translationY = 6.dp.toPx() * remaining * if (above) 1f else -1f
                        scaleX = 1f - .025f * remaining
                        scaleY = 1f - .035f * remaining
                        transformOrigin = TransformOrigin(.5f, if (above) 1f else 0f)
                    }
                        .padding(ShadowInset)
                        .then(if (expanded) Modifier else Modifier.clearAndSetSemantics {})
                        .focusRequester(panelFocus)
                        .onPreviewKeyEvent { event ->
                            val key = event.key
                            when (key) {
                                Key.DirectionDown, Key.DirectionUp, Key.Enter, Key.NumPadEnter, Key.Spacebar, Key.Escape -> {
                                    if (expanded && event.type == KeyEventType.KeyDown) when (key) {
                                        Key.Escape -> dismiss(returnFocus = true)
                                        Key.Enter, Key.NumPadEnter, Key.Spacebar -> pick(cursor)
                                        else -> {
                                            val current = cursor.coerceIn(-1, options.lastIndex)
                                            val candidates = if (key == Key.DirectionDown) {
                                                current + 1..options.lastIndex
                                            } else {
                                                (if (current < 0) options.size else current) - 1 downTo 0
                                            }
                                            cursor = candidates.firstOrNull { options[it].enabled } ?: cursor
                                            keyboardNavigation = true
                                        }
                                    }
                                    true
                                }
                                else -> false
                            }
                        }
                        .focusable(enabled = expanded),
                ) {
                    Surface(
                        shape = SelectShape,
                        color = colors.surfaceContainer,
                        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = .7f)),
                        shadowElevation = 5.dp,
                    ) {
                        LazyColumn(
                            modifier = Modifier.width(width).heightIn(max = height).selectableGroup(),
                            state = listState,
                            contentPadding = PaddingValues(PanelInset),
                        ) {
                            itemsIndexed(options, key = { _, option -> option.value }) { index, option ->
                                FloatingSelectRow(option, index == selectedIndex, keyboardNavigation && index == cursor, expanded) {
                                    pick(index)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingSelectRow(
    option: SelectOption<*>,
    selected: Boolean,
    highlighted: Boolean,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val focused by interactions.collectIsFocusedAsState()
    val pressed by interactions.collectIsPressedAsState()
    val fill by animateColorAsState(
        when {
            !option.enabled -> Color.Transparent
            pressed -> colors.secondaryContainer
            hovered || highlighted || focused -> colors.surfaceContainerHighest
            else -> Color.Transparent
        },
        tween(115),
    )
    val foreground by animateColorAsState(
        when {
            !option.enabled -> colors.onSurface.copy(alpha = .38f)
            selected -> colors.primary
            else -> colors.onSurface
        },
        tween(115),
    )
    val checkProgress by animateFloatAsState(if (selected) 1f else 0f, tween(135), label = "Selected option")
    Row(
        Modifier.fillMaxWidth().height(OptionHeight)
            .clip(RoundedCornerShape(7.dp)).background(fill)
            .selectable(selected, interactions, indication = null, enabled = option.enabled && expanded,
                role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(option.label, Modifier.weight(1f), color = foreground, style = MaterialTheme.typography.bodyMedium,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(
            painterResource(Res.drawable.lucide_check), null,
            Modifier.size(15.dp).graphicsLayer {
                alpha = checkProgress
                scaleX = .8f + .2f * checkProgress
                scaleY = scaleX
            },
            tint = foreground,
        )
    }
}

private data class SelectPosition(val gap: Int, val inset: Int, val preferredHeight: Int) : PopupPositionProvider {
    fun opensAbove(above: Int, below: Int): Boolean = below < preferredHeight && above > below

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val above = anchorBounds.top - gap - inset
        val below = windowSize.height - anchorBounds.bottom - gap - inset
        val x = if (layoutDirection == LayoutDirection.Ltr) anchorBounds.left - inset
            else anchorBounds.right + inset - popupContentSize.width
        val y = if (opensAbove(above, below)) anchorBounds.top - gap + inset - popupContentSize.height
            else anchorBounds.bottom + gap - inset
        return IntOffset(
            x.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
            y.coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0)),
        )
    }
}
