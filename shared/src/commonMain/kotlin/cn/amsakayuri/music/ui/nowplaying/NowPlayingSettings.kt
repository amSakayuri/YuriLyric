package cn.amsakayuri.music.ui.nowplaying

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cn.amsakayuri.music.ui.SettingChoice
import cn.amsakayuri.music.ui.SettingColor
import cn.amsakayuri.music.ui.SettingSlider
import cn.amsakayuri.music.ui.SettingSwitch
import cn.amsakayuri.music.ui.SettingsSection

@Composable
internal fun NowPlayingSettings(
    settings: NowPlayingPreferences,
    update: (NowPlayingPreferences) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(end = 8.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("显示设置", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            TextButton(onClick = { update(settings.resetDisplayOptions()) }) { Text("恢复默认") }
        }
        SettingsSection("背景") { BackgroundSettings(settings, update) }
        SettingsSection("歌词") { LyricSettings(settings, update) }
    }
}

@Composable
internal fun BackgroundSettings(settings: NowPlayingPreferences, update: (NowPlayingPreferences) -> Unit) {
    SettingChoice("背景效果", settings.backdrop, PlayingBackdrop.entries, { it.label }) { update(settings.copy(backdrop = it)) }
    if (settings.backdrop == PlayingBackdrop.Artwork) {
        SettingSlider("模糊", settings.blur, 0..100, " dp") { update(settings.copy(blur = it)) }
    }
    if (settings.backdrop == PlayingBackdrop.Solid) {
        SettingColor("纯色背景", settings.solidRgb, Modifier.fillMaxWidth()) { update(settings.copy(solidRgb = it)) }
    }
    SettingSlider("暗化", settings.darkness, 30..86, "%") { update(settings.copy(darkness = it)) }
    SettingSwitch("动画", settings.animated) { update(settings.copy(animated = it)) }
    if (settings.animated) {
        SettingSlider("背景动画速度", settings.animationSpeed, 25..200, "%") { update(settings.copy(animationSpeed = it)) }
        SettingChoice("动画帧率", settings.fps, listOf(12, 24, 30, 60), { "$it FPS" }) { update(settings.copy(fps = it)) }
    }
}

@Composable
internal fun LyricSettings(settings: NowPlayingPreferences, update: (NowPlayingPreferences) -> Unit) {
    SettingChoice("字体", settings.typeface, LyricTypeface.entries, { it.label }) { update(settings.copy(typeface = it)) }
    SettingChoice("字重", settings.fontWeight, LyricFontWeight.entries, { it.label }) { update(settings.copy(fontWeight = it)) }
    SettingSlider("字号", settings.fontSize, 18..56, " sp") { update(settings.copy(fontSize = it)) }
    SettingSlider("行间距", settings.spacing, 4..48, " dp") { update(settings.copy(spacing = it)) }
    SettingColor("文字颜色", settings.lyricRgb, Modifier.fillMaxWidth()) { update(settings.copy(lyricRgb = it)) }
    SettingChoice("对齐", settings.alignment, LyricAlignment.entries, { it.label }) { update(settings.copy(alignment = it)) }
    SettingSlider("歌词时间偏移", settings.offsetMs, -3000..3000, " ms", increment = 50) { update(settings.copy(offsetMs = it)) }
    SettingSwitch("逐字高亮", settings.wordTiming) { update(settings.copy(wordTiming = it)) }
    if (settings.wordTiming) {
        SettingSwitch("普通歌词估算高亮", settings.estimateTiming) { update(settings.copy(estimateTiming = it)) }
    }
    SettingSwitch("翻译", settings.translation) { update(settings.copy(translation = it)) }
    SettingSwitch("罗马音", settings.romanization) { update(settings.copy(romanization = it)) }
    SettingSwitch("背景和声", settings.harmony) { update(settings.copy(harmony = it)) }
}

internal fun NowPlayingPreferences.resetDisplayOptions() = NowPlayingPreferences(solidRgb = solidRgb, lyricRgb = lyricRgb)
