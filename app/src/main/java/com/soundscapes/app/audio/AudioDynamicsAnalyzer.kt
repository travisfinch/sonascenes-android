package com.soundscapes.app.audio

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Lightweight, serene real-time acoustic dynamics snapshot [0f..1f] extracted directly
 * from the mixed stereo PCM stream to drive subtle, organic scene-native visual reactions
 * (thunder blooms, ember flares, wave swells, cricket shimmer, rail pulse, harmonic breath).
 */
data class AudioDynamics(
    /** Smooth low-frequency acoustic warmth/body level [0f..1f]. */
    val lowEnergy: Float = 0f,
    /** Macro low-frequency surge above rolling baseline (thunder, ocean crests, gusts, rail thumps) [0f..1f]. */
    val lowSurge: Float = 0f,
    /** High-frequency micro-transient spikes (fireplace crackles, raindrops, birds, crickets, bubbles) [0f..1f]. */
    val highTransient: Float = 0f,
    /** Gentle overall ambient breathing envelope [0f..1f]. */
    val overallBreath: Float = 0f
) {
    companion object {
        val IDLE = AudioDynamics()
    }
}

/**
 * Ultra-lightweight O(N) envelope & transient follower designed specifically for broadband
 * ambient soundscapes. Instead of displaying a flat noisy FFT plateau, it compares fast
 * band-split envelopes against slow adaptive baselines so natural acoustic swells and
 * micro-transients drive smooth, tasteful motion in each scene.
 */
class AudioDynamicsAnalyzer(
    sampleRate: Int = SoundscapeSynthesizer.DEFAULT_SAMPLE_RATE
) {
    // Simple 1-pole low-pass (~220 Hz) and high-pass (~1.8 kHz) split coefficients
    private val lpAlpha = (2.0 * Math.PI * 220.0 / (2.0 * Math.PI * 220.0 + sampleRate)).coerceIn(0.005, 0.25)
    private val hpAlpha = (sampleRate / (sampleRate + 2.0 * Math.PI * 1800.0)).coerceIn(0.60, 0.96)

    private var lpState = 0.0
    private var hpPrevIn = 0.0
    private var hpPrevOut = 0.0

    // Adaptive fast/slow envelope followers (updated per audio chunk ~43 Hz)
    private var fastLow = 0.0
    private var slowLow = 0.015
    private var fastHigh = 0.0
    private var slowHigh = 0.010

    // Output visual smoothing state
    private var outLowEnergy = 0f
    private var outLowSurge = 0f
    private var outHighTransient = 0f
    private var outBreath = 0f

    /**
     * Analyzes an interleaved stereo 16-bit PCM chunk and returns smoothed [AudioDynamics].
     */
    fun analyzeInterleavedPcm16(pcm: ShortArray, sampleCount: Int = pcm.size): AudioDynamics {
        val frames = sampleCount / 2
        if (frames <= 0) return decayToIdle()

        var totalSq = 0.0
        var lowSq = 0.0
        var highSq = 0.0
        var highPeak = 0.0

        for (i in 0 until frames) {
            val mono = ((pcm[i * 2].toDouble() + pcm[i * 2 + 1].toDouble()) * 0.5) / 32768.0
            totalSq += mono * mono

            // Low band (< ~220 Hz)
            lpState += lpAlpha * (mono - lpState)
            lowSq += lpState * lpState

            // High band (> ~1.8 kHz)
            val hpOut = hpAlpha * (hpPrevOut + mono - hpPrevIn)
            hpPrevIn = mono
            hpPrevOut = hpOut
            highSq += hpOut * hpOut
            val absHp = abs(hpOut)
            if (absHp > highPeak) highPeak = absHp
        }

        val totalRms = sqrt(totalSq / frames)
        if (totalRms < 0.0005) {
            return decayToIdle()
        }

        val lowRms = sqrt(lowSq / frames)
        val highRms = sqrt(highSq / frames)
        // Combine RMS with peak crest factor so crisp crackles, raindrops, and birds pop cleanly
        val highActivity = highRms * 0.45 + highPeak * 0.55

        // Track fast envelopes vs. slow ~3.5-second rolling baseline
        fastLow += (lowRms - fastLow) * 0.24
        slowLow += (lowRms - slowLow) * 0.014

        fastHigh += (highActivity - fastHigh) * 0.45
        slowHigh += (highActivity - slowHigh) * 0.020

        // Relative surge above baseline (gives meaningful movement even on steady broadband noise!)
        val lowRatio = (fastLow / (slowLow + 0.004) - 0.85).coerceAtLeast(0.0)
        val targetLowSurge = (lowRatio * 1.45).toFloat().coerceIn(0f, 1f)

        val highRatio = (fastHigh / (slowHigh + 0.003) - 0.92).coerceAtLeast(0.0)
        val targetHighTransient = (highRatio * 1.35).toFloat().coerceIn(0f, 1f)

        val targetLowEnergy = (lowRms * 4.8).toFloat().coerceIn(0f, 1f)
        val targetBreath = (totalRms * 4.2).toFloat().coerceIn(0f, 1f)

        // Serene visual smoothing (quick enough to feel genuinely connected, smooth enough to stay calming)
        outLowEnergy = smooth(outLowEnergy, targetLowEnergy, attack = 0.14f, release = 0.07f)
        outLowSurge = smooth(outLowSurge, targetLowSurge, attack = 0.22f, release = 0.06f)
        outHighTransient = smooth(outHighTransient, targetHighTransient, attack = 0.42f, release = 0.14f)
        outBreath = smooth(outBreath, targetBreath, attack = 0.10f, release = 0.05f)

        return AudioDynamics(
            lowEnergy = outLowEnergy,
            lowSurge = outLowSurge,
            highTransient = outHighTransient,
            overallBreath = outBreath
        )
    }

    private fun decayToIdle(): AudioDynamics {
        outLowEnergy = (outLowEnergy * 0.86f).let { if (it < 0.003f) 0f else it }
        outLowSurge = (outLowSurge * 0.84f).let { if (it < 0.003f) 0f else it }
        outHighTransient = (outHighTransient * 0.80f).let { if (it < 0.003f) 0f else it }
        outBreath = (outBreath * 0.86f).let { if (it < 0.003f) 0f else it }
        return AudioDynamics(
            lowEnergy = outLowEnergy,
            lowSurge = outLowSurge,
            highTransient = outHighTransient,
            overallBreath = outBreath
        )
    }

    private fun smooth(current: Float, target: Float, attack: Float, release: Float): Float {
        val coeff = if (target > current) attack else release
        return (current + (target - current) * coeff).coerceIn(0f, 1f)
    }
}
