package cn.amsakayuri.music.ui

internal val EqualizerFrequencies = listOf(32, 64, 125, 250, 500, 1_000, 2_000, 4_000, 8_000, 16_000)
internal val EqualizerGainRange = -6..6
internal val FlatEqualizer = List(EqualizerFrequencies.size) { 0 }

enum class AudioEffectPreset(val label: String, internal val gains: List<Int> = FlatEqualizer) {
    Original("原声"),
    BassBoost("低音增强", listOf(4, 4, 3, 1, 0, 0, 0, 0, 0, 0)),
    ClearVocals("人声清晰", listOf(-2, -2, -1, 0, 1, 2, 3, 2, 0, -1)),
    BrightTreble("高频明亮", listOf(0, 0, 0, 0, 0, 0, 1, 2, 3, 2)),
    Custom("自定义"),
}

data class AudioEffects(
    val preset: AudioEffectPreset = AudioEffectPreset.Original,
    val customGains: List<Int> = FlatEqualizer,
) {
    init {
        require(customGains.size == EqualizerFrequencies.size && customGains.all { it in EqualizerGainRange })
    }

    internal val gains: List<Int>
        get() = if (preset == AudioEffectPreset.Custom) customGains else preset.gains

    internal fun adjustBand(index: Int, gainDb: Int): AudioEffects {
        if (index !in EqualizerFrequencies.indices || gainDb !in EqualizerGainRange) return this
        val updated = gains.toMutableList()
        updated[index] = gainDb
        return AudioEffects(AudioEffectPreset.Custom, updated)
    }

    internal fun appliedGains(): List<Int> {
        val headroom = gains.max().coerceAtLeast(0)
        return gains.map { it - headroom }
    }
}
