package cn.amsakayuri.music.playback

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.jflac.FLACDecoder
import org.jflac.util.WavWriter

internal suspend fun decodeFlac(input: InputStream, output: File) {
    val decoder = FLACDecoder(input)
    val info = decoder.readStreamInfo()
    if (info.bitsPerSample !in setOf(8, 16, 24)) throw IOException("Unsupported FLAC sample depth")
    decoder.readMetadata(info)
    RandomAccessFile(output, "rw").use { wave ->
        val writer = WavWriter(wave, info)
        writer.writeHeader()
        var samples = 0L
        while (true) {
            currentCoroutineContext().ensureActive()
            val frame = decoder.readNextFrame() ?: break
            writer.writeFrame(frame, decoder.channelData)
            samples += frame.header.blockSize
        }
        if (samples == 0L || (info.totalSamples > 0 && samples != info.totalSamples)) {
            throw IOException("Incomplete FLAC audio")
        }
        // Use the bytes written even when STREAMINFO omits the sample count.
        val dataSize = wave.filePointer - 44
        val padding = (dataSize % 2).toInt()
        val riffSize = dataSize + 36 + padding
        if (riffSize > 0xffffffffL) throw IOException("Decoded audio exceeds WAV size")
        if (padding != 0) wave.writeByte(0)
        wave.seek(4)
        wave.writeInt(Integer.reverseBytes(riffSize.toInt()))
        wave.seek(40)
        wave.writeInt(Integer.reverseBytes(dataSize.toInt()))
    }
}
