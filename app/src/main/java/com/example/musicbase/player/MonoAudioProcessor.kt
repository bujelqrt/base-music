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

    // Buffer kerja di thread playback saja. Menyalin lewat array menghindari
    // ByteBuffer.put(ByteBuffer) yang melempar IllegalArgumentException saat
    // buffer sumber kebetulan sama dengan buffer internal BaseAudioProcessor.
    private var scratch = ByteArray(0)

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        return if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) {
            inputAudioFormat
        } else {
            AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size <= 0) return

        if (scratch.size < size) {
            scratch = ByteArray(size)
        }
        inputBuffer.get(scratch, 0, size)

        val outputBuffer = replaceOutputBuffer(size)
        if (!MonoAudioRegistry.isEnabled() || inputAudioFormat.channelCount != 2) {
            outputBuffer.put(scratch, 0, size)
            outputBuffer.flip()
            return
        }

        var index = 0
        while (index + 3 < size) {
            val left = ((scratch[index].toInt() and 0xFF) or (scratch[index + 1].toInt() shl 8))
                .toShort()
                .toInt()
            val right = ((scratch[index + 2].toInt() and 0xFF) or (scratch[index + 3].toInt() shl 8))
                .toShort()
                .toInt()
            val mono = ((left + right) / 2).toShort()
            outputBuffer.putShort(mono)
            outputBuffer.putShort(mono)
            index += 4
        }
        while (index < size) {
            outputBuffer.put(scratch[index])
            index += 1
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
