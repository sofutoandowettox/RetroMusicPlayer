package code.name.monkey.retromusic.service

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import java.nio.ByteBuffer

@UnstableApi
internal class RoomRenderers(context: Context, private val room: RoomReverb) :
    DefaultRenderersFactory(context) {
    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
    ): AudioSink = DefaultAudioSink.Builder(context)
        .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
        .setAudioProcessorChain(MusicChain(room))
        .build()
}

@UnstableApi
internal class RoomReverb : BaseAudioProcessor() {
    @Volatile var amount = 0f
    @Volatile var size = 0.7f
    private var room: ReflectionNetwork? = null

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat =
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) inputAudioFormat else AudioFormat.NOT_SET

    override fun onFlush() {
        room = null
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return
        val output = replaceOutputBuffer(inputBuffer.remaining())
        val wet = amount.coerceIn(0f, 1f)
        if (wet == 0f && (room?.mix ?: 0f) == 0f) {
            room = null
            output.put(inputBuffer)
        } else {
            val network = room ?: ReflectionNetwork(inputAudioFormat.sampleRate, inputAudioFormat.channelCount)
                .also { room = it }
            network.process(inputBuffer, output, wet, size)
        }
        output.flip()
    }
}
