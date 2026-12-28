package com.budscompanion.app.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Build
import com.budscompanion.app.bluetooth.PermissionHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Software Ambient Sound fallback: streams live audio from the phone's microphone
 * directly to the connected Bluetooth audio output (A2DP / BLE headset / SCO),
 * scaled by the user's Ambient sound volume slider (0..100%).
 */
class AmbientPassThroughManager(private val context: Context) {

    private val audioManager = context.getSystemService(AudioManager::class.java)
    private val scope = CoroutineScope(Dispatchers.IO)

    private val _isActive = MutableStateFlow(false)
    val isActive: StateFlow<Boolean> = _isActive.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    @Volatile
    private var gainFactor: Float = 0.6f
    private var passThroughJob: Job? = null

    fun setLevel(percent: Int) {
        val normalized = (percent.coerceIn(0, 100)) / 100f
        // Map 0..100% smoothly up to 2.2x gain for quiet ambient speech
        gainFactor = normalized * 2.2f
    }

    @SuppressLint("MissingPermission")
    fun start(levelPercent: Int): Boolean {
        if (_isActive.value) {
            setLevel(levelPercent)
            return true
        }
        if (!PermissionHelper.hasRecordAudio(context)) {
            _statusMessage.value = "Grant Microphone permission to enable Phone Mic Pass-Through."
            return false
        }

        val btOutput = findBluetoothOutputDevice()
        if (btOutput == null) {
            _statusMessage.value = "Connect Bluetooth earbuds first to avoid speaker feedback."
            return false
        }

        setLevel(levelPercent)
        _statusMessage.value = "Live mic pass-through → ${btOutput.productName ?: "Bluetooth Earbuds"}"
        _isActive.value = true

        passThroughJob = scope.launch {
            val sampleRate = 48000
            val inChannel = AudioFormat.CHANNEL_IN_MONO
            val outChannel = AudioFormat.CHANNEL_OUT_MONO
            val encoding = AudioFormat.ENCODING_PCM_16BIT

            val minRecordBuf = AudioRecord.getMinBufferSize(sampleRate, inChannel, encoding)
            val minTrackBuf = AudioTrack.getMinBufferSize(sampleRate, outChannel, encoding)
            if (minRecordBuf <= 0 || minTrackBuf <= 0) {
                _statusMessage.value = "Audio hardware rejected 48 kHz mono stream."
                _isActive.value = false
                return@launch
            }

            val recordBufSize = maxOf(minRecordBuf * 2, 2048)
            val trackBufSize = maxOf(minTrackBuf * 2, 2048)

            val recorder = runCatching {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    sampleRate,
                    inChannel,
                    encoding,
                    recordBufSize
                )
            }.getOrNull()

            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                runCatching { recorder?.release() }
                _statusMessage.value = "Could not initialize phone microphone."
                _isActive.value = false
                return@launch
            }

            val trackBuilder = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(encoding)
                        .setSampleRate(sampleRate)
                        .setChannelMask(outChannel)
                        .build()
                )
                .setBufferSizeInBytes(trackBufSize)
                .setTransferMode(AudioTrack.MODE_STREAM)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                trackBuilder.setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY)
            }

            val track = runCatching { trackBuilder.build() }.getOrNull()
            if (track == null || track.state != AudioTrack.STATE_INITIALIZED) {
                runCatching {
                    track?.release()
                    recorder.release()
                }
                _statusMessage.value = "Could not initialize Bluetooth audio output."
                _isActive.value = false
                return@launch
            }

            val buffer = ShortArray(512)
            try {
                track.setPreferredDevice(btOutput)
                recorder.startRecording()
                track.play()

                while (isActive && _isActive.value) {
                    val readCount = recorder.read(buffer, 0, buffer.size)
                    if (readCount > 0) {
                        val gain = gainFactor
                        for (i in 0 until readCount) {
                            val scaled = (buffer[i] * gain).toInt()
                                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                            buffer[i] = scaled.toShort()
                        }
                        track.write(buffer, 0, readCount)
                    }
                }
            } catch (e: Exception) {
                _statusMessage.value = "Mic pass-through stopped (${e.javaClass.simpleName})."
            } finally {
                runCatching {
                    recorder.stop()
                    recorder.release()
                }
                runCatching {
                    track.stop()
                    track.release()
                }
                _isActive.value = false
            }
        }
        return true
    }

    fun stop() {
        _isActive.value = false
        passThroughJob?.cancel()
        passThroughJob = null
        _statusMessage.value = null
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    fun release() {
        stop()
    }

    private fun findBluetoothOutputDevice(): AudioDeviceInfo? {
        return audioManager?.getDevices(AudioManager.GET_DEVICES_OUTPUTS)?.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        }
    }
}
