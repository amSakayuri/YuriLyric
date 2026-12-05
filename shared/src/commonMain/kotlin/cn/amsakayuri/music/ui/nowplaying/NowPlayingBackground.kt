package cn.amsakayuri.music.ui.nowplaying

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import cn.amsakayuri.music.ui.themeColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

private data class BackdropPalette(val main: Color, val accent: Color)

@Composable
internal fun NowPlayingBackground(
    artwork: ImageBitmap?,
    settings: NowPlayingPreferences,
    playing: Boolean,
    fallbackMain: Color,
    energy: () -> Float,
) {
    val colors = MaterialTheme.colorScheme
    val baseShade = colors.surfaceContainerLowest
    val fallback = BackdropPalette(fallbackMain, lerp(colors.primary, colors.secondary, .48f))
    val palette by produceState(fallback, artwork, fallback) {
        value = if (artwork == null) fallback else withContext(Dispatchers.Default) { extractPalette(artwork, fallback) }
    }
    val easing = tween<Color>(if (settings.animated) 480 else 0)
    val main by animateColorAsState(palette.main, easing)
    val accent by animateColorAsState(palette.accent, easing)
    val shade = (settings.darkness / 100f).coerceIn(.30f, .86f)
    var phase by remember { mutableFloatStateOf(0f) }
    val moves = settings.backdrop in listOf(PlayingBackdrop.Gradient, PlayingBackdrop.Fluid, PlayingBackdrop.Audio)
    LaunchedEffect(moves, settings.animated, playing, settings.fps, settings.animationSpeed) {
        if (!moves || !settings.animated || !playing) return@LaunchedEffect
        val step = 1000L / settings.fps.coerceIn(12, 60)
        while (true) {
            delay(step)
            phase = (phase + step * settings.animationSpeed / 100_000f) % (2 * PI).toFloat()
        }
    }

    Box(Modifier.fillMaxSize().clipToBounds().background(baseShade)) {
        if (settings.backdrop == PlayingBackdrop.Artwork && artwork != null) {
            Image(
                artwork, null,
                Modifier.fillMaxSize().blur(settings.blur.dp, BlurredEdgeTreatment.Rectangle),
                contentScale = ContentScale.Crop,
            )
            Box(Modifier.fillMaxSize().background(baseShade.copy(alpha = shade.coerceAtLeast(.62f))))
        } else {
            Canvas(Modifier.fillMaxSize()) {
                if (settings.backdrop == PlayingBackdrop.Solid) {
                    drawRect(lerp(themeColor(settings.solidRgb), baseShade, shade))
                    return@Canvas
                }
                val angle = phase
                val reactive = settings.backdrop == PlayingBackdrop.Audio
                val pulse = if (reactive && playing && settings.animated) energy() else 0f
                val first = lerp(main, baseShade, shade + .10f)
                val second = lerp(accent, baseShade, shade + .14f)
                drawRect(Brush.linearGradient(
                    listOf(first, baseShade),
                    start = Offset(size.width * (.16f + .10f * cos(angle)), 0f),
                    end = Offset(size.width, size.height),
                ))
                if (settings.backdrop == PlayingBackdrop.Fluid || reactive) {
                    val radius = max(size.width, size.height)
                    val firstHeight = if (reactive) .49f else .22f
                    val firstCenter = Offset(size.width * (.28f + .17f * cos(angle)), size.height * (firstHeight + .14f * sin(angle)))
                    val secondCenter = Offset(size.width * (.75f + .16f * sin(angle)), size.height * (.66f + .15f * cos(angle)))
                    drawRect(Brush.radialGradient(listOf(second.copy(alpha = .85f), Color.Transparent), secondCenter, radius * (.56f + .14f * pulse)))
                    val glow = lerp(first, main, (if (reactive) .09f else 0f) + pulse * .43f)
                    drawRect(Brush.radialGradient(listOf(glow.copy(alpha = .88f), Color.Transparent), firstCenter, radius * (.43f + .18f * pulse)))
                } else {
                    drawRect(Brush.radialGradient(listOf(second.copy(alpha = .74f), Color.Transparent),
                        Offset(size.width * (.88f + .10f * sin(angle)), size.height * .1f), max(size.width, size.height) * .78f))
                }
            }
        }
    }
}

private fun extractPalette(artwork: ImageBitmap, fallback: BackdropPalette): BackdropPalette {
    val pixels = artwork.toPixelMap()
    val bins = mutableMapOf<Int, Pair<Color, Float>>()
    val xStep = (artwork.width / 30).coerceAtLeast(1)
    val yStep = (artwork.height / 30).coerceAtLeast(1)
    for (y in 0 until artwork.height step yStep) {
        for (x in 0 until artwork.width step xStep) {
            val color = pixels[x, y]
            if (color.alpha < .6f) continue
            val high = maxOf(color.red, color.green, color.blue)
            val low = minOf(color.red, color.green, color.blue)
            if (high < .13f) continue
            val key = (color.red * 5).toInt() * 36 + (color.green * 5).toInt() * 6 + (color.blue * 5).toInt()
            val score = .12f + (high - low) * (1f - abs(high - .67f))
            bins[key] = color to (score + (bins[key]?.second ?: 0f))
        }
    }
    val ranked = bins.values.sortedByDescending { it.second }
    val main = ranked.firstOrNull()?.first ?: return fallback
    val accent = ranked.drop(1).firstOrNull {
        val color = it.first
        abs(color.red - main.red) + abs(color.green - main.green) + abs(color.blue - main.blue) > .42f
    }?.first ?: lerp(main, fallback.accent, .5f)
    return BackdropPalette(main, accent)
}
