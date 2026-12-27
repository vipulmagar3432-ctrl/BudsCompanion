package com.budscompanion.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

/**
 * Plays a loud high-frequency pulsed chirp through connected Bluetooth audio output
 * to help locate misplaced earbuds nearby. Optionally ramps media volume up and restores it on stop.
 */
class FindEarbudsManager(private val context: Context) {

    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val scope = CoroutineScope(Dispatchers.IO)

    private val _isRinging = MutableStateFlow(false)
    val isRinging: StateFlow<Boolean> = _isRinging.asStateFlow()

    private val _bluetoothOutputActive = MutableStateFlow(false)
    val bluetoothOutputActive: StateFlow<Boolean> = _bluetoothOutputActive.asStateFlow()

    private val _activeOutputName = MutableStateFlow("Phone Speaker")
    val activeOutputName: StateFlow<String> = _activeOutputName.asStateFlow()

    private var ringJob: Job? = null
    private var previousVolume: Int? = null

    fun refreshAudioRoute() {
        val devices = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS).orEmpty()
        val btDevice = devices.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        }
        _bluetoothOutputActive.value = btDevice != null
        _activeOutputName.value = btDevice?.productName?.toString()?.takeIf { it.isNotBlank() }
            ?: if (btDevice != null) "Bluetooth Audio Device" else "Phone Speaker"
    }

    fun startRinging(autoBoostVolume: Boolean = true) {
        if (_isRinging.value) return
        refreshAudioRoute()

        if (autoBoostVolume && audioManager != null) {
            previousVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            val targetVol = (maxVol * 0.92f).toInt().coerceAtLeast(1)
            runCatching {
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
            }
        }

        _isRinging.value = true
        ringJob = scope.launch {
            val sampleRate = 44100
            val chunkSamples = sampleRate // 1-second loop pattern
            val pcm = generateChirpPattern(sampleRate, chunkSamples)

            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .setBufferSizeInBytes(
                        maxOf(
                            pcm.size * 2,
                            AudioTrack.getMinBufferSize(
                                sampleRate,
                                AudioFormat.CHANNEL_OUT_STEREO,
                                AudioFormat.ENCODING_PCM_16BIT
                            )
                        )
                    )
                    .build()
            }.getOrNull()

            if (track == null) {
                _isRinging.value = false
                return@launch
            }

            try {
                // Gently route specifically to connected Bluetooth A2DP if available
                val btOut = audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
                    ?.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                            it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                    }
                if (btOut != null) {
                    track.setPreferredDevice(btOut)
                }

                track.play()
                while (isActive && _isRinging.value) {
                    track.write(pcm, 0, pcm.size)
                }
            } finally {
                runCatching {
                    track.stop()
                    track.release()
                }
            }
        }
    }

    fun stopRinging() {
        _isRinging.value = false
        ringJob?.cancel()
        ringJob = null

        previousVolume?.let { prev ->
            runCatching {
                audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, prev, 0)
            }
            previousVolume = null
        }
    }

    fun release() {
        stopRinging()
    }

    /**
     * Generates a stereo 1-second high-visibility chirp pattern (2.6 kHz & 3.6 kHz pulses)
     * with smooth attack/decay envelopes to prevent harsh speaker clicks.
     */
    private fun generateChirpPattern(sampleRate: Int, frames: Int): ShortArray {
        val stereo = ShortArray(frames * 2)
        for (i in 0 until frames) {
            val t = i.toDouble() / sampleRate
            val inPulse1 = t in 0.0..0.14
            val inPulse2 = t in 0.22..0.36
            val inPulse3 = t in 0.44..0.66

            val (freq, localT, pulseDur) = when {
                inPulse1 -> Triple(2600.0, t, 0.14)
                inPulse2 -> Triple(3400.0, t - 0.22, 0.14)
                inPulse3 -> Triple(3850.0, t - 0.44, 0.22)
                else -> Triple(0.0, 0.0, 1.0)
            }

            val sampleValue = if (freq > 0.0) {
                val attack = (localT / 0.015).coerceIn(0.0, 1.0)
                val release = ((pulseDur - localT) / 0.025).coerceIn(0.0, 1.0)
                val envelope = minOf(attack, release)
                // Add slight harmonic for audibility on tiny earbud drivers
                val fundamental = sin(2.0 * PI * freq * t)
                val overtone = 0.22 * sin(2.0 * PI * (freq * 1.5) * t)
                ((fundamental + overtone) * 0.78 * envelope * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
            } else {
                0
            }

            // Alternate slight emphasis L/R on chirp 1 & 2, both on chirp 3
            stereo[i * 2] = if (inPulse2) (sampleValue * 0.5f).toInt().toShort() else sampleValue
            stereo[i * 2 + 1] = if (inPulse1) (sampleValue * 0.5f).toInt().toShort() else sampleValue
        }
        return stereo
    }
}
