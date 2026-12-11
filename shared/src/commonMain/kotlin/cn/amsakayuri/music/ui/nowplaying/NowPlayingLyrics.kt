package cn.amsakayuri.music.ui.nowplaying

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.amsakayuri.music.account.LyricVoice
import cn.amsakayuri.music.account.SyncedLyricLine
import cn.amsakayuri.music.account.NeteaseSongs
import cn.amsakayuri.music.account.SyncedLyricWord
import cn.amsakayuri.music.ui.themeColor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlin.math.abs
import org.jetbrains.compose.resources.Font
import yurilyric.shared.generated.resources.Res
import yurilyric.shared.generated.resources.lxgw_wen_kai_mono_regular
import yurilyric.shared.generated.resources.noto_serif_cjk_sc_regular

internal sealed interface LyricResult {
    data object Loading : LyricResult
    data object Failed : LyricResult
    data class Ready(val lines: List<SyncedLyricLine>) : LyricResult
}

@Composable
internal fun rememberTrackLyrics(trackId: Long?, songs: NeteaseSongs?, retry: Int): LyricResult {
    if (trackId == null || songs == null) return LyricResult.Ready(emptyList())
    return key(trackId, songs) {
        produceState<LyricResult>(LyricResult.Loading, retry) {
            value = LyricResult.Loading
            value = try {
                LyricResult.Ready(songs.loadLyrics(trackId))
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                LyricResult.Failed
            }
        }.value
    }
}

private val previewLyrics = listOf(
    SyncedLyricLine(
        startMs = 0,
        durationMs = 3_000,
        text = "微光落在肩上",
        words = listOf(SyncedLyricWord(0, 1_000, "微光"), SyncedLyricWord(1_000, 1_000, "落在"), SyncedLyricWord(2_000, 1_000, "肩上")),
        translation = "Soft light falls on my shoulders",
        romanization = "Wēiguāng luò zài jiān shàng",
        voice = LyricVoice.Lead,
    ),
    SyncedLyricLine(0, 3_000, "轻轻地", emptyList(), null, null, LyricVoice.Harmony),
    SyncedLyricLine(3_000, 3_000, "风带我去远方", emptyList(), null, null, LyricVoice.Lead),
)

@Composable
internal fun NowPlayingLyricPreview(settings: NowPlayingPreferences, modifier: Modifier = Modifier) {
    val fontFamily = lyricFontFamily(settings.typeface)
    val spacing = settings.spacing.dp
    val highlightPadding = minOf(spacing / 2, 6.dp)
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
            Text(
                "示例歌词",
                Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(verticalArrangement = Arrangement.spacedBy(spacing - highlightPadding * 2)) {
                val lines = previewLyrics.filter { settings.harmony || it.voice != LyricVoice.Harmony }
                for ((index, line) in lines.withIndex()) {
                    LyricRow(
                        line = line,
                        active = line.startMs == 0L,
                        browsing = false,
                        lineDistance = index,
                        settings = settings,
                        size = settings.fontSize,
                        fontFamily = fontFamily,
                        highlightPadding = highlightPadding,
                        position = { 1_400L },
                        seek = null,
                    )
                }
            }
        }
    }
}

@Composable
private fun lyricFontFamily(typeface: LyricTypeface): FontFamily = when (typeface) {
    LyricTypeface.Sans -> FontFamily.SansSerif
    LyricTypeface.Serif -> FontFamily(Font(Res.font.noto_serif_cjk_sc_regular))
    LyricTypeface.Mono -> FontFamily(Font(Res.font.lxgw_wen_kai_mono_regular))
}

@Composable
internal fun rememberLyricClock(playing: Boolean, fps: Int, position: () -> Long): State<Long?> {
    return produceState<Long?>(null, playing, fps, position) {
        value = null
        if (!playing) return@produceState
        var sample = Long.MIN_VALUE
        var sampleTime = 0L
        var lastFrame = 0L
        val interval = 1_000_000_000L / fps.coerceIn(12, 60)
        while (true) {
            withFrameNanos { now ->
                val latest = position()
                if (latest != sample) {
                    sample = latest
                    sampleTime = now
                }
                if (now - lastFrame >= interval * 9 / 10) {
                    value = sample + ((now - sampleTime) / 1_000_000L).coerceIn(0L, 140L)
                    lastFrame = now
                }
            }
        }
    }
}

