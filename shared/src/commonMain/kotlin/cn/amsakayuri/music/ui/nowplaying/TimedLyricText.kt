package cn.amsakayuri.music.ui.nowplaying

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cn.amsakayuri.music.account.SyncedLyricLine
import cn.amsakayuri.music.account.SyncedLyricWord
import kotlin.math.exp

// Only infer a sweep when the line has a known end. Never replace source timings.
internal fun List<SyncedLyricLine>.withEstimatedTiming(enabled: Boolean): List<SyncedLyricLine> {
    if (!enabled) return this
    return mapIndexed { index, line ->
        if (line.words.isNotEmpty() || line.text.isBlank()) return@mapIndexed line
        val next = getOrNull(index + 1)?.startMs
        val duration = line.durationMs.takeIf { it > 0 } ?: next?.minus(line.startMs) ?: 0L
        if (duration <= 0) line else line.copy(words = listOf(SyncedLyricWord(line.startMs, duration, line.text)))
    }
}

internal data class WordFragment(
    val row: Int, val left: Float, val right: Float, val start: Double, val end: Double,
) {
    // A critically damped rise independent of syllable duration. Fast words can overlap.
    fun liftFraction(time: Long): Float {
        val elapsed = time - start
        if (elapsed <= 0) return 0f
        if (elapsed >= 360) return 1f
        val t = elapsed / 60.0
        return ((1 - (1 + t) * exp(-t)) / (1 - 7 * exp(-6.0))).toFloat()
    }

    fun progress(time: Long): Float = when {
        time < start -> 0f
        time >= end -> 1f
        else -> ((time - start) / (end - start)).toFloat()
    }
}

// Split wrapped words by rendered width, keeping spaces and punctuation in the original layout.
internal fun TextLayoutResult.wordFragments(words: List<SyncedLyricWord>): List<WordFragment> {
    val text = layoutInput.text.text
    val fragments = mutableListOf<WordFragment>()
    var cursor = 0
    for (word in words) {
        if (word.text.isBlank()) continue
        val start = text.indexOf(word.text, cursor)
        if (start < 0) return emptyList()
        cursor = start + word.text.length
        val first = getLineForOffset(start)
        val last = getLineForOffset(cursor - 1)
        val pieces = (first..last).mapNotNull { row ->
            val from = maxOf(start, getLineStart(row))
            val to = minOf(cursor, getLineEnd(row, visibleEnd = true))
            if (to <= from) return@mapNotNull null
            val left = getBoundingBox(from).left
            val right = getBoundingBox(to - 1).right
            if (right <= left) return@mapNotNull null
            Triple(row, left, right)
        }
        val width = pieces.sumOf { (_, left, right) -> (right - left).toDouble() }
        var elapsed = 0.0
        for ((row, left, right) in pieces) {
            val begin = word.startMs + elapsed
            elapsed += word.durationMs.coerceAtLeast(0) * (right - left).toDouble() / width
            fragments += WordFragment(row, left, right, begin, word.startMs + elapsed)
        }
    }
    return fragments
}

@Composable
internal fun TimedLyricText(
    line: SyncedLyricLine,
    position: (() -> Long)?,
    color: Color,
    style: TextStyle,
    alignment: TextAlign,
    lift: Boolean,
) {
    if (position == null || line.words.isEmpty()) {
        Text(line.text, Modifier.fillMaxWidth(), color = color, style = style, textAlign = alignment)
        return
    }
    var layout by remember(line.text) { mutableStateOf<TextLayoutResult?>(null) }
    val modifier = Modifier.fillMaxWidth().graphicsLayer {
        compositingStrategy = CompositingStrategy.Offscreen
    }.drawWithCache {
        val result = layout
        val parts = result?.wordFragments(line.words).orEmpty()
        val edge = 8.dp.toPx()
        val amplitude = 1.6.dp.toPx()
        val rows = if (lift && line.words.size > 1) parts.groupBy { it.row } else emptyMap()
        val dim = Color.Black.copy(alpha = .46f)
        onDrawWithContent {
            if (result == null || parts.isEmpty()) {
                drawContent()
                return@onDrawWithContent
            }
            // Read the clock only during drawing, without re-laying out the paragraph per frame.
            val time = position()
            val part = parts.lastOrNull { it.start <= time } ?: parts.first()
            val progress = part.progress(time)
            val top = result.getLineTop(part.row)
            val bottom = result.getLineBottom(part.row)
            if (rows.isEmpty() || time <= parts.first().start) {
                drawContent()
            } else {
                // Merge settled words into one draw per row, including after a backward seek.
                for (row in 0 until result.lineCount) {
                    val rowTop = result.getLineTop(row)
                    val rowBottom = result.getLineBottom(row)
                    val words = rows[row].orEmpty()
                    var left = 0f
                    for (index in words.indices) {
                        val word = words[index]
                        val fraction = word.liftFraction(time)
                        if (fraction == 0f) break
                        if (fraction == 1f && words.getOrNull(index + 1)?.liftFraction(time) == 1f) continue
                        val right = words.getOrNull(index + 1)?.left ?: size.width
                        clipRect(left, rowTop, right, rowBottom) {
                            translate(top = -amplitude * fraction) { this@onDrawWithContent.drawContent() }
                        }
                        left = right
                    }
                    if (left < size.width) {
                        clipRect(left, rowTop, size.width, rowBottom) { this@onDrawWithContent.drawContent() }
                    }
                }
            }
            if (time < parts.first().start) {
                drawRect(dim, blendMode = BlendMode.DstIn)
            } else if (time < parts.last().end) {
                val x = part.left + (part.right - part.left) * progress
                val mask = Brush.horizontalGradient(listOf(Color.Black, dim), x - edge, x + edge)
                drawRect(mask, Offset(0f, top), Size(size.width, bottom - top), blendMode = BlendMode.DstIn)
                if (bottom < size.height) {
                    drawRect(dim, Offset(0f, bottom), Size(size.width, size.height - bottom), blendMode = BlendMode.DstIn)
                }
            }
        }
    }
    Text(line.text, modifier, color = color, style = style, textAlign = alignment, onTextLayout = { layout = it })
}
