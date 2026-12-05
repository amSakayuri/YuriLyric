package cn.amsakayuri.music.playback

import kotlin.math.abs

internal data class ListeningProgressSample(val durationMs: Long, val newPlay: Boolean)

internal class ListeningProgress {
    private var lastPosition: Long? = null
    private var lastFrame = 0L
    private var seekTarget: Long? = null
    private var seekDeadline = 0L
    private var counted = false

    fun beginPlay() {
        counted = false
        seekTarget = null
        interrupt()
    }

    fun interrupt() {
        lastPosition = null
    }

    fun seek(positionMs: Long, frame: Long) {
        interrupt()
        seekTarget = positionMs
        seekDeadline = frame + 1_000_000_000L
    }

    fun advance(positionMs: Long, frame: Long, playing: Boolean, rate: Double = 1.0): ListeningProgressSample? {
        val target = seekTarget
        if (target != null) {
            if (abs(positionMs - target) <= 250 || frame >= seekDeadline) seekTarget = null
            return null
        }
        if (!playing) {
            interrupt()
            return null
        }
        val previous = lastPosition
        val elapsedMs = (frame - lastFrame) / 1_000_000L
        lastPosition = positionMs
        lastFrame = frame
        val advanceMs = positionMs - (previous ?: return null)
        if (advanceMs <= 0 || elapsedMs <= 0 || rate <= 0 || advanceMs > elapsedMs * rate + 250) return null

        val durationMs = (advanceMs / rate).toLong().coerceIn(1, elapsedMs)
        val sample = ListeningProgressSample(durationMs, newPlay = !counted)
        counted = true
        return sample
    }
}
