package com.soundscapes.app

import com.soundscapes.app.audio.AudioDynamics
import com.soundscapes.app.audio.AudioDynamicsAnalyzer
import com.soundscapes.app.audio.SoundscapeSynthesizer
import com.soundscapes.app.model.Soundscape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

class SoundscapeSynthesizerTest {

    @Test
    fun allTwelveSoundscapesProduceBoundedStereoAudio() {
        assertEquals(12, Soundscape.all.size)

        for (soundscape in Soundscape.all) {
            val synth = SoundscapeSynthesizer(sampleRate = 44100, seed = 12345L)
            synth.selectSoundscape(soundscape, crossfade = false)
            synth.volume = 0.85f
            synth.setPlaying(true)

            val warmup = ShortArray(4096)
            repeat(10) { synth.renderPcm16(warmup) }

            val buffer = ShortArray(8192)
            synth.renderPcm16(buffer)

            var sumSqL = 0.0
            var sumSqR = 0.0
            var diffSum = 0.0
            var peak = 0

            for (i in 0 until buffer.size step 2) {
                val l = buffer[i].toInt()
                val r = buffer[i + 1].toInt()
                sumSqL += l.toDouble() * l
                sumSqR += r.toDouble() * r
                diffSum += abs(l - r)
                peak = maxOf(peak, abs(l), abs(r))
            }

            val frames = buffer.size / 2
            val rmsL = sqrt(sumSqL / frames)
            val rmsR = sqrt(sumSqR / frames)

            assertTrue("Expected audible left channel for ${soundscape.title}, got rms=$rmsL", rmsL > 80.0)
            assertTrue("Expected audible right channel for ${soundscape.title}, got rms=$rmsR", rmsR > 80.0)
            assertTrue("Expected stereo separation for ${soundscape.title}", diffSum / frames > 20.0)
            assertTrue("Expected bounded peak for ${soundscape.title}, got $peak", peak <= 32767)
        }
    }

    @Test
    fun pausedSynthesizerFadesCleanlyToSilence() {
        val synth = SoundscapeSynthesizer(sampleRate = 44100, seed = 42L)
        synth.selectSoundscape(Soundscape.THUNDERSTORM, crossfade = false)
        synth.setPlaying(true)

        val chunk = ShortArray(4096)
        repeat(18) { synth.renderPcm16(chunk) }
        assertTrue(synth.currentEnvelopeLevel() > 0.9f)

        synth.setPlaying(false)
        repeat(20) { synth.renderPcm16(chunk) }
        assertEquals(0f, synth.currentEnvelopeLevel(), 0.001f)

        val silentBuffer = ShortArray(2048)
        synth.renderPcm16(silentBuffer)
        assertTrue(silentBuffer.all { it == 0.toShort() })
    }

    @Test
    fun crossfadeBetweenSoundscapesRemainsSmoothAndAudible() {
        val synth = SoundscapeSynthesizer(sampleRate = 44100, seed = 99L)
        synth.selectSoundscape(Soundscape.OCEAN, crossfade = false)
        synth.setPlaying(true)

        val buf = ShortArray(4096)
        repeat(16) { synth.renderPcm16(buf) }

        synth.selectSoundscape(Soundscape.CITY_NIGHT, crossfade = true)
        assertEquals(Soundscape.CITY_NIGHT, synth.currentSoundscape())

        repeat(20) {
            synth.renderPcm16(buf)
            val maxSample = buf.maxOf { abs(it.toInt()) }
            assertTrue("Audio should remain active throughout crossfade", maxSample > 100)
        }
    }

