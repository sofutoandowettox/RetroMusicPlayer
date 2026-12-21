package code.name.monkey.retromusic.service

import java.nio.ByteBuffer
import kotlin.math.*

// Polyphase windowed sinc for turntable-style speed changes. The phase and
// history cross decoder buffer boundaries. One kernel serves all channels.
internal class VinylResampler(private val rate: Double, private val channels: Int) {
    private val history = FloatArray(TAPS * channels)
    private var frames = 0L
    private var produced = 0L
    private val kernels = Array(PHASES) { phase ->
        val cutoff = 0.94 / max(1.0, rate)
        val weights = FloatArray(TAPS) { i ->
            val x = i - (TAPS / 2 - 1) - phase.toDouble() / PHASES
            val window = 0.42 + 0.5 * cos(2 * PI * x / TAPS) + 0.08 * cos(4 * PI * x / TAPS)
            (window * if (x == 0.0) cutoff else sin(PI * cutoff * x) / (PI * x)).toFloat()
        }
        val gain = weights.sum()
        for (i in weights.indices) weights[i] /= gain
        weights
    }

    fun capacity(inputBytes: Int): Int =
        (ceil(inputBytes / (2 * channels) / rate).toInt() + 2) * 2 * channels

    fun push(input: ByteBuffer, output: ByteBuffer) {
        while (input.hasRemaining()) frame(input, output)
    }

    fun finish(output: ByteBuffer) {
        repeat(TAPS / 2) { frame(null, output) }
    }

    private fun frame(input: ByteBuffer?, output: ByteBuffer) {
        val offset = (frames % TAPS).toInt() * channels
        for (c in 0 until channels) history[offset + c] = input?.short?.toFloat() ?: 0f
        frames++
        val limit = frames - TAPS / 2
        while (produced * rate < limit) {
            val position = produced++ * rate
            val weights = kernels[((position - floor(position)) * PHASES).toInt()]
            val first = (frames % TAPS).toInt() * channels
            for (c in 0 until channels) {
                var idx = first + c
                var sample = 0f
                for (w in weights) {
                    sample += history[idx] * w
                    idx += channels
                    if (idx >= history.size) idx -= history.size
                }
                output.putShort(sample.roundToInt().coerceIn(-32768, 32767).toShort())
            }
        }
    }

    companion object {
        const val TAPS = 64
        private const val PHASES = 256
    }
}
