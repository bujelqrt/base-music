package com.example.musicbase.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Downmixes stereo PCM to mono without changing the output channel count, so the
 * setting can be toggled while playback is running without reconfiguring AudioTrack.
 */
@OptIn(UnstableApi::class)
class MonoAudioProcessor : BaseAudioProcessor() {

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        return if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) {
            inputAudioFormat
        } else {
            AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!MonoAudioRegistry.isEnabled() || inputAudioFormat.channelCount != 2) {
            val outputBuffer = replaceOutputBuffer(inputBuffer.remaining())
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        val outputBuffer = replaceOutputBuffer(inputBuffer.remaining())
        while (inputBuffer.remaining() >= 4) {
            val left = inputBuffer.getShort().toInt()
            val right = inputBuffer.getShort().toInt()
            val mono = ((left + right) / 2).toShort()
            outputBuffer.putShort(mono)
            outputBuffer.putShort(mono)
        }
        if (inputBuffer.hasRemaining()) {
            outputBuffer.put(inputBuffer)
        }
        outputBuffer.flip()
    }
}

object MonoAudioRegistry {
    private val enabled = AtomicBoolean(false)

    fun setEnabled(value: Boolean) {
        enabled.set(value)
    }

    fun isEnabled(): Boolean = enabled.get()
}
