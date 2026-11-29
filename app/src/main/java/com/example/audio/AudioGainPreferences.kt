package com.example.audio

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AudioGainPreferences(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _gainMultiplier = MutableStateFlow(
        prefs.getFloat(KEY_GAIN_MULTIPLIER, DEFAULT_GAIN).coerceIn(MIN_GAIN, MAX_GAIN)
    )
    val gainMultiplier: StateFlow<Float> = _gainMultiplier.asStateFlow()

    fun getCurrentGain(): Float = _gainMultiplier.value

    fun setGainMultiplier(gain: Float) {
        val clamped = gain.coerceIn(MIN_GAIN, MAX_GAIN)
        prefs.edit().putFloat(KEY_GAIN_MULTIPLIER, clamped).apply()
        _gainMultiplier.value = clamped
    }

    companion object {
        private const val PREFS_NAME = "eaglecall_audio_dsp_prefs"
        private const val KEY_GAIN_MULTIPLIER = "pcm_gain_multiplier"
        const val DEFAULT_GAIN = 3.0f
        const val MIN_GAIN = 1.0f
        const val MAX_GAIN = 4.0f
    }
}