@Composable
internal fun NowPlayingLyrics(
    result: LyricResult,
    settings: NowPlayingPreferences,
    position: () -> Long,
    seek: ((Long) -> Unit)?,
    retry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val visible = remember(result, settings.harmony) {
        (result as? LyricResult.Ready)?.lines.orEmpty().filter { settings.harmony || it.voice != LyricVoice.Harmony }
    }
    if (visible.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) {
            when (result) {
                LyricResult.Loading -> CircularProgressIndicator()
                LyricResult.Failed -> TextButton(onClick = retry) { Text("歌词加载失败，点击重试") }
                is LyricResult.Ready -> Text("暂无同步歌词", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }

    val fontFamily = lyricFontFamily(settings.typeface)
    val list = rememberLazyListState()
    val offset = settings.offsetMs.toLong()
    val current by remember(visible, offset, position) {
        derivedStateOf { activeLyricIndex(visible, position() + offset) }
    }
    var browsing by remember { mutableStateOf(false) }
    var lastScroll by remember { mutableIntStateOf(0) }
    val manualScroll = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y != 0f) {
                    browsing = true
                    lastScroll++
                }
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(lastScroll, browsing) {
        if (!browsing) return@LaunchedEffect
        delay(3200)
        while (list.isScrollInProgress) delay(80)
        browsing = false
    }
    LaunchedEffect(visible, current, browsing, settings.animated) {
        if (browsing) return@LaunchedEffect
        val index = current.coerceAtLeast(0)
        if (!settings.animated || abs(index - list.firstVisibleItemIndex) > 12) {
            list.scrollToItem(index)
        } else {
            val targetOffset = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.offset
            if (targetOffset == null) {
                list.animateScrollToItem(index)
            } else if (targetOffset != 0) {
                list.animateScrollBy(targetOffset.toFloat(), tween(durationMillis = 360, easing = LinearOutSlowInEasing))
            }
        }
    }

    BoxWithConstraints(modifier) {
        val textSize = if (maxHeight < 250.dp) (settings.fontSize * .8f).toInt() else settings.fontSize
        val spacing = settings.spacing.dp
        val highlightPadding = minOf(spacing / 2, 6.dp)
        LazyColumn(
            modifier = Modifier.fillMaxSize().nestedScroll(manualScroll).lyricEdgeFade(),
            state = list,
            contentPadding = PaddingValues(vertical = (maxHeight * .38f - highlightPadding).coerceAtLeast(0.dp)),
            verticalArrangement = Arrangement.spacedBy(spacing - highlightPadding * 2),
        ) {
            itemsIndexed(visible) { index, line ->
                val primary = visible.getOrNull(current)
                val active = index == current ||
                    (primary != null && primary.startMs == line.startMs) ||
                    (line.voice == LyricVoice.Harmony && abs(index - current) <= 2 &&
                        position() + offset in line.startMs until (line.startMs + line.durationMs))
                LyricRow(
                    line, active, browsing,
                    lineDistance = abs(index - current),
                    settings, textSize,
                    fontFamily = fontFamily,
                    highlightPadding = highlightPadding,
                    position = { position() + offset },
                    seek = seek?.let { { it((line.startMs - offset).coerceAtLeast(0)) } },
                )
            }
        }
        if (browsing) {
            TextButton(
                modifier = Modifier.align(Alignment.BottomEnd),
                onClick = { browsing = false },
            ) { Text("回到当前歌词") }
        }
    }
}

private fun Modifier.lyricEdgeFade(): Modifier = graphicsLayer {
    compositingStrategy = CompositingStrategy.Offscreen
}.drawWithContent {
    drawContent()
    if (size.height > 0f) {
        val edge = (24.dp.toPx() / size.height).coerceAtMost(.16f)
        drawRect(
            Brush.verticalGradient(0f to Color.Transparent, edge to Color.Black,
                (1f - edge) to Color.Black, 1f to Color.Transparent),
            blendMode = BlendMode.DstIn,
        )
    }
}

internal fun activeLyricIndex(lines: List<SyncedLyricLine>, timeMs: Long): Int {
    var low = 0
    var high = lines.lastIndex
    while (low <= high) {
        val middle = (low + high) ushr 1
        if (lines[middle].startMs <= timeMs) low = middle + 1 else high = middle - 1
    }
    val latest = lines.getOrNull(high) ?: return -1
    if (latest.voice != LyricVoice.Harmony) return high
    val lead = (high - 1 downTo 0).firstOrNull { lines[it].voice != LyricVoice.Harmony }
    return lead?.takeIf { timeMs < lines[it].startMs + lines[it].durationMs } ?: high
}

@Composable
private fun LyricRow(
    line: SyncedLyricLine,
    active: Boolean,
    browsing: Boolean,
    lineDistance: Int,
    settings: NowPlayingPreferences,
    size: Int,
    fontFamily: FontFamily,
    highlightPadding: Dp,
    position: () -> Long,
    seek: (() -> Unit)?,
) {
    val duration = if (settings.animated) 260 else 0
    val distant = lineDistance > 2
    val alpha by animateFloatAsState(if (active) 1f else if (browsing) .78f else if (distant) .34f else .57f, tween(duration))
    val lift by animateFloatAsState(if (active) 0f else 3f, tween(duration))
    val scale by animateFloatAsState(if (active || browsing) 1f else .975f, tween(duration))
    val align = when {
        settings.alignment == LyricAlignment.Center -> TextAlign.Center
        settings.alignment == LyricAlignment.Trailing || line.voice == LyricVoice.Reply -> TextAlign.End
        else -> TextAlign.Start
    }
    val color = themeColor(settings.lyricRgb)
    val textSize = if (line.voice == LyricVoice.Harmony) (size * .68f).toInt() else size
    val fontWeight = when {
        settings.fontWeight == LyricFontWeight.Regular -> FontWeight.Normal
        line.voice == LyricVoice.Harmony -> FontWeight.Medium
        else -> FontWeight.Bold
    }
    val text = if (active && settings.wordTiming && line.words.isNotEmpty()) {
        val time = position()
        buildAnnotatedString {
            line.words.forEach { word ->
                val amount = ((time - word.startMs).toFloat() / word.durationMs.coerceAtLeast(1)).coerceIn(0f, 1f)
                withStyle(SpanStyle(color = lerp(color.copy(alpha = .46f), color, amount))) { append(word.text) }
            }
        }
    } else buildAnnotatedString { append(line.text) }
    val interactions = remember { MutableInteractionSource() }
    val hovered by interactions.collectIsHoveredAsState()
    val focused by interactions.collectIsFocusedAsState()
    val pressed by interactions.collectIsPressedAsState()
    val highlight by animateFloatAsState(
        when {
            seek == null -> 0f
            pressed -> .16f
            hovered || focused -> .11f
            else -> 0f
        },
        tween(if (settings.animated) 130 else 0),
        label = "Lyric row highlight",
    )
    val highlightColor = MaterialTheme.colorScheme.onSurface
    val click = if (seek != null) {
        Modifier.clickable(
            interactionSource = interactions,
            indication = null,
            onClickLabel = "跳转到这句歌词",
            onClick = seek,
        )
    } else Modifier
    val blurRadius = (4f * (lineDistance / (lineDistance + 4f))).dp
    val softening = if (blurRadius > 0.dp) Modifier.blur(blurRadius, BlurredEdgeTreatment.Unbounded) else Modifier
    Column(
        modifier = Modifier.fillMaxWidth().drawBehind {
            if (highlight > 0f) {
                drawRoundRect(highlightColor, cornerRadius = CornerRadius(12.dp.toPx()), alpha = highlight)
            }
        }.then(click).padding(horizontal = 8.dp, vertical = highlightPadding).graphicsLayer {
            this.alpha = alpha
            translationY = lift.dp.toPx()
            scaleX = scale
            scaleY = scale
            transformOrigin = TransformOrigin(
                when (align) { TextAlign.Center -> .5f; TextAlign.End -> 1f; else -> 0f }, .5f,
            )
        }.then(softening).padding(vertical = 3.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text, Modifier.fillMaxWidth(), color = color, fontFamily = fontFamily, fontSize = textSize.sp,
            fontWeight = fontWeight,
            lineHeight = (textSize * 1.24f).sp, textAlign = align)
        val supporting = listOfNotNull(
            line.translation.takeIf { settings.translation },
            line.romanization.takeIf { settings.romanization },
        )
        for (variant in supporting) {
            Text(variant, Modifier.fillMaxWidth(), color = color.copy(alpha = .72f),
                fontFamily = fontFamily, fontSize = (size * .48f).coerceIn(12f, 21f).sp, textAlign = align)
        }
    }
}
