package com.prismplay.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import com.prismplay.player.data.EqBandUi
import com.prismplay.player.data.EqualizerState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class EqualizerEngine {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var currentSessionId: Int = 0

    private val _state = MutableStateFlow(EqualizerState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    private var desiredEnabled = false
    private var desiredPreset = -1
    private var desiredBassStrength = 0
    private var desiredLoudnessMb = 0

    fun applyInitialPreferences(
        enabled: Boolean,
        presetIndex: Int,
        bassStrength: Int,
        loudnessGainMb: Int
    ) {
        desiredEnabled = enabled
        desiredPreset = presetIndex
        desiredBassStrength = bassStrength.coerceIn(0, 1000)
        desiredLoudnessMb = loudnessGainMb.coerceIn(0, 1500)
        syncEffectsToHardware()
    }

    fun attachToAudioSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == currentSessionId) return
        releaseEffectsOnly()
        currentSessionId = audioSessionId

        try {
            val eq = Equalizer(0, audioSessionId)
            equalizer = eq
            bassBoost = runCatching { BassBoost(0, audioSessionId) }.getOrNull()
            loudnessEnhancer = runCatching { LoudnessEnhancer(audioSessionId) }.getOrNull()
            syncEffectsToHardware()
        } catch (_: Throwable) {
            releaseEffectsOnly()
            _state.value = EqualizerState(isSupported = false)
        }
    }

    fun setEnabled(enabled: Boolean) {
        desiredEnabled = enabled
        syncEffectsToHardware()
    }

    fun selectPreset(presetIndex: Int) {
        val eq = equalizer
        desiredPreset = presetIndex
        if (eq != null && presetIndex in 0 until eq.numberOfPresets.toInt()) {
            runCatching {
                eq.usePreset(presetIndex.toShort())
            }
        }
        refreshStateFromHardware()
    }

    fun setBandLevel(bandIndex: Int, levelMillibels: Int) {
        val eq = equalizer ?: return
        desiredPreset = -1
        runCatching {
            val range = eq.bandLevelRange
            val clamped = levelMillibels.coerceIn(range[0].toInt(), range[1].toInt())
            eq.setBandLevel(bandIndex.toShort(), clamped.toShort())
        }
        refreshStateFromHardware()
    }

    fun setBassBoost(strength: Int) {
        desiredBassStrength = strength.coerceIn(0, 1000)
        runCatching {
            bassBoost?.let { bb ->
                bb.enabled = desiredEnabled && desiredBassStrength > 0
                if (bb.strengthSupported) {
                    bb.setStrength(desiredBassStrength.toShort())
                }
            }
        }
        refreshStateFromHardware()
    }

    fun setLoudnessGain(gainMb: Int) {
        desiredLoudnessMb = gainMb.coerceIn(0, 1500)
        runCatching {
            loudnessEnhancer?.let { le ->
                le.enabled = desiredEnabled && desiredLoudnessMb > 0
                le.setTargetGain(desiredLoudnessMb)
            }
        }
        refreshStateFromHardware()
    }

    private fun syncEffectsToHardware() {
        val eq = equalizer
        if (eq == null) {
            _state.update {
                it.copy(
                    isEnabled = desiredEnabled,
                    selectedPresetIndex = desiredPreset,
                    bassBoostStrength = desiredBassStrength,
                    loudnessGainMb = desiredLoudnessMb
                )
            }
            return
        }

        runCatching {
            eq.enabled = desiredEnabled
            if (desiredPreset in 0 until eq.numberOfPresets.toInt()) {
                eq.usePreset(desiredPreset.toShort())
            }
        }
        runCatching {
            bassBoost?.let { bb ->
                bb.enabled = desiredEnabled && desiredBassStrength > 0
                if (bb.strengthSupported) {
                    bb.setStrength(desiredBassStrength.toShort())
                }
            }
        }
        runCatching {
            loudnessEnhancer?.let { le ->
                le.enabled = desiredEnabled && desiredLoudnessMb > 0
                le.setTargetGain(desiredLoudnessMb)
            }
        }
        refreshStateFromHardware()
    }

    private fun refreshStateFromHardware() {
        val eq = equalizer
        if (eq == null) {
            _state.update { it.copy(isSupported = false) }
            return
        }
        runCatching {
            val numBands = eq.numberOfBands.toInt()
            val range = eq.bandLevelRange
            val minMb = range[0].toInt()
            val maxMb = range[1].toInt()
            val bands = (0 until numBands).map { idx ->
                val bandShort = idx.toShort()
                EqBandUi(
                    index = idx,
                    centerFreqHz = eq.getCenterFreq(bandShort) / 1000,
                    levelMillibels = eq.getBandLevel(bandShort).toInt(),
                    minMillibels = minMb,
                    maxMillibels = maxMb
                )
            }
            val presets = (0 until eq.numberOfPresets.toInt()).map { idx ->
                eq.getPresetName(idx.toShort())
            }
            _state.value = EqualizerState(
                isSupported = true,
                isEnabled = eq.enabled,
                presetNames = presets,
                selectedPresetIndex = desiredPreset,
                bands = bands,
                bassBoostStrength = desiredBassStrength,
                loudnessGainMb = desiredLoudnessMb
            )
        }
    }

    private fun releaseEffectsOnly() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        loudnessEnhancer = null
    }

    fun release() {
        releaseEffectsOnly()
        currentSessionId = 0
    }
}
