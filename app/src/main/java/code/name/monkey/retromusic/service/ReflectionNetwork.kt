/*
SoLoud audio engine
Copyright (c) 2013-2020 Jari Komppa

This software is provided 'as-is', without any express or implied
warranty. In no event will the authors be held liable for any damages
arising from the use of this software.

Permission is granted to anyone to use this software for any purpose,
including commercial applications, and to alter it and redistribute it
freely, subject to the following restrictions:

   1. The origin of this software must not be misrepresented; you must not
   claim that you wrote the original software. If you use this software
   in a product, an acknowledgment in the product documentation would be
   appreciated but is not required.

   2. Altered source versions must be plainly marked as such, and must not be
   misrepresented as being the original software.

   3. This notice may not be removed or altered from any source
   distribution.
*/

package code.name.monkey.retromusic.service

import java.nio.ByteBuffer
import kotlin.math.*

// Adapted Kotlin implementation of Jezar's Freeverb as used by SoLoud in Tishe.
// Delay lengths follow the device sample rate. Stereo pairs share the room send
// but have different returns. Dry audio never crosses between channels.
internal class ReflectionNetwork(private val sampleRate: Int, private val channels: Int) {
    private class Delay(size: Int) {
        val samples = FloatArray(size)
        var position = 0
        var low = 0f
        fun push(value: Float) {
            samples[position] = value
            if (++position == samples.size) position = 0
        }
    }

    private val banks = Array(channels) { c ->
        intArrayOf(1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617, 556, 441, 341, 225)
            .map { Delay(((it + (c % 2) * 23) * sampleRate / 44100.0).roundToInt().coerceAtLeast(1)) }
            .toTypedArray()
    }
    private val damping = 0.2.pow(44100.0 / sampleRate).toFloat()
    private val step = 1f / (sampleRate * 0.03f)
    private var size = 0.7f
    var mix = 0f
        private set

    fun process(input: ByteBuffer, output: ByteBuffer, wet: Float, room: Float) {
        val target = room.coerceIn(0f, 0.95f)
        while (input.hasRemaining()) {
            mix += (wet - mix).coerceIn(-step, step)
            size += (target - size).coerceIn(-step, step)
            val feedback = 0.7f + 0.28f * size
            for (c in 0 until channels step 2) {
                val left = input.short
                val right = if (c + 1 < channels) input.short else left
                val send = (left + right) * 0.015f
                output.putShort(render(c, left, send, feedback))
                if (c + 1 < channels) output.putShort(render(c + 1, right, send, feedback))
            }
        }
    }

    private fun render(channel: Int, dry: Short, send: Float, feedback: Float): Short {
        val lines = banks[channel]
        var tail = 0f
        for (i in 0 until 8) {
            val line = lines[i]
            val sample = line.samples[line.position]
            line.low = sample * (1f - damping) + line.low * damping
            line.push(send + line.low * feedback)
            tail += sample
        }
        for (i in 8 until lines.size) {
            val line = lines[i]
            val delayed = line.samples[line.position]
            line.push(tail + delayed * 0.5f)
            tail = delayed - tail
        }
        if (mix == 0f) return dry
        // Match SoLoud's 2:3 dry/wet gain ratio with unity gain at bypass.
        val sample = dry * (1f - mix) + tail * (1.5f * mix)
        val peak = abs(sample)
        if (peak <= 30000f) return sample.roundToInt().toShort()
        val limited = 30000f + 2767f * tanh((peak - 30000f) / 2767f)
        val blend = min(1f, 20f * mix)
        return (sample.sign * (peak + (limited - peak) * blend)).roundToInt().coerceIn(-32768, 32767).toShort()
    }
}
