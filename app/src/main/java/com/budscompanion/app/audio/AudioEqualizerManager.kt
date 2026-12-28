package com.budscompanion.app.audio

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import com.budscompanion.app.data.EqBand
import com.budscompanion.app.data.EqPreset
import com.budscompanion.app.data.EqualizerState
import com.budscompanion.app.data.defaultEqBands
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/**
 * Controls Android's built-in 5-band Equalizer and BassBoost AudioEffects on the global output mix
 * (session 0). Falls back cleanly if a device manufacturer restricts global audio effects.
 */
class AudioEqualizerManager {

    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null

    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    private var hardwareBandCount = 0
    private var minMb = -1500
    private var maxMb = 1500

    fun initialize(
        enabled: Boolean,
        preset: EqPreset,
        savedBands: List<Float>,
        bassBoostStrength: Int
    ) {
        release()
        try {
            val eq = Equalizer(0, 0)
            equalizer = eq
            hardwareBandCount = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            minMb = range[0].toInt()
            maxMb = range[1].toInt()

            val mappedBands = buildFiveUiBands(eq, if (preset == EqPreset.CUSTOM) savedBands else preset.bandPercents)
            val bb = runCatching { BassBoost(0, 0) }.getOrNull()
            bassBoost = bb

            eq.enabled = enabled
            bb?.enabled = enabled && bb.strengthSupported

            _state.value = EqualizerState(
                isAvailable = true,
                isEnabled = enabled,
                preset = preset,
                bands = mappedBands,
                bassBoostStrength = bassBoostStrength.coerceIn(0, 1000),
                minLevelMb = minMb,
                maxLevelMb = maxMb,
                statusNote = "Active on global Android audio output (${hardwareBandCount}-band DSP)"
            )

            applyBandsToHardware(mappedBands)
            applyBassBoostToHardware(bassBoostStrength)
        } catch (e: Exception) {
            // Keep UI interactive even when global session 0 is blocked on certain OEM ROMs
            val uiBands = defaultEqBands().mapIndexed { index, band ->
                val target = if (preset == EqPreset.CUSTOM) savedBands.getOrElse(index) { 0.5f }
                else preset.bandPercents.getOrElse(index) { 0.5f }
                band.copy(normalizedLevel = target)
            }
            _state.value = EqualizerState(
                isAvailable = false,
                isEnabled = enabled,
                preset = preset,
                bands = uiBands,
                bassBoostStrength = bassBoostStrength.coerceIn(0, 1000),
                statusNote = "Global EQ restricted on this phone (${e.javaClass.simpleName}). Start audio or disable OEM Dolby/EQ."
            )
        }
    }

    fun reattach() {
        val current = _state.value
        initialize(
            enabled = current.isEnabled,
            preset = current.preset,
            savedBands = current.bands.map { it.normalizedLevel },
            bassBoostStrength = current.bassBoostStrength
        )
    }

    fun setEnabled(enabled: Boolean) {
        runCatching {
            equalizer?.enabled = enabled
            bassBoost?.enabled = enabled && (bassBoost?.strengthSupported == true)
        }
        _state.value = _state.value.copy(isEnabled = enabled)
    }

    fun selectPreset(preset: EqPreset) {
        val current = _state.value
        val newBands = current.bands.mapIndexed { idx, band ->
            band.copy(normalizedLevel = preset.bandPercents.getOrElse(idx) { 0.5f })
        }
        _state.value = current.copy(preset = preset, bands = newBands)
        applyBandsToHardware(newBands)
    }

    fun setBandLevel(bandIndex: Int, normalizedLevel: Float) {
        val clamped = normalizedLevel.coerceIn(0f, 1f)
        val current = _state.value
        val updated = current.bands.map { band ->
            if (band.index == bandIndex) band.copy(normalizedLevel = clamped) else band
        }
        _state.value = current.copy(preset = EqPreset.CUSTOM, bands = updated)
        applyBandsToHardware(updated)
    }

    fun setBassBoost(strength: Int) {
        val clamped = strength.coerceIn(0, 1000)
        _state.value = _state.value.copy(bassBoostStrength = clamped)
        applyBassBoostToHardware(clamped)
    }

    fun formattedDb(normalizedLevel: Float): String {
        val mb = normalizedToMillibels(normalizedLevel)
        val db = mb / 100f
        return if (db > 0.05f) String.format("+%.1f dB", db)
        else if (db < -0.05f) String.format("%.1f dB", db)
        else "0.0 dB"
    }

    fun release() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        equalizer = null
        bassBoost = null
    }

    private fun buildFiveUiBands(eq: Equalizer, levels: List<Float>): List<EqBand> {
        val defaults = defaultEqBands()
        return defaults.mapIndexed { uiIndex, fallback ->
            val hwBand = mapUiIndexToHardwareBand(uiIndex)
            val freqHz = runCatching { (eq.getCenterFreq(hwBand) / 1000) }.getOrDefault(fallback.centerFreqHz)
            val label = formatFreq(freqHz)
            EqBand(
                index = uiIndex,
                label = label,
                centerFreqHz = freqHz,
                normalizedLevel = levels.getOrElse(uiIndex) { 0.5f }.coerceIn(0f, 1f)
            )
        }
    }

    private fun applyBandsToHardware(uiBands: List<EqBand>) {
        val eq = equalizer ?: return
        if (hardwareBandCount <= 0) return
        runCatching {
            for (hw in 0 until hardwareBandCount) {
                val uiIndex = if (hardwareBandCount == 1) 0
                else ((hw.toFloat() / (hardwareBandCount - 1)) * (uiBands.size - 1)).roundToInt()
                val level = uiBands.getOrElse(uiIndex) { uiBands.first() }.normalizedLevel
                eq.setBandLevel(hw.toShort(), normalizedToMillibels(level).toShort())
            }
        }
    }

    private fun applyBassBoostToHardware(strength: Int) {
        val bb = bassBoost ?: return
        runCatching {
            if (bb.strengthSupported) {
                bb.setStrength(strength.toShort())
            }
        }
    }

    private fun mapUiIndexToHardwareBand(uiIndex: Int): Short {
        if (hardwareBandCount <= 1) return 0
        val mapped = ((uiIndex / 4f) * (hardwareBandCount - 1)).roundToInt()
        return mapped.coerceIn(0, hardwareBandCount - 1).toShort()
    }

    private fun normalizedToMillibels(normalized: Float): Int {
        return (minMb + (normalized.coerceIn(0f, 1f) * (maxMb - minMb))).roundToInt()
    }

    private fun formatFreq(hz: Int): String = if (hz >= 1000) {
        val khz = hz / 1000f
        if (khz % 1f < 0.05f) "${khz.toInt()} kHz" else String.format("%.1f kHz", khz)
    } else {
        "$hz Hz"
    }
}
