package cn.amsakayuri.music.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt

@Composable
internal fun SettingsSection(
    title: String,
    color: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = color) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
internal fun SettingSlider(
    label: String, value: Int, range: IntRange, suffix: String, increment: Int = 1, change: (Int) -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    val dragged by interactions.collectIsDraggedAsState()
    val hovered by interactions.collectIsHoveredAsState()
    val focused by interactions.collectIsFocusedAsState()
    val colors = MaterialTheme.colorScheme
    val fraction = (value - range.first).toFloat() / (range.last - range.first)
    val displayedPosition by animateFloatAsState(
        targetValue = fraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = if (dragged) Spring.StiffnessMedium else Spring.StiffnessMediumLow,
            visibilityThreshold = 0.001f,
        ),
        label = "Settings slider position",
    )
    val emphasis by animateFloatAsState(
        targetValue = if (dragged) 1f else if (hovered || focused) .65f else 0f,
        animationSpec = tween(140),
        label = "Settings slider engagement",
    )
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label)
            Text("$value$suffix", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { change(((it / increment).roundToInt() * increment).coerceIn(range)) },
            modifier = Modifier.hoverable(interactions).semantics { contentDescription = label },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            interactionSource = interactions,
            thumb = { Spacer(Modifier.height(34.dp)) },
            track = {
                Canvas(Modifier.fillMaxWidth().height(34.dp)) {
                    scale(scaleX = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f, scaleY = 1f) {
                        val trackHeight = (12f + 2f * emphasis).dp.toPx()
                        val handleWidth = (3f + emphasis).dp.toPx()
                        val handleHeight = (28f + 5f * emphasis).dp.toPx()
                        val handleX = handleWidth / 2 + (size.width - handleWidth).coerceAtLeast(0f) *
                            displayedPosition.coerceIn(0f, 1f)
                        val gap = 6.dp.toPx() + handleWidth / 2
                        val activeWidth = (handleX - gap).coerceAtLeast(0f)
                        val inactiveStart = (handleX + gap).coerceAtMost(size.width)
                        val top = center.y - trackHeight / 2
                        val corners = CornerRadius(trackHeight / 2)
                        if (activeWidth > 0f) {
                            drawRoundRect(colors.primary, Offset(0f, top), Size(activeWidth, trackHeight), corners)
                        }
                        if (inactiveStart < size.width) {
                            drawRoundRect(colors.secondaryContainer, Offset(inactiveStart, top),
                                Size(size.width - inactiveStart, trackHeight), corners)
                        }
                        if (emphasis > 0f) {
                            drawRoundRect(
                                colors.primary.copy(alpha = .14f * emphasis),
                                Offset(handleX - 5.dp.toPx(), center.y - handleHeight / 2),
                                Size(10.dp.toPx(), handleHeight),
                                CornerRadius(5.dp.toPx()),
                            )
                        }
                        drawRoundRect(colors.primary, Offset(handleX - handleWidth / 2, center.y - handleHeight / 2),
                            Size(handleWidth, handleHeight), CornerRadius(handleWidth / 2))
                    }
                }
            },
        )
    }
}

@Composable
internal fun <T : Any> SettingChoice(label: String, value: T, choices: List<T>, name: (T) -> String, change: (T) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        FloatingSelect(label, value, choices.map { SelectOption(it, name(it)) }, change, Modifier.width(166.dp))
    }
}

@Composable
internal fun SettingSwitch(label: String, checked: Boolean, change: (Boolean) -> Unit) {
    val interactions = remember { MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val hovered by interactions.collectIsHoveredAsState()
    val focused by interactions.collectIsFocusedAsState()
    val colors = SwitchDefaults.colors()
    val thumbPosition by animateFloatAsState(if (checked) 1f else 0f, settingsMotion(), label = "Switch thumb position")
    val thumbRadius by animateFloatAsState(
        if (checked) (if (pressed) 10f else 11f) else (if (pressed) 9f else 8f),
        settingsMotion(), label = "Switch thumb size",
    )
    val trackColor by animateColorAsState(
        if (checked) colors.checkedTrackColor else colors.uncheckedTrackColor,
        settingsMotion(), label = "Switch track color",
    )
    val thumbColor by animateColorAsState(
        if (checked) colors.checkedThumbColor else colors.uncheckedThumbColor,
        settingsMotion(), label = "Switch thumb color",
    )
    val outlineAlpha by animateFloatAsState(
        if (checked) 0f else 1f, settingsMotion(), label = "Switch outline",
    )
    val feedback by animateFloatAsState(
        if (pressed) .15f else if (focused) .12f else if (hovered) .07f else 0f,
        settingsMotion(), label = "Switch interaction",
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Box(
            Modifier.minimumInteractiveComponentSize()
                .toggleable(checked, role = Role.Switch, interactionSource = interactions, indication = null, onValueChange = change)
                .hoverable(interactions)
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.size(52.dp, 32.dp)) {
                val radius = size.height / 2f
                val stroke = 2.dp.toPx()
                val inset = stroke / 2f
                val travel = size.width - 2f * radius
                val position = if (layoutDirection == LayoutDirection.Rtl) 1f - thumbPosition else thumbPosition
                val thumbCenter = Offset(radius + travel * position, center.y)
                drawRoundRect(trackColor, cornerRadius = CornerRadius(radius))
                if (outlineAlpha > 0f) {
                    drawRoundRect(
                        colors.uncheckedBorderColor, Offset(inset, inset), Size(size.width - stroke, size.height - stroke),
                        CornerRadius(radius - inset), alpha = outlineAlpha, style = Stroke(stroke),
                    )
                }
                drawCircle(thumbColor.copy(alpha = feedback), 15.dp.toPx(), thumbCenter)
                drawCircle(thumbColor, thumbRadius.dp.toPx(), thumbCenter)
            }
        }
    }
}

private fun <T> settingsMotion() = spring<T>(
    dampingRatio = Spring.DampingRatioNoBouncy,
    stiffness = Spring.StiffnessMediumLow,
)