    @Test
    fun twoSoundBlendingCombinesLayersSmoothlyWithinBounds() {
        val synth = SoundscapeSynthesizer(sampleRate = 44100, seed = 2026L)
        synth.selectSoundscape(Soundscape.THUNDERSTORM, crossfade = false)
        synth.selectSecondarySoundscape(Soundscape.CITY_NIGHT)
        synth.blendMix = 0.5f
        synth.volume = 0.85f
        synth.setPlaying(true)

        val buf = ShortArray(4096)
        repeat(18) { synth.renderPcm16(buf) }

        val peak = buf.maxOf { abs(it.toInt()) }
        assertTrue("Expected audible blended audio, got peak=$peak", peak > 500)
        assertTrue("Expected non-clipping blended audio, got peak=$peak", peak <= 32767)
        assertEquals(Soundscape.CITY_NIGHT, synth.currentSecondarySoundscape())
    }

    @Test
    fun audioDynamicsAnalyzerTracksSwellsAndDecaysCleanlyOnSilence() {
        val synth = SoundscapeSynthesizer(sampleRate = 44100, seed = 777L)
        synth.selectSoundscape(Soundscape.FIREPLACE, crossfade = false)
        synth.selectSecondarySoundscape(Soundscape.THUNDERSTORM)
        synth.blendMix = 0.45f
        synth.setPlaying(true)

        val analyzer = AudioDynamicsAnalyzer()
        val buf = ShortArray(2048)
        var maxBreath = 0f
        var maxLowEnergy = 0f
        var lastDynamics = AudioDynamics.IDLE

        repeat(40) {
            synth.renderPcm16(buf)
            lastDynamics = analyzer.analyzeInterleavedPcm16(buf)
            assertTrue(lastDynamics.lowEnergy in 0f..1f)
            assertTrue(lastDynamics.lowSurge in 0f..1f)
            assertTrue(lastDynamics.highTransient in 0f..1f)
            assertTrue(lastDynamics.overallBreath in 0f..1f)
            if (lastDynamics.overallBreath > maxBreath) maxBreath = lastDynamics.overallBreath
            if (lastDynamics.lowEnergy > maxLowEnergy) maxLowEnergy = lastDynamics.lowEnergy
        }

        assertTrue("Expected active ambient breath, got $maxBreath", maxBreath > 0.08f)
        assertTrue("Expected active low energy, got $maxLowEnergy", maxLowEnergy > 0.05f)

        val silence = ShortArray(2048)
        repeat(80) {
            lastDynamics = analyzer.analyzeInterleavedPcm16(silence)
        }
        assertEquals(AudioDynamics.IDLE, lastDynamics)
    }

    @Test
    fun touchInteractionsAcrossAllSoundscapesRemainBoundedAndAudible() {
        for (soundscape in Soundscape.all) {
            val synth = SoundscapeSynthesizer(sampleRate = 44100, seed = 4096L)
            synth.selectSoundscape(soundscape, crossfade = false)
            synth.volume = 0.85f
            synth.setPlaying(true)

            val chunk = ShortArray(4096)
            repeat(6) { synth.renderPcm16(chunk) }

            // Upper-left strong touch (summons thunder, sky bird, high notes, horn, etc.)
            synth.triggerTouch(normX = 0.25f, normY = 0.22f, intensity = 0.90f)
            var peak = 0
            var sumSq = 0.0
            var samples = 0
            repeat(8) {
                synth.renderPcm16(chunk)
                for (s in chunk) {
                    val v = abs(s.toInt())
                    if (v > peak) peak = v
                    sumSq += s.toDouble() * s.toDouble()
                    samples++
                }
            }

            // Lower-right gentler drag touch (raindrops, rail joint, lower notes, leaf rustle, etc.)
            synth.triggerTouch(normX = 0.78f, normY = 0.76f, intensity = 0.55f)
            repeat(8) {
                synth.renderPcm16(chunk)
                for (s in chunk) {
                    val v = abs(s.toInt())
                    if (v > peak) peak = v
                    sumSq += s.toDouble() * s.toDouble()
                    samples++
                }
            }

            val rms = sqrt(sumSq / samples)
            assertTrue("Expected audible touch audio for ${soundscape.title}, got rms=$rms", rms > 80.0)
            assertTrue("Expected bounded touch peak for ${soundscape.title}, got $peak", peak <= 32767)
        }
    }
}
