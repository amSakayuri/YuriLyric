package cn.amsakayuri.music.ui.nowplaying

import cn.amsakayuri.music.ui.CloudWhiteRgb
import cn.amsakayuri.music.ui.GraphiteRgb

enum class PlayingBackdrop(val label: String) {
    Artwork("封面模糊"), Gradient("动态渐变"), Fluid("流体渐变"), Solid("纯色"), Audio("音频律动"),
}

enum class LyricTypeface(val label: String) {
    Sans("无衬线"), Serif("衬线"), Mono("等宽"),
}

enum class LyricFontWeight(val label: String) {
    Regular("常规"), Bold("加粗"),
}

enum class LyricAlignment(val label: String) {
    Leading("靠左"), Center("居中"), Trailing("靠右"),
}

data class NowPlayingPreferences(
    val backdrop: PlayingBackdrop = PlayingBackdrop.Gradient,
    val solidRgb: Int = GraphiteRgb,
    val blur: Int = 56,
    val darkness: Int = 48,
    val animationSpeed: Int = 100,
    val fps: Int = 30,
    val animated: Boolean = true,
    val typeface: LyricTypeface = LyricTypeface.Sans,
    val fontSize: Int = 34,
    val spacing: Int = 22,
    val lyricRgb: Int = CloudWhiteRgb,
    val alignment: LyricAlignment = LyricAlignment.Leading,
    val offsetMs: Int = 0,
    val translation: Boolean = true,
    val romanization: Boolean = true,
    val harmony: Boolean = true,
    val wordTiming: Boolean = true,
    val estimateTiming: Boolean = false,
    val fontWeight: LyricFontWeight = LyricFontWeight.Bold,
)
