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
import androidx.compose.ui.graphics.luminance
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

internal data class BackdropPalette(val main: Color, val accent: Color, val highlight: Color)

@Composable
internal fun rememberBackdropPalette(artwork: ImageBitmap?, fallbackMain: Color): BackdropPalette {
    val colors = MaterialTheme.colorScheme
    val fallback = BackdropPalette(fallbackMain, lerp(colors.primary, colors.secondary, .48f), colors.secondary)
    return produceState(fallback, artwork, fallback) {
        value = if (artwork == null) fallback else withContext(Dispatchers.Default) { extractPalette(artwork, fallback) }
    }.value
}

@Composable
internal fun NowPlayingBackground(
    artwork: ImageBitmap?,
    settings: NowPlayingPreferences,
    playing: Boolean,
    palette: BackdropPalette,
    energy: () -> Float,
) {
    val baseShade = MaterialTheme.colorScheme.surfaceContainerLowest
    val easing = tween<Color>(if (settings.animated) 1000 else 0)
    val gradient = settings.backdrop == PlayingBackdrop.Gradient
    val tones = remember(palette, gradient, baseShade) {
        if (gradient) palette.copy(
            main = palette.main.limitBrightness(baseShade),
            accent = palette.accent.limitBrightness(baseShade),
            highlight = palette.highlight.limitBrightness(baseShade),
        ) else palette
    }
    val main by animateColorAsState(tones.main, easing)
    val accent by animateColorAsState(tones.accent, easing)
    val highlight by animateColorAsState(tones.highlight, easing)
    val shade = (settings.darkness / 100f).coerceIn(.30f, .86f)
    var phase by remember { mutableFloatStateOf(0f) }
    val moves = when (settings.backdrop) {
        PlayingBackdrop.Gradient, PlayingBackdrop.Fluid, PlayingBackdrop.Audio -> true
        else -> false
    }
    LaunchedEffect(settings.backdrop, settings.animated, playing, settings.fps, settings.animationSpeed) {
        if (!moves || !settings.animated || !playing) return@LaunchedEffect
        val step = 1000L / settings.fps.coerceIn(12, 60)
        // One slow orbit in 32 seconds at normal speed. Keep the audio mode more responsive.
        val period = if (settings.backdrop == PlayingBackdrop.Audio) 12_000f else 32_000f
        while (true) {
            delay(step)
            phase = (phase + step * settings.animationSpeed / 100f * (2 * PI).toFloat() / period) % (2 * PI).toFloat()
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
                // Keep the lyric side darker, with the strongest colour behind the cover.
                val lower = if (gradient) lerp(highlight, baseShade, shade + .12f) else baseShade
                drawRect(Brush.linearGradient(
                    listOf(first, lower, baseShade),
                    start = Offset(size.width * (.12f + .14f * cos(angle)), 0f),
                    end = Offset(size.width * .88f, size.height * (.86f + .14f * sin(angle))),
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
                    val center = Offset(size.width * (.34f + .24f * sin(angle)), size.height * (.54f + .28f * cos(angle)))
                    drawRect(Brush.radialGradient(
                        listOf(second, second.copy(alpha = 0f)), center, max(size.width, size.height) * .66f,
                    ))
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
    val ranked = bins.values.sortedByDescending { it.second }.map { it.first }
    val main = ranked.firstOrNull() ?: return fallback
    val accent = ranked.firstOrNull { it.distanceTo(main) > .42f } ?: lerp(main, fallback.accent, .5f)
    val highlight = ranked.firstOrNull { it.distanceTo(main) > .42f && it.distanceTo(accent) > .42f }
        ?: lerp(main, accent, .5f)
    return BackdropPalette(main, accent, highlight)
}

private fun Color.distanceTo(other: Color) =
    abs(red - other.red) + abs(green - other.green) + abs(blue - other.blue)

// Soften bright album whites before applying the user's darkness setting.
private fun Color.limitBrightness(base: Color): Color {
    val amount = ((luminance() - .25f) * .62f).coerceIn(0f, .5f)
    return lerp(this, base, amount)
}
