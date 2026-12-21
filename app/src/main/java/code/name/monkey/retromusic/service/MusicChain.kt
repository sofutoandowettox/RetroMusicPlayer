package code.name.monkey.retromusic.service

import androidx.media3.common.PlaybackParameters
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.DefaultAudioSink
import java.nio.ByteBuffer
import kotlin.math.roundToLong

@UnstableApi
internal class MusicChain(room: RoomReverb, private val vinyl: VinylProcessor = VinylProcessor()) :
    DefaultAudioSink.DefaultAudioProcessorChain(vinyl, room) {
    override fun applyPlaybackParameters(parameters: PlaybackParameters): PlaybackParameters {
        // Keep Sonic for independent tempo/pitch. Never process the same change twice.
        val linked = parameters.pitch == parameters.speed && parameters.speed in 0.5f..2f
        vinyl.speed = if (linked) parameters.speed else 1f
        super.applyPlaybackParameters(if (linked) PlaybackParameters.DEFAULT else parameters)
        return parameters
    }

    override fun getMediaDuration(playoutDurationUs: Long): Long =
        if (vinyl.speed == 1f) super.getMediaDuration(playoutDurationUs)
        else (playoutDurationUs * vinyl.speed.toDouble()).roundToLong()
}

@UnstableApi
internal class VinylProcessor : BaseAudioProcessor() {
    var speed = 1f
    private var converter: VinylResampler? = null

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat =
        if (inputAudioFormat.encoding == androidx.media3.common.C.ENCODING_PCM_16BIT)
            inputAudioFormat else AudioFormat.NOT_SET

    override fun onFlush() {
        converter = if (speed == 1f || inputAudioFormat.channelCount <= 0) null
        else VinylResampler(speed.toDouble(), inputAudioFormat.channelCount)
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return
        val resampler = converter
        if (resampler == null) {
            replaceOutputBuffer(inputBuffer.remaining()).put(inputBuffer).flip()
            return
        }
        val output = replaceOutputBuffer(resampler.capacity(inputBuffer.remaining()))
        resampler.push(inputBuffer, output)
        output.flip()
    }

    override fun onQueueEndOfStream() {
        val resampler = converter ?: return
        val output = replaceOutputBuffer(resampler.capacity(VinylResampler.TAPS * inputAudioFormat.channelCount))
        resampler.finish(output)
        output.flip()
    }
}
