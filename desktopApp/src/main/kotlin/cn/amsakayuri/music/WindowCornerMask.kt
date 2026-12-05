package cn.amsakayuri.music

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

@Composable
internal fun WindowCornerMask(rounded: Boolean, content: @Composable () -> Unit) {
    val mask = if (rounded) {
        Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithCache {
                val bounds = Rect(Offset.Zero, size)
                val radius = 12.dp.toPx().coerceAtMost(size.minDimension / 2)
                val corners = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(bounds)
                    addRoundRect(RoundRect(bounds, CornerRadius(radius)))
                }
                onDrawWithContent {
                    drawContent()
                    // Apply the edge coverage once to the composed window, including overlapping surfaces.
                    drawPath(corners, Color.Black, blendMode = BlendMode.DstOut)
                }
            }
    } else Modifier
    Box(Modifier.fillMaxSize().then(mask)) { content() }
}
