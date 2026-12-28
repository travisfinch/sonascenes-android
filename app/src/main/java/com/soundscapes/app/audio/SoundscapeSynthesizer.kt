package com.soundscapes.app.audio

import com.soundscapes.app.model.Soundscape
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Pure Kotlin real-time stereo procedural DSP synthesizer for all twelve Soundscapes.
 *
 * Features:
 * - Seamless, non-looping 44.1 kHz stereo synthesis with zero external audio files
 * - Equal-power crossfade when switching primary soundscapes
 * - True two-sound blending with an independent secondary generator pool and smooth mix ramping
 * - Adjustable warmth/brightness tone filter, DC blocker, and soft limiter
 */
class SoundscapeSynthesizer(
    val sampleRate: Int = DEFAULT_SAMPLE_RATE,
    seed: Long = 20261210L
) {
    companion object {
        const val DEFAULT_SAMPLE_RATE = 44100
        private const val TWO_PI = 2.0 * PI
    }

    @Volatile
    private var primarySoundscape: Soundscape = Soundscape.THUNDERSTORM

    @Volatile
    private var previousSoundscape: Soundscape? = null

    @Volatile
    private var crossfadeProgress: Float = 1f

    @Volatile
    private var secondarySoundscape: Soundscape? = null

    /**
     * Secondary layer blend balance [0f..1f]:
     * 0f = 100% primary, 0.5f = equal 50/50 blend, 1f = secondary dominant.
     */
    @Volatile
    var blendMix: Float = 0.38f

    private var currentSecondaryWeight: Float = 0f

    @Volatile
    private var targetGain: Float = 0f

    private var currentGain: Float = 0f

    /**
     * Master volume [0f, 1f].
     */
    @Volatile
    var volume: Float = 0.78f

    // Primary and secondary stateful generator pools so dual-layer blending is always phase-independent
    private val primaryGenerators: Map<Soundscape, AmbientGenerator> = createGeneratorPool(sampleRate, seed)
    private val secondaryGenerators: Map<Soundscape, AmbientGenerator> = createGeneratorPool(sampleRate, seed + 5000L)

    // Gentle DC blocker state (stereo)
    private var dcPrevInL = 0.0
    private var dcPrevOutL = 0.0
    private var dcPrevInR = 0.0
    private var dcPrevOutR = 0.0

    private val crossfadeStep: Float = 1f / (sampleRate * 1.4f) // 1.4s smooth crossfade
    private val gainFadeStep: Float = 1f / (sampleRate * 0.65f) // 0.65s gentle fade-in/out
    private val blendRampStep: Float = 1f / (sampleRate * 0.45f) // 0.45s click-free blend ramp

    fun selectSoundscape(soundscape: Soundscape, crossfade: Boolean = true) {
        if (soundscape == primarySoundscape) return
        if (crossfade && currentGain > 0.001f) {
            previousSoundscape = primarySoundscape
            primarySoundscape = soundscape
            crossfadeProgress = 0f
        } else {
            previousSoundscape = null
            primarySoundscape = soundscape
            crossfadeProgress = 1f
        }
    }

    fun selectSecondarySoundscape(soundscape: Soundscape?) {
        secondarySoundscape = soundscape
    }

    fun setPlaying(playing: Boolean) {
        targetGain = if (playing) 1f else 0f
    }

    fun currentSoundscape(): Soundscape = primarySoundscape

    fun currentSecondarySoundscape(): Soundscape? = secondarySoundscape

    @Volatile
    private var pendingTouchFlag: Boolean = false

    @Volatile
    private var pendingTouchX: Double = 0.5

    @Volatile
    private var pendingTouchY: Double = 0.5

    @Volatile
    private var pendingTouchIntensity: Double = 0.0

    fun triggerTouch(normX: Float, normY: Float, intensity: Float) {
        pendingTouchX = normX.coerceIn(0f, 1f).toDouble()
        pendingTouchY = normY.coerceIn(0f, 1f).toDouble()
        pendingTouchIntensity = intensity.coerceIn(0f, 1f).toDouble()
        pendingTouchFlag = true
    }

    /**
     * Renders interleaved stereo 16-bit PCM frames into [buffer].
     * Buffer length must be even (L, R pairs).
     */
    fun renderPcm16(buffer: ShortArray, sampleCount: Int = buffer.size) {
        val frames = sampleCount / 2
        val activePrimary = primarySoundscape
        val activeGen = primaryGenerators.getValue(activePrimary)
        val prevGen = previousSoundscape?.let { primaryGenerators.getValue(it) }

        if (pendingTouchFlag) {
            pendingTouchFlag = false
            activeGen.onTouch(pendingTouchX, pendingTouchY, pendingTouchIntensity)
        }

        val activeSecondary = secondarySoundscape?.takeIf { it != activePrimary }
        val secondaryGen = activeSecondary?.let { secondaryGenerators.getValue(it) }
        val targetSecWeight = if (secondaryGen != null) blendMix.coerceIn(0f, 1f) else 0f

        val targetVol = volume.coerceIn(0f, 1f).toDouble()

        val pairPrimary = DoubleArray(2)
        val pairPrev = DoubleArray(2)
        val pairSecondary = DoubleArray(2)

        for (i in 0 until frames) {
            // Smooth master play/pause envelope
            if (currentGain < targetGain) {
                currentGain = (currentGain + gainFadeStep).coerceAtMost(targetGain)
            } else if (currentGain > targetGain) {
                currentGain = (currentGain - gainFadeStep).coerceAtLeast(targetGain)
            }

            if (currentGain <= 0.0001f && targetGain <= 0.0001f) {
                buffer[i * 2] = 0
                buffer[i * 2 + 1] = 0
                continue
            }

            activeGen.nextStereo(pairPrimary)
            var left = pairPrimary[0]
            var right = pairPrimary[1]

            if (prevGen != null && crossfadeProgress < 1f) {
                prevGen.nextStereo(pairPrev)
                crossfadeProgress = (crossfadeProgress + crossfadeStep).coerceAtMost(1f)
                val angle = crossfadeProgress * (PI * 0.5)
                val fadeIn = sin(angle)
                val fadeOut = cos(angle)
                left = left * fadeIn + pairPrev[0] * fadeOut
                right = right * fadeIn + pairPrev[1] * fadeOut
                if (crossfadeProgress >= 1f) {
                    previousSoundscape = null
                }
            }

            // Smooth equal-power two-sound blending
            if (currentSecondaryWeight < targetSecWeight) {
                currentSecondaryWeight = (currentSecondaryWeight + blendRampStep).coerceAtMost(targetSecWeight)
            } else if (currentSecondaryWeight > targetSecWeight) {
                currentSecondaryWeight = (currentSecondaryWeight - blendRampStep).coerceAtLeast(targetSecWeight)
            }

            if (secondaryGen != null && currentSecondaryWeight > 0.0005f) {
                secondaryGen.nextStereo(pairSecondary)
                val mixAngle = currentSecondaryWeight * (PI * 0.5)
                val primaryGain = cos(mixAngle)
                val secGain = sin(mixAngle)
                left = left * primaryGain + pairSecondary[0] * secGain
                right = right * primaryGain + pairSecondary[1] * secGain
            }

            // DC blocking filter (~5 Hz)
            val dcOutL = left - dcPrevInL + 0.9992 * dcPrevOutL
            dcPrevInL = left
            dcPrevOutL = dcOutL

            val dcOutR = right - dcPrevInR + 0.9992 * dcPrevOutR
            dcPrevInR = right
            dcPrevOutR = dcOutR

            val gain = currentGain.toDouble() * targetVol
            val finalL = tanh(dcOutL * gain * 1.15)
            val finalR = tanh(dcOutR * gain * 1.15)

            buffer[i * 2] = (finalL * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
            buffer[i * 2 + 1] = (finalR * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
        }
    }

    fun currentEnvelopeLevel(): Float = currentGain

    private fun createGeneratorPool(sampleRate: Int, baseSeed: Long): Map<Soundscape, AmbientGenerator> = mapOf(
        Soundscape.FIREPLACE to FireplaceGenerator(sampleRate, Random(baseSeed + 1)),
        Soundscape.FOREST to ForestGenerator(sampleRate, Random(baseSeed + 2)),
        Soundscape.NIGHT to NightGenerator(sampleRate, Random(baseSeed + 3)),
        Soundscape.OCEAN to OceanGenerator(sampleRate, Random(baseSeed + 4)),
        Soundscape.THUNDERSTORM to RainThunderGenerator(sampleRate, Random(baseSeed + 5)),
        Soundscape.WATERFALL to WaterfallGenerator(sampleRate, Random(baseSeed + 6)),
        Soundscape.SOFT_NOISE to SoftNoiseGenerator(sampleRate, Random(baseSeed + 7)),
        Soundscape.CITY_NIGHT to CityNightGenerator(sampleRate, Random(baseSeed + 8)),
        Soundscape.DARK_NOISE to DarkNoiseGenerator(sampleRate, Random(baseSeed + 9)),
        Soundscape.WINTER_WIND to WinterWindGenerator(sampleRate, Random(baseSeed + 10)),
        Soundscape.RESONANCE to ResonanceGenerator(sampleRate, Random(baseSeed + 11)),
        Soundscape.NIGHT_TRAIN to NightTrainGenerator(sampleRate, Random(baseSeed + 12))
    )

    // -------------------------------------------------------------------------
    // Internal DSP Building Blocks
    // -------------------------------------------------------------------------

    private interface AmbientGenerator {
        fun nextStereo(out: DoubleArray)
        fun onTouch(normX: Double, normY: Double, intensity: Double) {}
    }

    private class PinkNoise(private val rng: Random) {
        private var b0 = 0.0
        private var b1 = 0.0
        private var b2 = 0.0
        private var b3 = 0.0
        private var b4 = 0.0
        private var b5 = 0.0
        private var b6 = 0.0

        fun next(): Double {
            val white = rng.nextDouble() * 2.0 - 1.0
            b0 = 0.99886 * b0 + white * 0.0555179
            b1 = 0.99332 * b1 + white * 0.0750759
            b2 = 0.96900 * b2 + white * 0.1538520
            b3 = 0.86650 * b3 + white * 0.3104856
            b4 = 0.55000 * b4 + white * 0.5329522
            b5 = -0.7616 * b5 - white * 0.0168980
            val out = (b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362) * 0.11
            b6 = white * 0.115926
            return out
        }
    }

    private class BrownNoise(private val rng: Random, private val leak: Double = 0.996) {
        private var state = 0.0
        fun next(): Double {
            val white = rng.nextDouble() * 2.0 - 1.0
            state = (state * leak + white * 0.045).coerceIn(-1.0, 1.0)
            return state
        }
    }

    private class StateVariableFilter(private val sampleRate: Int) {
        private var low = 0.0
        private var band = 0.0

        fun processBandPass(input: Double, freqHz: Double, q: Double): Double {
            val f = (2.0 * sin(PI * freqHz.coerceIn(28.0, sampleRate * 0.35) / sampleRate))
            val damp = (1.0 / q.coerceIn(0.5, 16.0))
            low += f * band
            val high = input - low - damp * band
            band += f * high
            return band
        }

        fun processLowPass(input: Double, freqHz: Double, q: Double = 0.8): Double {
            val f = (2.0 * sin(PI * freqHz.coerceIn(28.0, sampleRate * 0.35) / sampleRate))
            val damp = (1.0 / q.coerceIn(0.5, 10.0))
            low += f * band
            val high = input - low - damp * band
            band += f * high
            return low
        }
    }

    private class OnePoleLowPass(private val sampleRate: Int) {
        private var state = 0.0
        fun process(input: Double, cutoffHz: Double): Double {
            val c = (TWO_PI * cutoffHz.coerceIn(15.0, sampleRate * 0.40) / sampleRate).coerceIn(0.0, 0.99)
            state += c * (input - state)
            return state
        }
    }

    // 1. SOFT NOISE: Silky warm velvet pink-peach acoustic shield (double-filtered, zero harsh static)
    private class SoftNoiseGenerator(
        private val sampleRate: Int,
        private val rng: Random
    ) : AmbientGenerator {
        private val pinkL = PinkNoise(rng)
        private val pinkR = PinkNoise(rng)
        private val brownL = BrownNoise(rng, 0.9945)
        private val brownR = BrownNoise(rng, 0.9945)
        private val lpL = StateVariableFilter(sampleRate)
        private val lpR = StateVariableFilter(sampleRate)
        private val silkL = OnePoleLowPass(sampleRate)
        private val silkR = OnePoleLowPass(sampleRate)
        private var lfoPhase = 0.0
        private var touchWarmthEnv = 0.0
        private var touchBrightTarget = 0.5

        override fun onTouch(normX: Double, normY: Double, intensity: Double) {
            touchWarmthEnv = (touchWarmthEnv + 0.55 * intensity).coerceAtMost(1.0)
            touchBrightTarget = (1.0 - normY).coerceIn(0.0, 1.0)
        }

        override fun nextStereo(out: DoubleArray) {
            lfoPhase += TWO_PI * 0.038 / sampleRate
            if (lfoPhase > TWO_PI) lfoPhase -= TWO_PI
            val touchBoost = touchWarmthEnv * (220.0 + 420.0 * touchBrightTarget)
            touchWarmthEnv *= 0.99993
            val cutoff = 880.0 + 180.0 * sin(lfoPhase) + touchBoost

            val rawL = pinkL.next() * 0.56 + brownL.next() * 0.58
            val rawR = pinkR.next() * 0.56 + brownR.next() * 0.58

            val filtL = silkL.process(lpL.processLowPass(rawL, cutoff, 0.68), 1150.0 + touchBoost * 0.6)
            val filtR = silkR.process(lpR.processLowPass(rawR, cutoff * 1.03, 0.68), 1180.0 + touchBoost * 0.6)

            out[0] = (filtL * 0.84 + filtR * 0.16) * (0.86 + touchWarmthEnv * 0.10)
            out[1] = (filtR * 0.84 + filtL * 0.16) * (0.86 + touchWarmthEnv * 0.10)
        }
    }

    // 2. THUNDERSTORM: Calm steady rain curtain, sparse gentle raindrop patter & rich audible rolling thunder
    private class RainThunderGenerator(
        private val sampleRate: Int,
        private val rng: Random
    ) : AmbientGenerator {
        private val pinkL = PinkNoise(rng)
        private val pinkR = PinkNoise(rng)
        private val thunderPinkL = PinkNoise(rng)
        private val thunderPinkR = PinkNoise(rng)
        private val brownL = BrownNoise(rng, 0.9968)
        private val brownR = BrownNoise(rng, 0.9968)
        private val bodyL = OnePoleLowPass(sampleRate)
        private val bodyR = OnePoleLowPass(sampleRate)
        private val sheenL = StateVariableFilter(sampleRate)
        private val sheenR = StateVariableFilter(sampleRate)
        private val thunderSubL = StateVariableFilter(sampleRate)
        private val thunderSubR = StateVariableFilter(sampleRate)
        private val thunderBodyL = StateVariableFilter(sampleRate)
        private val thunderBodyR = StateVariableFilter(sampleRate)
        private val thunderCrackL = StateVariableFilter(sampleRate)
        private val thunderCrackR = StateVariableFilter(sampleRate)
        private var intensityPhase = 0.0

        // Sparse, gentle 3-voice raindrop accents (not frantic or overpowering)
        private val dropCount = 3
        private val dropEnv = DoubleArray(dropCount)
        private val dropFreq = DoubleArray(dropCount) { 1400.0 }
        private val dropPhase = DoubleArray(dropCount)
        private val dropPan = DoubleArray(dropCount) { 0.5 }

        // Multi-band thunder roll (first distant rumble arrives ~1.8s after start so it's immediately present)
        private var thunderActive = false
        private var thunderSample = 0
        private var thunderDuration = 1
        private var thunderCooldown = (sampleRate * 1.8).toInt()
        private var thunderPan = 0.45
        private var thunderStrength = 0.85
        private var thunderEchoRate = 2.4

        override fun onTouch(normX: Double, normY: Double, intensity: Double) {
            val pan = normX.coerceIn(0.12, 0.88)
            // Initial/strong touch summons a distant rolling thunderclap (rate-limited gracefully)
            if (intensity >= 0.72 && (!thunderActive || thunderSample > (sampleRate * 1.4).toInt())) {
                thunderActive = true
                thunderSample = 0
                thunderDuration = (sampleRate * (4.4 + rng.nextDouble() * 2.2)).toInt()
                thunderPan = pan
                thunderStrength = 0.88 + rng.nextDouble() * 0.28
                thunderEchoRate = 2.0 + rng.nextDouble() * 1.8
                thunderCooldown = (sampleRate * (7.0 + rng.nextDouble() * 5.0)).toInt()
            } else {
                // Gentle drag spawns crisp stereo raindrop splashes at your finger
                for (v in 0 until dropCount) {
                    if (dropEnv[v] < 0.015) {
                        dropEnv[v] = 0.055 + intensity * 0.045
                        dropFreq[v] = 1100.0 + (1.0 - normY) * 1400.0 + rng.nextDouble() * 300.0
                        dropPhase[v] = 0.0
                        dropPan[v] = pan
                        break
                    }
                }
            }
        }

        override fun nextStereo(out: DoubleArray) {
            intensityPhase += TWO_PI * 0.045 / sampleRate
            if (intensityPhase > TWO_PI) intensityPhase -= TWO_PI
            val swell = 0.88 + 0.12 * sin(intensityPhase)

            val pL = pinkL.next()
            val pR = pinkR.next()

            // Calm, steady, soft rainfall leaving generous headroom for rolling thunder
            val washL = bodyL.process(pL, 480.0) * 0.34 + sheenL.processBandPass(pL, 1450.0, 0.72) * 0.14
            val washR = bodyR.process(pR, 510.0) * 0.34 + sheenR.processBandPass(pR, 1540.0, 0.72) * 0.14

            // Gentle, occasional individual raindrop accents (~10-14 soft drops/sec total)
            var dropsL = 0.0
            var dropsR = 0.0
            for (v in 0 until dropCount) {
                if (dropEnv[v] < 0.001 && rng.nextDouble() < 0.000095) {
                    dropEnv[v] = 0.025 + rng.nextDouble() * 0.038
                    dropFreq[v] = 1150.0 + rng.nextDouble() * 1450.0
                    dropPhase[v] = 0.0
                    dropPan[v] = 0.12 + rng.nextDouble() * 0.76
                }
                if (dropEnv[v] > 0.0004) {
                    dropPhase[v] += TWO_PI * dropFreq[v] / sampleRate
                    val sig = sin(dropPhase[v]) * dropEnv[v]
                    dropsL += sig * (1.0 - dropPan[v])
                    dropsR += sig * dropPan[v]
                    dropEnv[v] *= 0.992
                }
            }

            // Full-bodied rolling thunder: audible chest/tablet-speaker rumble (120-260 Hz) + deep sub + initial crack
            var tL = 0.0
            var tR = 0.0
            if (!thunderActive) {
                thunderCooldown--
                if (thunderCooldown <= 0) {
                    thunderActive = true
                    thunderSample = 0
                    thunderDuration = (sampleRate * (5.0 + rng.nextDouble() * 3.8)).toInt()
                    thunderPan = 0.22 + rng.nextDouble() * 0.56
                    thunderStrength = 0.72 + rng.nextDouble() * 0.36
                    thunderEchoRate = 1.9 + rng.nextDouble() * 1.4
                }
            } else {
                val progress = thunderSample.toDouble() / thunderDuration.toDouble()
                val attack = (progress / 0.07).coerceAtMost(1.0)
                val decay = (1.0 - progress).pow(1.45)
                // Multi-peak rolling thunder echo envelope
                val rollMod = 0.52 +
                    0.30 * (0.5 + 0.5 * sin(progress * TWO_PI * thunderEchoRate)) +
                    0.18 * (0.5 + 0.5 * cos(progress * TWO_PI * (thunderEchoRate * 2.15) + 0.7))
                val env = attack * decay * rollMod * thunderStrength

                // Initial distant crackle/clap in first ~18% of thunder strike
                val crackEnv = if (progress < 0.22) {
                    val u = progress / 0.22
                    sin(PI * u).pow(1.4) * thunderStrength * 0.65
                } else {
                    0.0
                }

                val tpL = thunderPinkL.next()
                val tpR = thunderPinkR.next()
                val tbL = brownL.next()
                val tbR = brownR.next()

                // Deep sub rumble (65-115 Hz)
                val subL = thunderSubL.processLowPass(tbL * 0.7 + tpL * 0.5, 70.0 + 48.0 * (1.0 - progress), 0.85) * 1.35
                val subR = thunderSubR.processLowPass(tbR * 0.7 + tpR * 0.5, 74.0 + 45.0 * (1.0 - progress), 0.85) * 1.35
                // Warm audible rumble body (125-270 Hz from PinkNoise so tablet speakers clearly reproduce it!)
                val rumbleL = thunderBodyL.processBandPass(tpL, 130.0 + 130.0 * (1.0 - progress), 0.90) * 1.25
                val rumbleR = thunderBodyR.processBandPass(tpR, 142.0 + 125.0 * (1.0 - progress), 0.90) * 1.25
                // Distant upper-mid thunder crack rolling into echoes (290-540 Hz)
                val crackL = thunderCrackL.processBandPass(tpL, 310.0 + 220.0 * (1.0 - progress), 1.1) * crackEnv
                val crackR = thunderCrackR.processBandPass(tpR, 335.0 + 210.0 * (1.0 - progress), 1.1) * crackEnv

                tL = ((subL + rumbleL) * env + crackL) * (1.20 - thunderPan * 0.45)
                tR = ((subR + rumbleR) * env + crackR) * (0.75 + thunderPan * 0.45)

                thunderSample++
                if (thunderSample >= thunderDuration) {
                    thunderActive = false
                    thunderCooldown = (sampleRate * (5.5 + rng.nextDouble() * 7.5)).toInt()
                }
            }

            out[0] = (washL * swell + dropsL + tL) * 0.92
            out[1] = (washR * swell + dropsR + tR) * 0.92
        }
    }

    // 3. OCEAN: Organic, non-repetitive randomized wave sets with varying duration, height, gaps & shore direction
    private class OceanGenerator(
        private val sampleRate: Int,
        private val rng: Random
    ) : AmbientGenerator {
        private val pinkL = PinkNoise(rng)
        private val pinkR = PinkNoise(rng)
        private val brownL = BrownNoise(rng, 0.996)
        private val brownR = BrownNoise(rng, 0.996)
        private val swellL = StateVariableFilter(sampleRate)
        private val swellR = StateVariableFilter(sampleRate)
        private val foamL = StateVariableFilter(sampleRate)
        private val foamR = StateVariableFilter(sampleRate)
        private val troughL = OnePoleLowPass(sampleRate)
        private val troughR = OnePoleLowPass(sampleRate)

        // Two overlapping independent randomized wave generators so no two waves ever repeat identically
        private class WaveVoice(
            private val sampleRate: Int,
            private val rng: Random,
            initialDelaySec: Double
        ) {
            var active = false
            var sampleIdx = 0
            var duration = 1
            var peakPos = 0.42
            var strength = 0.8
            var foamAmount = 0.35
            var panStart = 0.35
            var panEnd = 0.65
            var cooldown = (sampleRate * initialDelaySec).toInt()

            var bodyEnv = 0.0
            var foamEnv = 0.0
            var pan = 0.5

            fun step() {
                if (!active) {
                    bodyEnv = 0.0
                    foamEnv = 0.0
                    cooldown--
                    if (cooldown <= 0) {
                        active = true
                        sampleIdx = 0
                        duration = (sampleRate * (6.2 + rng.nextDouble() * 6.8)).toInt()
                        peakPos = 0.32 + rng.nextDouble() * 0.16
                        strength = 0.48 + rng.nextDouble() * 0.62
                        foamAmount = (strength - 0.35).coerceAtLeast(0.08) * (0.32 + rng.nextDouble() * 0.28)
                        val leftToRight = rng.nextBoolean()
                        val spread = 0.16 + rng.nextDouble() * 0.24
                        panStart = if (leftToRight) (0.5 - spread) else (0.5 + spread)
                        panEnd = if (leftToRight) (0.5 + spread) else (0.5 - spread)
                    }
                    return
                }

                val u = sampleIdx.toDouble() / duration.toDouble()
                // Smooth asymmetric rise to crest, longer receding shore wash
                val shape = if (u < peakPos) {
                    sin((u / peakPos) * (PI * 0.5)).pow(1.7)
                } else {
                    cos(((u - peakPos) / (1.0 - peakPos)) * (PI * 0.5)).pow(2.1)
                }
                bodyEnv = shape * strength

                // Sparkling foam breaks right at the crest and lingers softly into the receding wash
                val foamCenter = (peakPos + 0.07).coerceAtMost(0.65)
                val foamWidth = 0.28
                val dist = ((u - foamCenter) / foamWidth)
                foamEnv = if (dist > -1.0 && dist < 1.2) {
                    cos((dist.coerceIn(-1.0, 1.0)) * (PI * 0.5)).pow(2.4) * foamAmount
                } else {
                    0.0
                }
                pan = panStart + (panEnd - panStart) * u

                sampleIdx++
                if (sampleIdx >= duration) {
                    active = false
                    cooldown = (sampleRate * (0.9 + rng.nextDouble() * 4.2)).toInt()
                }
            }
        }

        private val waveA = WaveVoice(sampleRate, rng, initialDelaySec = 0.0)
        private val waveB = WaveVoice(sampleRate, rng, initialDelaySec = 4.6)
        private var touchSplashEnv = 0.0
        private var touchSplashPan = 0.5
        private val touchSplashFilter = StateVariableFilter(sampleRate)

        // Soft distant coastal seabird call triggered on sunset sky touches (normY < 0.45)
        private var gullActive = false
        private var gullProgress = 0.0
        private var gullDurationSec = 0.52
        private var gullPhase = 0.0
        private var gullBaseFreq = 1240.0
        private var gullPan = 0.5
        private var gullGain = 0.07

        override fun onTouch(normX: Double, normY: Double, intensity: Double) {
            val pan = normX.coerceIn(0.12, 0.88)
            if (normY < 0.45) {
                // Sky touch: summon a gentle distant coastal seabird call (non-spammy)
                if (!gullActive || gullProgress > 0.72) {
                    gullActive = true
                    gullProgress = 0.0
                    gullDurationSec = 0.44 + rng.nextDouble() * 0.22
                    gullPhase = 0.0
                    gullBaseFreq = 1120.0 + (1.0 - normY) * 280.0 + rng.nextDouble() * 140.0
                    gullPan = pan
                    gullGain = (0.045 + intensity * 0.032).coerceAtMost(0.082)
                }
            } else {
                // Sea touch: silky bioluminescent surf curl & frothy tide swell
                touchSplashEnv = (touchSplashEnv + 0.36 * intensity).coerceAtMost(0.58)
                touchSplashPan = pan
            }
        }

        override fun nextStereo(out: DoubleArray) {
            waveA.step()
            waveB.step()

            val totalBody = (0.14 + waveA.bodyEnv * 0.72 + waveB.bodyEnv * 0.52).coerceAtMost(1.18)
            val totalFoam = (waveA.foamEnv + waveB.foamEnv * 0.75).coerceAtMost(0.55)
            // Weighted shoreline stereo pan following the dominant active wave
            val weightSum = waveA.bodyEnv + waveB.bodyEnv + 0.001
            val dominantPan = (waveA.pan * waveA.bodyEnv + waveB.pan * waveB.bodyEnv) / weightSum

            val pL = pinkL.next()
            val pR = pinkR.next()
            val bL = brownL.next()
            val bR = brownR.next()

            // Calm hushed low coastal water between waves
            val calmL = troughL.process(bL, 165.0) * 0.34
            val calmR = troughR.process(bR, 175.0) * 0.34

            // Rolling ocean body opening smoothly as randomized waves crest
            val surfCutoff = 185.0 + 940.0 * totalBody
            val bodyL = swellL.processLowPass(pL * 0.44 + bL * 0.80, surfCutoff, 0.72) * totalBody * 0.90
            val bodyR = swellR.processLowPass(pR * 0.44 + bR * 0.80, surfCutoff * 1.03, 0.72) * totalBody * 0.90

            // Crisp bubbly receding shoreline foam fizz
            val fL = foamL.processBandPass(pL, 2050.0 + 750.0 * totalFoam, 0.85) * totalFoam
            val fR = foamR.processBandPass(pR, 2240.0 + 750.0 * totalFoam, 0.85) * totalFoam

            // Interactive touch bioluminescent tide swell
            var spL = 0.0
            var spR = 0.0
            if (touchSplashEnv > 0.001) {
                val sp = touchSplashFilter.processBandPass((pL + pR) * 0.5, 1480.0 + 1120.0 * touchSplashEnv, 0.88) * touchSplashEnv
                spL = sp * (1.0 - touchSplashPan) * 1.28
                spR = sp * touchSplashPan * 1.28
                touchSplashEnv *= 0.99978
            }

            // Interactive distant sunset seabird cry on sky touch
            var gL = 0.0
            var gR = 0.0
            if (gullActive) {
                gullProgress += 1.0 / (sampleRate * gullDurationSec)
                if (gullProgress >= 1.0) {
                    gullActive = false
                } else {
                    val u = gullProgress
                    val env = sin(PI * u).pow(1.35) * (1.0 - 0.30 * u)
                    // Natural arched coastal gull pitch glide: gentle rise then airy downward tail
                    val pitchContour = 1.0 + 0.14 * sin(PI * (u * 1.35).coerceAtMost(1.0)) - 0.24 * u * u
                    val freq = gullBaseFreq * pitchContour
                    gullPhase += TWO_PI * freq / sampleRate
                    val sig = (sin(gullPhase) * 0.76 + sin(gullPhase * 2.0) * 0.18 + sin(gullPhase * 3.0) * 0.06) * env * gullGain
                    gL = sig * (1.0 - gullPan) * 1.25
                    gR = sig * gullPan * 1.25
                }
            }

            val gainL = (1.18 - dominantPan * 0.36).coerceIn(0.75, 1.20)
            val gainR = (0.82 + dominantPan * 0.36).coerceIn(0.75, 1.20)
            out[0] = (calmL + (bodyL + fL) * gainL + spL + gL) * 0.88
            out[1] = (calmR + (bodyR + fR) * gainR + spR + gR) * 0.88
        }
    }

    // 4. WATERFALL: Deep continuous plunge-pool bass roar, liquid rushing sheet & aerated water bubbles
    private class WaterfallGenerator(
        private val sampleRate: Int,
        private val rng: Random
    ) : AmbientGenerator {
        private val brownL = BrownNoise(rng, 0.9966)
        private val brownR = BrownNoise(rng, 0.9966)
        private val pinkL = PinkNoise(rng)
        private val pinkR = PinkNoise(rng)
        private val plungeL = OnePoleLowPass(sampleRate)
        private val plungeR = OnePoleLowPass(sampleRate)
        private val plungeSubL = OnePoleLowPass(sampleRate)
        private val plungeSubR = OnePoleLowPass(sampleRate)
        private val cascadeL = StateVariableFilter(sampleRate)
        private val cascadeR = StateVariableFilter(sampleRate)
        private val sprayL = StateVariableFilter(sampleRate)
        private val sprayR = StateVariableFilter(sampleRate)

        private var swellPhaseA = 0.0
        private var swellPhaseB = 1.6

        // 4-voice polyphonic aerated water-bubble blips (upward pitch-chirping droplets in the plunge basin)
        private val bubbleCount = 4
        private val bubbleEnv = DoubleArray(bubbleCount)
        private val bubbleBaseFreq = DoubleArray(bubbleCount) { 520.0 }
        private val bubblePhase = DoubleArray(bubbleCount)
        private val bubbleProgress = DoubleArray(bubbleCount)
        private val bubblePan = DoubleArray(bubbleCount) { 0.5 }

        // Delicate crystalline gold dragonfly glitter-mist sparkle chimes (pentatonic)
        private val glintScale = doubleArrayOf(1174.66, 1318.51, 1567.98, 1760.0, 2093.0, 2349.32, 2637.02)
        private val glintCount = 4
        private val glintEnv = DoubleArray(glintCount)
        private val glintFreq = DoubleArray(glintCount) { 1760.0 }
        private val glintPhase = DoubleArray(glintCount)
        private val glintPan = DoubleArray(glintCount) { 0.5 }
        private var glintCursor = 0

        override fun onTouch(normX: Double, normY: Double, intensity: Double) {
            var spawned = 0
            for (b in 0 until bubbleCount) {
                if (bubbleEnv[b] < 0.02 && spawned < 1) {
                    bubbleEnv[b] = (0.12 + intensity * 0.10).coerceAtMost(0.22)
                    bubbleBaseFreq[b] = 440.0 + (1.0 - normY) * 480.0 + rng.nextDouble() * 200.0
                    bubblePhase[b] = 0.0
                    bubbleProgress[b] = 0.0
                    bubblePan[b] = (normX + (rng.nextDouble() - 0.5) * 0.12).coerceIn(0.12, 0.88)
                    spawned++
                }
            }
            // Spawn 1–2 delicate crystalline dragonfly glitter chimes mapped by touch height
            val notes = if (intensity > 0.72) 2 else 1
            val baseIdx = ((1.0 - normY) * (glintScale.size - 1)).toInt().coerceIn(0, glintScale.size - 1)
            for (n in 0 until notes) {
                val slot = glintCursor % glintCount
                glintCursor++
                val idx = (baseIdx + n * 2).coerceAtMost(glintScale.size - 1)
                glintFreq[slot] = glintScale[idx] * (0.996 + rng.nextDouble() * 0.008)
                glintEnv[slot] = (0.042 + intensity * 0.036) * (if (n == 0) 1.0 else 0.72)
                glintPhase[slot] = 0.0
                glintPan[slot] = (normX + (n - 0.5) * 0.14).coerceIn(0.10, 0.90)
            }
        }

        override fun nextStereo(out: DoubleArray) {
            swellPhaseA += TWO_PI * 0.105 / sampleRate
            swellPhaseB += TWO_PI * 0.071 / sampleRate
            if (swellPhaseA > TWO_PI) swellPhaseA -= TWO_PI
            if (swellPhaseB > TWO_PI) swellPhaseB -= TWO_PI

            val surge = 0.90 + 0.06 * sin(swellPhaseA) + 0.04 * cos(swellPhaseB)

            val pL = pinkL.next()
            val pR = pinkR.next()

            // Deep steady cavernous plunge-pool roar (~170 Hz, double-filtered so it never sounds like static)
            val roarL = plungeSubL.process(plungeL.process(brownL.next() * 0.92 + pL * 0.16, 210.0), 180.0) * 0.90
            val roarR = plungeSubR.process(plungeR.process(brownR.next() * 0.92 + pR * 0.16, 225.0), 190.0) * 0.90

            // Warm resonant mid-body of falling water column (~620 Hz)
            val fallL = cascadeL.processBandPass(pL, 610.0 + 70.0 * sin(swellPhaseA), 0.78) * 0.44
            val fallR = cascadeR.processBandPass(pR, 670.0 + 70.0 * cos(swellPhaseB), 0.78) * 0.44

            // Soft airy plunge-mist shimmer (subtle, not harsh static)
            val mistL = sprayL.processBandPass(pL, 1950.0, 0.85) * 0.15
            val mistR = sprayR.processBandPass(pR, 2120.0, 0.85) * 0.15

            // Polyphonic bubbling/tumbling water droplets in the jade basin
            var bubblesL = 0.0
            var bubblesR = 0.0
            for (b in 0 until bubbleCount) {
                if (bubbleEnv[b] < 0.002 && rng.nextDouble() < 0.00042) {
                    bubbleEnv[b] = 0.08 + rng.nextDouble() * 0.11
                    bubbleBaseFreq[b] = 380.0 + rng.nextDouble() * 580.0
                    bubblePhase[b] = 0.0
                    bubbleProgress[b] = 0.0
                    bubblePan[b] = 0.18 + rng.nextDouble() * 0.64
                }
                if (bubbleEnv[b] > 0.0008) {
                    bubbleProgress[b] = (bubbleProgress[b] + 1.0 / (sampleRate * 0.045)).coerceAtMost(1.0)
                    // Physical Minnaert bubble chirp sweeps upward in pitch as it rises/pops
                    val freq = bubbleBaseFreq[b] * (1.0 + 0.42 * bubbleProgress[b])
                    bubblePhase[b] += TWO_PI * freq / sampleRate
                    val sig = sin(bubblePhase[b]) * bubbleEnv[b] * sin(PI * bubbleProgress[b])
                    bubblesL += sig * (1.0 - bubblePan[b])
                    bubblesR += sig * bubblePan[b]
                    bubbleEnv[b] *= 0.9965
                    if (bubbleProgress[b] >= 1.0) bubbleEnv[b] = 0.0
                }
            }

            // Shimmering dragonfly glitter-mist sparkles
            var glintL = 0.0
            var glintR = 0.0
            for (g in 0 until glintCount) {
                val env = glintEnv[g]
                if (env > 0.0005) {
                    glintPhase[g] += TWO_PI * glintFreq[g] / sampleRate
                    val sig = (sin(glintPhase[g]) * 0.80 + sin(glintPhase[g] * 2.0) * 0.20) * env
                    glintL += sig * (1.0 - glintPan[g]) * 1.20
                    glintR += sig * glintPan[g] * 1.20
                    glintEnv[g] *= 0.99982
                }
            }

            out[0] = ((roarL + fallL + mistL) * surge + bubblesL * 0.85 + glintL) * 0.88
            out[1] = ((roarR + fallR + mistR) * surge + bubblesR * 0.85 + glintR) * 0.88
        }
    }

    // 5. FIREPLACE: Physically modeled indoor hearth — breathy lapping flames, single-sample wood-fracture
    //    impulse crackles in organic bark-split clusters, coupled woody resin pops & warm firebox reflections
    private class FireplaceGenerator(
        private val sampleRate: Int,
        private val rng: Random
    ) : AmbientGenerator {
        private val brownL = BrownNoise(rng, 0.9974)
        private val brownR = BrownNoise(rng, 0.9974)
        private val pink = PinkNoise(rng)

        // Breathy lapping flame convection filters
        private val emberWarmL = OnePoleLowPass(sampleRate)
        private val emberWarmR = OnePoleLowPass(sampleRate)
        private val lapEnvFilter = OnePoleLowPass(sampleRate)
        private val lapBandL = StateVariableFilter(sampleRate)
        private val lapBandR = StateVariableFilter(sampleRate)
        private var flameLfo = 0.0

        // 4 wood-fracture impulse resonators (single-sample Dirac spikes, lightly damped dual-mode wood decay)
        private val voiceCount = 4
        private val snapResonatorsA = Array(voiceCount) { StateVariableFilter(sampleRate) }
        private val snapResonatorsB = Array(voiceCount) { StateVariableFilter(sampleRate) }
        private val bodyResonators = Array(voiceCount) { StateVariableFilter(sampleRate) }
        private val voiceSnapFreq = DoubleArray(voiceCount) { 2400.0 }
        private val voiceSnapQ = DoubleArray(voiceCount) { 1.15 }
        private val voiceBodyFreq = DoubleArray(voiceCount) { 460.0 }
        private val voiceBodyGain = DoubleArray(voiceCount) { 0.0 }
        private val voicePan = DoubleArray(voiceCount) { 0.5 }
        private val voiceImpulse = DoubleArray(voiceCount)
        private var nextVoice = 0

        // Organic bark-split cluster scheduler (real logs crackle in uneven mini-bursts with quiet pauses)
        private var clusterWait = (sampleRate * 0.14).toInt()
        private var clusterRemaining = 0
        private var clusterPan = 0.5

        // Delicate continuous bed of tiny warm glowing-ember micro-ticks
        private val microTickFilter = StateVariableFilter(sampleRate)
        private var microTickFreq = 3200.0
        private var microTickQ = 1.1
        private var microTickPan = 0.5
        private var microTickImpulse = 0.0

        // Subtle brick/stone firebox early-reflection cavity (~1.8ms - 4.3ms warm indoor bounce)
        private val delaySize = 256
        private val delayMask = delaySize - 1
        private val cavityBufL = DoubleArray(delaySize)
        private val cavityBufR = DoubleArray(delaySize)
        private var cavityIdx = 0
        private val cavityDampL = OnePoleLowPass(sampleRate)
        private val cavityDampR = OnePoleLowPass(sampleRate)

        private fun triggerWoodFracture(isResinPop: Boolean, panCenter: Double) {
            val v = nextVoice
            nextVoice = (nextVoice + 1) % voiceCount
            val sign = if (rng.nextBoolean()) 1.0 else -1.0
            if (isResinPop) {
                // Warm hollow oak/birch sap pop: dry wood split + audible hollow timber body resonance
                voiceImpulse[v] = sign * (1.55 + rng.nextDouble() * 1.15)
                voiceSnapFreq[v] = 1450.0 + rng.nextDouble() * 1550.0
                voiceSnapQ[v] = 0.90 + rng.nextDouble() * 0.55
                voiceBodyFreq[v] = 330.0 + rng.nextDouble() * 320.0
                // Compensate SVF bandpass frequency scaling (~f) so 330-650 Hz hollow log thump is clearly warm
                val bodyComp = (2200.0 / voiceBodyFreq[v]).coerceIn(2.0, 5.2)
                voiceBodyGain[v] = (0.48 + rng.nextDouble() * 0.28) * bodyComp
            } else {
                // Dry cellulose bark/fiber snap: razor-crisp, non-tonal woody crack with subtle timber body
                voiceImpulse[v] = sign * (0.60 + rng.nextDouble() * 1.25)
                voiceSnapFreq[v] = 1750.0 + rng.nextDouble() * 2750.0
                voiceSnapQ[v] = 0.85 + rng.nextDouble() * 0.68
                voiceBodyFreq[v] = 520.0 + rng.nextDouble() * 440.0
                val bodyComp = (2200.0 / voiceBodyFreq[v]).coerceIn(1.6, 3.6)
                voiceBodyGain[v] = (0.14 + rng.nextDouble() * 0.16) * bodyComp
            }
            voicePan[v] = (panCenter + (rng.nextDouble() - 0.5) * 0.16).coerceIn(0.14, 0.86)
        }

        override fun onTouch(normX: Double, normY: Double, intensity: Double) {
            val pan = normX.coerceIn(0.14, 0.86)
            val isPop = intensity > 0.72 || rng.nextDouble() < 0.34
            triggerWoodFracture(isResinPop = isPop, panCenter = pan)
            // Queue a brief 1-2 snap ember stir right around the touched log spot
            clusterPan = pan
            clusterRemaining = 1 + rng.nextInt(2)
            clusterWait = (sampleRate * (0.032 + rng.nextDouble() * 0.055)).toInt()
        }

        override fun nextStereo(out: DoubleArray) {
            flameLfo += TWO_PI * 0.26 / sampleRate
            if (flameLfo > TWO_PI) flameLfo -= TWO_PI

            // Layer 1: Soft irregular lapping flame convection (intimate hearth warmth, zero wind/static)
            val rawTurbulence = (rng.nextDouble() * 2.0 - 1.0)
            val smoothTurb = lapEnvFilter.process(rawTurbulence * rawTurbulence, 3.4)
            val lapEnv = (0.28 + 0.52 * (smoothTurb * 3.0).coerceIn(0.0, 1.0).pow(1.4) + 0.20 * (0.5 + 0.5 * sin(flameLfo)))
                .coerceIn(0.22, 1.15)

            val bL = brownL.next()
            val bR = brownR.next()
            val p = pink.next()

            // Gentle, cozy low indoor hearth warmth (~95 Hz — quiet, supportive, never overpowering)
            val hearthL = emberWarmL.process(bL, 95.0) * 0.26
            val hearthR = emberWarmR.process(bR, 102.0) * 0.26

            // Breathy curling flame licks (~125-175 Hz soft air folds)
            val lapL = lapBandL.processBandPass(p * 0.62 + bL * 0.55, 118.0 + 52.0 * lapEnv, 0.92) * 0.25 * lapEnv
            val lapR = lapBandR.processBandPass(p * 0.62 + bR * 0.55, 128.0 + 52.0 * lapEnv, 0.92) * 0.25 * lapEnv

            // Layer 2 & 3: Organic clustered dry wood crackles & warm hollow resin pops
            clusterWait--
            if (clusterWait <= 0) {
                if (clusterRemaining <= 0) {
                    // Begin a new natural bark-splitting cluster at a spot on the logs
                    clusterPan = 0.20 + rng.nextDouble() * 0.60
                    clusterRemaining = 1 + rng.nextInt(4) // 1 to 4 uneven snaps per cluster
                    val isPop = rng.nextDouble() < 0.26
                    triggerWoodFracture(isResinPop = isPop, panCenter = clusterPan)
                    clusterRemaining--
                } else {
                    val isPop = rng.nextDouble() < 0.16
                    triggerWoodFracture(isResinPop = isPop, panCenter = clusterPan)
                    clusterRemaining--
                }
                clusterWait = if (clusterRemaining > 0) {
                    // Tight, uneven intra-cluster spacing (16ms .. 120ms)
                    (sampleRate * (0.016 + rng.nextDouble().pow(1.6) * 0.105)).toInt()
                } else {
                    // Cozy breathing pause between clusters (0.20s .. 1.25s)
                    (sampleRate * (0.20 + rng.nextDouble().pow(1.3) * 1.05)).toInt()
                }
            }

            // Render all 4 impulse-excited dual-mode wood resonators (pure dry fracture decay, zero static hiss)
            var woodL = 0.0
            var woodR = 0.0
            for (v in 0 until voiceCount) {
                val excitation = voiceImpulse[v]
                if (excitation != 0.0) {
                    voiceImpulse[v] = 0.0
                }
                val snapA = snapResonatorsA[v].processBandPass(excitation, voiceSnapFreq[v], voiceSnapQ[v])
                val snapB = snapResonatorsB[v].processBandPass(
                    excitation * 0.68,
                    (voiceSnapFreq[v] * 1.68).coerceAtMost(7400.0),
                    (voiceSnapQ[v] * 0.92).coerceAtLeast(0.75)
                )
                val body = bodyResonators[v].processBandPass(excitation, voiceBodyFreq[v], 1.75) * voiceBodyGain[v]
                val sig = snapA * 0.44 + snapB * 0.28 + body * 0.26
                woodL += sig * (1.0 - voicePan[v])
                woodR += sig * voicePan[v]
            }

            // Delicate background glowing-ember micro-ticks (~5-7 tiny soft dry ticks/sec)
            if (microTickImpulse == 0.0 && rng.nextDouble() < 0.00014) {
                val sign = if (rng.nextBoolean()) 1.0 else -1.0
                microTickImpulse = sign * (0.24 + rng.nextDouble() * 0.44)
                microTickFreq = 2200.0 + rng.nextDouble() * 2900.0
                microTickQ = 0.90 + rng.nextDouble() * 0.55
                microTickPan = 0.14 + rng.nextDouble() * 0.72
            }
            val microExcite = microTickImpulse
            if (microExcite != 0.0) {
                microTickImpulse = 0.0
            }
            val microSig = microTickFilter.processBandPass(microExcite, microTickFreq, microTickQ) * 0.36
            woodL += microSig * (1.0 - microTickPan)
            woodR += microSig * microTickPan

            // Warm brick/stone indoor firebox early reflections (~1.8ms & ~3.6ms stereo bounce)
            cavityBufL[cavityIdx] = woodL
            cavityBufR[cavityIdx] = woodR
            val refL = cavityDampL.process(
                cavityBufR[(cavityIdx - 79) and delayMask] * 0.25 +
                    cavityBufL[(cavityIdx - 157) and delayMask] * 0.15,
                2100.0
            )
            val refR = cavityDampR.process(
                cavityBufL[(cavityIdx - 103) and delayMask] * 0.25 +
                    cavityBufR[(cavityIdx - 191) and delayMask] * 0.15,
                2100.0
            )
            cavityIdx = (cavityIdx + 1) and delayMask

            out[0] = (hearthL + lapL + woodL + refL) * 1.12
            out[1] = (hearthR + lapR + woodR + refR) * 1.12
        }
    }

    // 6. FOREST: Sunlit morning woodland — quiet stillness, directional sweeping gusts, pine-needle breath,
    //    gust-gated fluttering leaves, close-up dry leaf rustles, rare branch creak & morning songbirds
    private class ForestGenerator(
        private val sampleRate: Int,
        private val rng: Random
    ) : AmbientGenerator {
        private val pinkL = PinkNoise(rng)
        private val pinkR = PinkNoise(rng)
        private val brownL = BrownNoise(rng, 0.9965)
        private val brownR = BrownNoise(rng, 0.9965)

        // Quiet open-air ambient bed (kept very soft so stillness between gusts feels real)
        private val airBedL = OnePoleLowPass(sampleRate)
        private val airBedR = OnePoleLowPass(sampleRate)

        // Sweeping pine-needle canopy breath & lower bough sway
        private val boughL = StateVariableFilter(sampleRate)
        private val boughR = StateVariableFilter(sampleRate)
        private val pineL = StateVariableFilter(sampleRate)
        private val pineR = StateVariableFilter(sampleRate)

        // Gust-gated fluttering leaf shimmer (2 papery bands modulated by irregular 6-15 Hz leaf tremor)
        private val shimmerLowL = StateVariableFilter(sampleRate)
        private val shimmerLowR = StateVariableFilter(sampleRate)
        private val shimmerHighL = StateVariableFilter(sampleRate)
        private val shimmerHighR = StateVariableFilter(sampleRate)
        private val flutterNoiseL = OnePoleLowPass(sampleRate)
        private val flutterNoiseR = OnePoleLowPass(sampleRate)
        private var flutterPhaseA = 0.0
        private var flutterPhaseB = 1.9
        private var flutterPhaseC = 3.7

        // Directional asymmetric gust scheduler (gusts sweep across stereo with ~0.6-1.3s spatial lag)
        private var gustActive = true
        private var gustSample = 0
        private var gustRiseSamples = (sampleRate * 2.1).toInt()
        private var gustDecaySamples = (sampleRate * 3.8).toInt()
        private var gustLagSamples = (sampleRate * 0.85).toInt()
        private var gustLeftFirst = true
        private var gustPeakStrength = 0.78
        private var gustWait = 0
        private var breezeDriftPhase = 0.0

        // Close-up dry leaf-brush & papery micro-rustle clusters (3 lightly damped impulse voices)
        private val rustleVoices = 3
        private val rustleResA = Array(rustleVoices) { StateVariableFilter(sampleRate) }
        private val rustleResB = Array(rustleVoices) { StateVariableFilter(sampleRate) }
        private val rustleFreq = DoubleArray(rustleVoices) { 3200.0 }
        private val rustleQ = DoubleArray(rustleVoices) { 1.05 }
        private val rustlePan = DoubleArray(rustleVoices) { 0.5 }
        private val rustleImpulse = DoubleArray(rustleVoices)
        private var nextRustleVoice = 0
        private var rustleClusterWait = (sampleRate * 0.45).toInt()
        private var rustleClusterRemaining = 0
        private var rustleClusterPan = 0.35

        // Rare subtle distant wooden branch flex / creak during stronger gusts (~every 16-26s)
        private var creakActive = false
        private var creakSample = 0
        private var creakDur = 1
        private var creakPhase = 0.0
        private var creakStickPhase = 0.0
        private var creakBaseFreq = 260.0
        private var creakPan = 0.3
        private var creakWait = sampleRate * 14

        // Voice 1: Natural melodic morning woodland warbler
        private var warblerActive = false
        private var warblerIdx = 0
        private var warblerDur = 1
        private var warblerFreqStart = 2400.0
        private var warblerFreqEnd = 2900.0
        private var warblerPhase = 0.0
        private var warblerPan = 0.35
        private var warblerAmp = 0.068
        private var warblerNotesLeft = 0
        private var warblerWait = (sampleRate * 1.4).toInt()

        // Voice 2: Delicate distant finch trill (gentle natural shimmer)
        private var finchActive = false
        private var finchIdx = 0
        private var finchDur = 1
        private var finchBaseFreq = 3150.0
        private var finchPhase = 0.0
        private var finchPan = 0.65
        private var finchWait = (sampleRate * 3.0).toInt()

        private fun evalGustEnvelope(localSample: Int): Double {
            if (localSample <= 0) return 0.0
            val total = gustRiseSamples + gustDecaySamples
            if (localSample >= total) return 0.0
            return if (localSample < gustRiseSamples) {
                val u = localSample.toDouble() / gustRiseSamples.toDouble()
                // Smooth rising front edge of the gust
                sin(u * PI * 0.5).pow(1.65)
            } else {
                val u = (localSample - gustRiseSamples).toDouble() / gustDecaySamples.toDouble()
                // Longer, trailing wind tail
                cos(u * PI * 0.5).pow(2.1)
            }
        }

        private fun triggerLeafBrush(panCenter: Double, strength: Double) {
            val v = nextRustleVoice
            nextRustleVoice = (nextRustleVoice + 1) % rustleVoices
            val sign = if (rng.nextBoolean()) 1.0 else -1.0
            rustleImpulse[v] = sign * (0.28 + rng.nextDouble() * 0.46) * strength
            rustleFreq[v] = 2350.0 + rng.nextDouble() * 2650.0
            rustleQ[v] = 0.85 + rng.nextDouble() * 0.52 // Lightly damped papery brush, zero ping
            rustlePan[v] = (panCenter + (rng.nextDouble() - 0.5) * 0.14).coerceIn(0.10, 0.90)
        }

        override fun onTouch(normX: Double, normY: Double, intensity: Double) {
            val pan = normX.coerceIn(0.12, 0.88)
            // Stir a crisp cluster of nearby dry leaf brushes at the touched branch
            triggerLeafBrush(panCenter = pan, strength = (0.72 + intensity * 0.45).coerceAtMost(1.20))
            rustleClusterPan = pan
            rustleClusterRemaining = 2 + rng.nextInt(2)
            rustleClusterWait = (sampleRate * 0.028).toInt()
            // Upper-sky touch coaxes a natural morning warbler phrase at your touch position
            if (normY < 0.48 && !warblerActive && intensity >= 0.65) {
                warblerActive = true
                warblerIdx = 0
                warblerDur = (sampleRate * (0.14 + rng.nextDouble() * 0.12)).toInt()
                val base = 2250.0 + (1.0 - normY) * 650.0
                warblerFreqStart = base
                warblerFreqEnd = base * (1.14 + rng.nextDouble() * 0.12)
                warblerPhase = 0.0
                warblerPan = pan
                warblerNotesLeft = 1 + rng.nextInt(2)
                warblerAmp = 0.072 + rng.nextDouble() * 0.028
            }
        }

        override fun nextStereo(out: DoubleArray) {
            breezeDriftPhase += TWO_PI * 0.032 / sampleRate
            flutterPhaseA += TWO_PI * 7.8 / sampleRate
            flutterPhaseB += TWO_PI * 11.9 / sampleRate
            flutterPhaseC += TWO_PI * 15.3 / sampleRate
            if (breezeDriftPhase > TWO_PI) breezeDriftPhase -= TWO_PI
            if (flutterPhaseA > TWO_PI) flutterPhaseA -= TWO_PI
            if (flutterPhaseB > TWO_PI) flutterPhaseB -= TWO_PI
            if (flutterPhaseC > TWO_PI) flutterPhaseC -= TWO_PI

            // Advance directional asymmetric woodland gust
            var gustL = 0.0
            var gustR = 0.0
            if (!gustActive) {
                gustWait--
                if (gustWait <= 0) {
                    gustActive = true
                    gustSample = 0
                    gustRiseSamples = (sampleRate * (2.0 + rng.nextDouble() * 1.8)).toInt()
                    gustDecaySamples = (sampleRate * (3.5 + rng.nextDouble() * 3.0)).toInt()
                    gustLagSamples = (sampleRate * (0.65 + rng.nextDouble() * 0.85)).toInt()
                    gustLeftFirst = rng.nextBoolean()
                    gustPeakStrength = 0.42 + rng.nextDouble() * 0.34
                }
            } else {
                val leadEnv = evalGustEnvelope(gustSample) * gustPeakStrength
                val trailEnv = evalGustEnvelope(gustSample - gustLagSamples) * gustPeakStrength
                if (gustLeftFirst) {
                    gustL = leadEnv
                    gustR = trailEnv
                } else {
                    gustL = trailEnv
                    gustR = leadEnv
                }
                gustSample++
                if (gustSample >= gustRiseSamples + gustDecaySamples + gustLagSamples) {
                    gustActive = false
                    // Calm sunlit woodland breathing lull between gusts (2.2s .. 5.0s)
                    gustWait = (sampleRate * (2.2 + rng.nextDouble() * 2.8)).toInt()
                }
            }

            // Very delicate ambient baseline drift so the forest breathes gently even in lulls
            val softAir = 0.05 + 0.04 * (0.5 + 0.5 * sin(breezeDriftPhase))
            val envL = (softAir + gustL).coerceIn(0.0, 0.90)
            val envR = (softAir + gustR).coerceIn(0.0, 0.90)

            val pL = pinkL.next()
            val pR = pinkR.next()

            // Layer 1: Whisper-quiet open-air woodland foundation (never sounds like flowing water or wind roar)
            val bedL = airBedL.process(brownL.next(), 110.0) * (0.085 + 0.055 * envL)
            val bedR = airBedR.process(brownR.next(), 116.0) * (0.085 + 0.055 * envR)

            // Layer 2: Soft, subtle canopy breeze (low-Q gentle breath, minimal pitch sweep to avoid whooshing)
            val boughSigL = boughL.processBandPass(pL, 175.0 + 70.0 * envL, 1.25) * 0.11 * envL
            val boughSigR = boughR.processBandPass(pR, 186.0 + 70.0 * envR, 1.25) * 0.11 * envR
            val pineSigL = pineL.processBandPass(pL, 340.0 + 185.0 * envL, 1.45) * 0.105 * envL.pow(1.25)
            val pineSigR = pineR.processBandPass(pR, 365.0 + 185.0 * envR, 1.45) * 0.105 * envR.pow(1.25)

            // Layer 3: Gust-gated fluttering leaf shimmer (irregular 7-15 Hz papery tremor)
            val rawFlutL = rng.nextDouble()
            val rawFlutR = rng.nextDouble()
            val turbL = flutterNoiseL.process(rawFlutL, 13.0)
            val turbR = flutterNoiseR.process(rawFlutR, 13.0)
            val flutterL = (0.30 + 0.36 * (0.5 + 0.5 * sin(flutterPhaseA + turbL * 3.2)) +
                0.34 * (0.5 + 0.5 * sin(flutterPhaseB - turbL * 2.5)))
            val flutterR = (0.30 + 0.36 * (0.5 + 0.5 * sin(flutterPhaseB + turbR * 3.1)) +
                0.34 * (0.5 + 0.5 * sin(flutterPhaseC + turbR * 2.4)))
            val leafGateL = gustL.pow(1.65)
            val leafGateR = gustR.pow(1.65)
            val leafShimL = (
                shimmerLowL.processBandPass(pL, 2300.0 + 480.0 * gustL, 1.40) * 0.17 +
                    shimmerHighL.processBandPass(pL, 3900.0 + 700.0 * gustL, 1.30) * 0.125
                ) * leafGateL * flutterL
            val leafShimR = (
                shimmerLowR.processBandPass(pR, 2450.0 + 480.0 * gustR, 1.40) * 0.17 +
                    shimmerHighR.processBandPass(pR, 4100.0 + 700.0 * gustR, 1.30) * 0.125
                ) * leafGateR * flutterR

            // Layer 4: Close-up dry leaf brushes & micro-rustles localized to nearby branches during gusts
            val localWind = ((gustL + gustR) * 0.5).coerceIn(0.0, 1.0)
            rustleClusterWait--
            if (rustleClusterWait <= 0) {
                if (rustleClusterRemaining <= 0) {
                    if (localWind > 0.14 || rng.nextDouble() < 0.28) {
                        // Bias pan toward whichever side of the canopy the gust is currently hitting
                        val sideBias = (gustR - gustL) * 0.35
                        rustleClusterPan = (0.18 + rng.nextDouble() * 0.64 + sideBias).coerceIn(0.12, 0.88)
                        rustleClusterRemaining = 2 + rng.nextInt(5) // 2-6 delicate papery leaf brushes
                        val strength = (0.45 + localWind * 0.72).coerceIn(0.38, 1.12)
                        triggerLeafBrush(rustleClusterPan, strength)
                        rustleClusterRemaining--
                        rustleClusterWait = (sampleRate * (0.022 + rng.nextDouble().pow(1.4) * 0.068)).toInt()
                    } else {
                        // Calm air: wait gently before checking again
                        rustleClusterWait = (sampleRate * (0.45 + rng.nextDouble() * 0.75)).toInt()
                    }
                } else {
                    val strength = (0.38 + localWind * 0.68).coerceIn(0.32, 1.05)
                    triggerLeafBrush(rustleClusterPan, strength)
                    rustleClusterRemaining--
                    rustleClusterWait = if (rustleClusterRemaining > 0) {
                        (sampleRate * (0.020 + rng.nextDouble().pow(1.4) * 0.068)).toInt()
                    } else {
                        val pauseScale = (1.35 - localWind * 0.78).coerceIn(0.42, 1.35)
                        (sampleRate * (0.35 + rng.nextDouble() * 1.10) * pauseScale).toInt()
                    }
                }
            }

            var rustleL = 0.0
            var rustleR = 0.0
            for (v in 0 until rustleVoices) {
                val exc = rustleImpulse[v]
                if (exc != 0.0) rustleImpulse[v] = 0.0
                val rA = rustleResA[v].processBandPass(exc, rustleFreq[v], rustleQ[v])
                val rB = rustleResB[v].processBandPass(exc * 0.62, (rustleFreq[v] * 1.48).coerceAtMost(7200.0), 0.95)
                val sig = (rA * 0.42 + rB * 0.30)
                rustleL += sig * (1.0 - rustlePan[v])
                rustleR += sig * rustlePan[v]
            }

            // Layer 5: Rare, subtle organic wooden branch flex/creak as a gust bends the upper limbs
            var creakL = 0.0
            var creakR = 0.0
            if (!creakActive) {
                creakWait--
                if (creakWait <= 0 && localWind > 0.38) {
                    creakActive = true
                    creakSample = 0
                    creakDur = (sampleRate * (0.55 + rng.nextDouble() * 0.45)).toInt()
                    creakPhase = 0.0
                    creakStickPhase = 0.0
                    creakBaseFreq = 210.0 + rng.nextDouble() * 125.0
                    creakPan = if (rng.nextBoolean()) (0.16 + rng.nextDouble() * 0.22) else (0.62 + rng.nextDouble() * 0.22)
                }
            } else {
                val u = creakSample.toDouble() / creakDur.toDouble()
                val env = sin(PI * u).pow(1.6) * 0.026
                // Slow organic pitch sag & subtle timber stick-slip pulse
                val freq = creakBaseFreq * (1.0 + 0.08 * sin(PI * u) - 0.14 * u)
                creakPhase += TWO_PI * freq / sampleRate
                creakStickPhase += TWO_PI * (14.0 - 7.5 * u) / sampleRate
                val stickSlip = 0.45 + 0.55 * (0.5 + 0.5 * sin(creakStickPhase)).pow(2.2)
                val woodTone = (sin(creakPhase) * 0.65 + sin(creakPhase * 2.02) * 0.25 + sin(creakPhase * 3.07) * 0.10) *
                    env * stickSlip
                creakL = woodTone * (1.0 - creakPan)
                creakR = woodTone * creakPan
                creakSample++
                if (creakSample >= creakDur) {
                    creakActive = false
                    creakWait = (sampleRate * (16.0 + rng.nextDouble() * 12.0)).toInt()
                }
            }

            // Voice 1: Morning woodland warbler
            var birdL = 0.0
            var birdR = 0.0
            if (!warblerActive) {
                warblerWait--
                if (warblerWait <= 0) {
                    warblerActive = true
                    warblerIdx = 0
                    warblerDur = (sampleRate * (0.14 + rng.nextDouble() * 0.14)).toInt()
                    val base = 2150.0 + rng.nextDouble() * 850.0
                    warblerFreqStart = base
                    warblerFreqEnd = base * (if (rng.nextBoolean()) (1.14 + rng.nextDouble() * 0.14) else (0.83 + rng.nextDouble() * 0.10))
                    warblerPhase = 0.0
                    if (warblerNotesLeft <= 0) {
                        warblerPan = 0.14 + rng.nextDouble() * 0.72
                        warblerNotesLeft = 1 + rng.nextInt(3)
                    }
                    warblerAmp = 0.058 + rng.nextDouble() * 0.036
                }
            } else {
                val u = warblerIdx.toDouble() / warblerDur.toDouble()
                val env = sin(PI * u).pow(1.35)
                val freq = warblerFreqStart + (warblerFreqEnd - warblerFreqStart) * sin(PI * u * 0.65)
                warblerPhase += TWO_PI * freq / sampleRate
                val tone = (sin(warblerPhase) * 0.86 + sin(warblerPhase * 2.0) * 0.14) * env * warblerAmp
                birdL += tone * (1.0 - warblerPan)
                birdR += tone * warblerPan

                warblerIdx++
                if (warblerIdx >= warblerDur) {
                    warblerActive = false
                    warblerNotesLeft--
                    warblerWait = if (warblerNotesLeft > 0) {
                        (sampleRate * (0.10 + rng.nextDouble() * 0.12)).toInt()
                    } else {
                        (sampleRate * (2.6 + rng.nextDouble() * 3.8)).toInt()
                    }
                }
            }

            // Voice 2: Delicate distant finch trill
            if (!finchActive) {
                finchWait--
                if (finchWait <= 0) {
                    finchActive = true
                    finchIdx = 0
                    finchDur = (sampleRate * (0.17 + rng.nextDouble() * 0.13)).toInt()
                    finchBaseFreq = 3050.0 + rng.nextDouble() * 720.0
                    finchPhase = 0.0
                    finchPan = 0.15 + rng.nextDouble() * 0.70
                }
            } else {
                val u = finchIdx.toDouble() / finchDur.toDouble()
                val env = sin(PI * u).pow(1.45) * (0.55 + 0.45 * sin(u * TWO_PI * 5.0))
                val freq = finchBaseFreq * (1.0 + 0.065 * sin(u * TWO_PI * 5.0))
                finchPhase += TWO_PI * freq / sampleRate
                val trill = sin(finchPhase) * env * 0.036
                birdL += trill * (1.0 - finchPan)
                birdR += trill * finchPan

                finchIdx++
                if (finchIdx >= finchDur) {
                    finchActive = false
                    finchWait = (sampleRate * (3.6 + rng.nextDouble() * 5.2)).toInt()
                }
            }

            out[0] = (bedL + boughSigL + pineSigL + leafShimL + rustleL + creakL + birdL) * 1.15
            out[1] = (bedR + boughSigR + pineSigR + leafShimR + rustleR + creakR + birdR) * 1.15
        }
    }

    // 7. NIGHT: Starlit aurora synth lullaby — warm detuned F-major pad progression, rocking 6/8 celesta-synth
    //    lullaby phrases & dreamy stereo ping-pong tape echo (same lush synth DNA as City Night, tender & sleep-tuned)
    private class NightGenerator(
        private val sampleRate: Int,
        private val rng: Random
    ) : AmbientGenerator {
        // Tender, cradling 4-chord lullaby progression (Fmaj9/C -> Dm9 -> Bbmaj9 -> C6/9)
        private val chordVoicings = arrayOf(
            doubleArrayOf(130.81, 174.61, 220.00, 261.63, 329.63), // Fmaj9/C
            doubleArrayOf(146.83, 174.61, 220.00, 261.63, 329.63), // Dm9
            doubleArrayOf(116.54, 174.61, 220.00, 261.63, 293.66), // Bbmaj9
            doubleArrayOf(130.81, 174.61, 196.00, 220.00, 293.66)  // C6/9
        )
        // Warm cradling F-major pentatonic / Lydian lullaby scale (F4, G4, A4, C5, D5, E5, F5, G5)
        private val lullabyScale = doubleArrayOf(
            349.23, 392.00, 440.00, 523.25, 587.33, 659.25, 698.46, 783.99
        )
        // Four gentle, rocking 6/8 lullaby phrases (indices into lullabyScale, -1 = soft breathing rest)
        private val lullabyPhrases = arrayOf(
            intArrayOf(2, 3, 4, 3, -1, 2, 1, 0, -1, -1),       // A - C - D - C ... A - G - F
            intArrayOf(3, 5, 4, 3, -1, 2, 3, 2, 0, -1),        // C - E - D - C ... A - C - A - F
            intArrayOf(4, 3, 2, 1, -1, 2, 3, 4, -1, -1),       // D - C - A - G ... A - C - D
            intArrayOf(6, 5, 4, 3, -1, 4, 3, 2, 0, -1)         // F5 - E5 - D5 - C5 ... D5 - C5 - A4 - F4
        )

        private val chordDurationSamples = (sampleRate * 9.6).toInt()
        private var chordSample = 0
        private var chordIndex = 0

        private val padFreqs = chordVoicings[0].copyOf()
        private val padPhasesL = DoubleArray(5) { it * 0.75 }
        private val padPhasesR = DoubleArray(5) { it * 1.15 }
        private val padLfoPhases = DoubleArray(5) { it * 1.25 }
        private val padLfoRates = doubleArrayOf(0.042, 0.055, 0.048, 0.062, 0.036)
        private val padWeights = doubleArrayOf(0.165, 0.135, 0.115, 0.095, 0.078)
        private val padWarmL = OnePoleLowPass(sampleRate)
        private val padWarmR = OnePoleLowPass(sampleRate)
        private var filterSweepPhase = 0.0
        private var cradlePhase = 0.0

        // 4-voice velvety celesta / analog Rhodes lullaby melody voices
        private val noteVoiceCount = 4
        private val noteActive = BooleanArray(noteVoiceCount)
        private val notePhase = DoubleArray(noteVoiceCount)
        private val noteFreq = DoubleArray(noteVoiceCount) { 440.0 }
        private val noteAmp = DoubleArray(noteVoiceCount)
        private val noteAge = IntArray(noteVoiceCount)
        private val noteAttackSamples = (sampleRate * 0.040).toInt()
        private val notePan = DoubleArray(noteVoiceCount) { 0.5 }
        private var nextNoteVoice = 0

        // Rocking 6/8 lullaby sequencer (~0.76s gentle step with natural rubato & resting breaths)
        private var phraseIndex = 0
        private var phraseStep = 0
        private var stepWait = (sampleRate * 0.60).toInt()

        // Warm stereo ping-pong tape echo (~430ms L / ~640ms R)
        private val echoSize = 32768
        private val echoMask = echoSize - 1
        private val echoBufL = DoubleArray(echoSize)
        private val echoBufR = DoubleArray(echoSize)
        private val echoTapL = (sampleRate * 0.430).toInt().coerceAtMost(echoSize - 2)
        private val echoTapR = (sampleRate * 0.640).toInt().coerceAtMost(echoSize - 2)
        private var echoIdx = 0
        private val echoDampL = OnePoleLowPass(sampleRate)
        private val echoDampR = OnePoleLowPass(sampleRate)

        private fun triggerLullabyNote(scaleIdx: Int, isDownbeat: Boolean) {
            val v = nextNoteVoice
            nextNoteVoice = (nextNoteVoice + 1) % noteVoiceCount
            // Slight occasional harmonic drift (+/- 1 step on repeating phrases) keeps it organic
            val adjustedIdx = if (!isDownbeat && rng.nextDouble() < 0.16) {
                (scaleIdx + if (rng.nextBoolean()) 1 else -1).coerceIn(0, lullabyScale.size - 1)
            } else {
                scaleIdx
            }
            noteActive[v] = true
            notePhase[v] = 0.0
            noteFreq[v] = lullabyScale[adjustedIdx]
            noteAmp[v] = (if (isDownbeat) 0.175 else 0.138) + rng.nextDouble() * 0.025
            noteAge[v] = 0
            // Gently rock melody notes subtly left and right like a slow cradle
            val cradlePan = 0.50 + 0.22 * sin(cradlePhase + v * 1.1)
            notePan[v] = (cradlePan + (rng.nextDouble() - 0.5) * 0.14).coerceIn(0.22, 0.78)
        }

        override fun onTouch(normX: Double, normY: Double, intensity: Double) {
            val v = nextNoteVoice
            nextNoteVoice = (nextNoteVoice + 1) % noteVoiceCount
            val scaleIdx = ((1.0 - normY) * (lullabyScale.size - 1)).toInt().coerceIn(0, lullabyScale.size - 1)
            noteActive[v] = true
            notePhase[v] = 0.0
            noteFreq[v] = lullabyScale[scaleIdx]
            noteAmp[v] = (0.14 + intensity * 0.075).coerceAtMost(0.22)
            noteAge[v] = 0
            notePan[v] = normX.coerceIn(0.14, 0.86)
        }

        override fun nextStereo(out: DoubleArray) {
            filterSweepPhase += TWO_PI * 0.048 / sampleRate
            cradlePhase += TWO_PI * 0.14 / sampleRate
            if (filterSweepPhase > TWO_PI) filterSweepPhase -= TWO_PI
            if (cradlePhase > TWO_PI) cradlePhase -= TWO_PI

            // Advance slow cradling chord progression
            chordSample++
            if (chordSample >= chordDurationSamples) {
                chordSample = 0
                chordIndex = (chordIndex + 1) % chordVoicings.size
            }
            val targetChord = chordVoicings[chordIndex]

            // Lush detuned warm analog lullaby pad with gentle rocking sway
            val cradleSway = 0.90 + 0.10 * sin(cradlePhase)
            var rawPadL = 0.0
            var rawPadR = 0.0
            for (i in padFreqs.indices) {
                padFreqs[i] += (targetChord[i] - padFreqs[i]) * 0.000020
                padLfoPhases[i] += TWO_PI * padLfoRates[i] / sampleRate
                if (padLfoPhases[i] > TWO_PI) padLfoPhases[i] -= TWO_PI
                val breath = (0.56 + 0.44 * (0.5 + 0.5 * sin(padLfoPhases[i]))) * cradleSway

                val detune = 0.30 + i * 0.07
                padPhasesL[i] += TWO_PI * (padFreqs[i] - detune * 0.5) / sampleRate
                padPhasesR[i] += TWO_PI * (padFreqs[i] + detune * 0.5) / sampleRate
                if (padPhasesL[i] > TWO_PI) padPhasesL[i] -= TWO_PI
                if (padPhasesR[i] > TWO_PI) padPhasesR[i] -= TWO_PI

                val voiceL = (sin(padPhasesL[i]) * 0.76 + sin(padPhasesL[i] * 2.0) * 0.18 + sin(padPhasesL[i] * 3.0) * 0.04) *
                    breath * padWeights[i]
                val voiceR = (sin(padPhasesR[i]) * 0.76 + sin(padPhasesR[i] * 2.0) * 0.18 + sin(padPhasesR[i] * 3.0) * 0.04) *
                    breath * padWeights[i]

                if (i % 2 == 0) {
                    rawPadL += voiceL * 0.68 + voiceR * 0.32
                    rawPadR += voiceR * 0.68 + voiceL * 0.32
                } else {
                    rawPadL += voiceL * 0.34 + voiceR * 0.66
                    rawPadR += voiceR * 0.34 + voiceL * 0.66
                }
            }
            val padCutoff = 820.0 + 320.0 * (0.5 + 0.5 * sin(filterSweepPhase))
            val padL = padWarmL.process(rawPadL, padCutoff)
            val padR = padWarmR.process(rawPadR, padCutoff * 1.03)

            // Sequenced rocking lullaby melody phrases with organic rubato & peaceful pauses
            stepWait--
            if (stepWait <= 0) {
                val phrase = lullabyPhrases[phraseIndex]
                val noteIdx = phrase[phraseStep]
                val isDownbeat = (phraseStep == 0 || phraseStep == 5)
                if (noteIdx >= 0) {
                    triggerLullabyNote(noteIdx, isDownbeat)
                }
                phraseStep++
                val rubato = 0.94 + rng.nextDouble() * 0.12
                if (phraseStep >= phrase.size) {
                    phraseStep = 0
                    phraseIndex = (phraseIndex + 1 + if (rng.nextDouble() < 0.25) 1 else 0) % lullabyPhrases.size
                    // Gentle serene pause between lullaby phrases (~1.8s - 2.6s)
                    stepWait = (sampleRate * (1.85 + rng.nextDouble() * 0.75)).toInt()
                } else {
                    // Slow rocking 6/8 lullaby rhythm (~0.76s per note, slightly longer linger on rests)
                    val baseStepSec = if (noteIdx < 0) 0.92 else 0.78
                    stepWait = (sampleRate * baseStepSec * rubato).toInt()
                }
            }

            // Render warm celesta-synth lullaby voices
            var melL = 0.0
            var melR = 0.0
            for (v in 0 until noteVoiceCount) {
                if (!noteActive[v]) continue
                notePhase[v] += TWO_PI * noteFreq[v] / sampleRate
                if (notePhase[v] > TWO_PI) notePhase[v] -= TWO_PI
                val age = noteAge[v]++
                val attack = if (age < noteAttackSamples) {
                    sin((age.toDouble() / noteAttackSamples) * (PI * 0.5))
                } else {
                    1.0
                }
                // Warm glassy celesta overtone shimmer that blooms softly and melts into pure sine sustain
                val shimmerDecay = (1.0 / (1.0 + age * 0.000055)).coerceIn(0.06, 1.0)
                val sig = (
                    sin(notePhase[v]) * 0.74 +
                        sin(notePhase[v] * 2.0) * 0.20 * shimmerDecay +
                        sin(notePhase[v] * 3.0) * 0.06 * shimmerDecay * shimmerDecay
                    ) * noteAmp[v] * attack
                melL += sig * (1.0 - notePan[v])
                melR += sig * notePan[v]
                if (age >= noteAttackSamples) {
                    noteAmp[v] *= 0.999972 // ~4.0s velvety lullaby tail
                    if (noteAmp[v] < 0.0005) {
                        noteActive[v] = false
                    }
                }
            }

            // Dreamy warm stereo ping-pong tape echo
            val delayedL = echoDampL.process(echoBufR[(echoIdx - echoTapL) and echoMask], 1550.0)
            val delayedR = echoDampR.process(echoBufL[(echoIdx - echoTapR) and echoMask], 1550.0)
            echoBufL[echoIdx] = melL + delayedL * 0.38
            echoBufR[echoIdx] = melR + delayedR * 0.38
            echoIdx = (echoIdx + 1) and echoMask

            out[0] = (padL + melL + delayedL * 0.48) * 1.18
            out[1] = (padR + melR + delayedR * 0.48) * 1.18
        }
    }

    // 8. CITY NIGHT: Rain-free nocturnal cyberpunk skyline — warm A-minor chord progression, dreamy stereo-echo synth melody & subtle distant city hum
    private class CityNightGenerator(
        private val sampleRate: Int,
        private val rng: Random
    ) : AmbientGenerator {
        private val brownL = BrownNoise(rng, 0.9972)
        private val brownR = BrownNoise(rng, 0.9972)
        private val pink = PinkNoise(rng)
        private val humL1 = OnePoleLowPass(sampleRate)
        private val humL2 = OnePoleLowPass(sampleRate)
        private val humR1 = OnePoleLowPass(sampleRate)
        private val humR2 = OnePoleLowPass(sampleRate)
        private val trafficFilter = StateVariableFilter(sampleRate)

        // Subtle, quiet distant avenue glide (reduced whoosh, low muffled tone, spaced gently apart)
        private var passActive = false
        private var passSample = 0
        private var passDuration = 1
        private var passCooldown = sampleRate * 5
        private var passLeftToRight = true
        private var passPeakFreq = 250.0
        private var passEngineFreq = 84.0
        private var passEnginePhase = 0.0
        private var passStrength = 0.24

        // Lush 4-chord subtle-Cyberpunk minor progression (Am9 -> Fmaj7/C -> Dm9 -> Em7)
        private val chordVoicings = arrayOf(
            doubleArrayOf(110.00, 164.81, 246.94, 261.63, 329.63), // Am9
            doubleArrayOf(130.81, 174.61, 220.00, 261.63, 329.63), // Fmaj7/C
            doubleArrayOf(146.83, 174.61, 220.00, 261.63, 329.63), // Dm9
            doubleArrayOf(123.47, 164.81, 196.00, 246.94, 293.66)  // Em7
        )
        private val chordMelodies = arrayOf(
            doubleArrayOf(329.63, 392.00, 440.00, 493.88, 523.25, 659.25), // Am9 palette
            doubleArrayOf(261.63, 329.63, 392.00, 440.00, 523.25, 659.25), // Fmaj7 palette
            doubleArrayOf(293.66, 329.63, 349.23, 440.00, 523.25, 659.25), // Dm9 palette
            doubleArrayOf(246.94, 293.66, 329.63, 392.00, 493.88, 587.33)  // Em7 palette
        )
        private val chordDurationSamples = (sampleRate * 10.5).toInt()
        private var chordSample = 0
        private var chordIndex = 0

        private val padFreqs = chordVoicings[0].copyOf()
        private val padPhasesL = DoubleArray(5) { it * 0.85 }
        private val padPhasesR = DoubleArray(5) { it * 1.25 }
        private val padLfoPhases = DoubleArray(5) { it * 1.35 }
        private val padLfoRates = doubleArrayOf(0.044, 0.058, 0.049, 0.066, 0.038)
        private val padWeights = doubleArrayOf(0.165, 0.130, 0.112, 0.098, 0.084)
        private val padWarmL = OnePoleLowPass(sampleRate)
        private val padWarmR = OnePoleLowPass(sampleRate)
        private var filterSweepPhase = 0.0
        private var airDriftPhase = 0.0

        // 3-voice nocturnal glass-synth / Rhodes minor melody with smooth attack & long tail
        private val noteVoiceCount = 3
        private val noteActive = BooleanArray(noteVoiceCount)
        private val notePhase = DoubleArray(noteVoiceCount)
        private val noteFreq = DoubleArray(noteVoiceCount) { 440.0 }
        private val noteAmp = DoubleArray(noteVoiceCount)
        private val noteAge = IntArray(noteVoiceCount)
        private val noteAttackSamples = (sampleRate * 0.055).toInt()
        private val notePan = DoubleArray(noteVoiceCount) { 0.5 }
        private var nextNoteVoice = 0
        private var noteWait = (sampleRate * 0.85).toInt()
        private var phraseRemaining = 0
        private var lastNoteIdx = 2

        // Warm stereo ping-pong tape echo for the minor synth melody (~375ms L / ~535ms R)
        private val echoSize = 32768
        private val echoMask = echoSize - 1
        private val echoBufL = DoubleArray(echoSize)
        private val echoBufR = DoubleArray(echoSize)
        private val echoTapL = (sampleRate * 0.375).toInt().coerceAtMost(echoSize - 2)
        private val echoTapR = (sampleRate * 0.535).toInt().coerceAtMost(echoSize - 2)
        private var echoIdx = 0
        private val echoDampL = OnePoleLowPass(sampleRate)
        private val echoDampR = OnePoleLowPass(sampleRate)

        private fun triggerMinorNote() {
            val v = nextNoteVoice
            nextNoteVoice = (nextNoteVoice + 1) % noteVoiceCount
            val palette = chordMelodies[chordIndex]
            // Stepwise melodic motion (1-2 scale degrees) feels lyrical and song-like
            val step = when (rng.nextInt(5)) {
                0 -> -2
                1 -> -1
                2 -> 1
                3 -> 2
                else -> if (lastNoteIdx > 2) -1 else 1
            }
            lastNoteIdx = (lastNoteIdx + step).coerceIn(0, palette.size - 1)
            noteActive[v] = true
            notePhase[v] = 0.0
            noteFreq[v] = palette[lastNoteIdx]
            noteAmp[v] = 0.145 + rng.nextDouble() * 0.055
            noteAge[v] = 0
            notePan[v] = 0.24 + rng.nextDouble() * 0.52
        }

        override fun onTouch(normX: Double, normY: Double, intensity: Double) {
            val v = nextNoteVoice
            nextNoteVoice = (nextNoteVoice + 1) % noteVoiceCount
            val palette = chordMelodies[chordIndex]
            val idx = ((1.0 - normY) * (palette.size - 1)).toInt().coerceIn(0, palette.size - 1)
            lastNoteIdx = idx
            noteActive[v] = true
            notePhase[v] = 0.0
            noteFreq[v] = palette[idx]
            noteAmp[v] = (0.13 + intensity * 0.075).coerceAtMost(0.22)
            noteAge[v] = 0
            notePan[v] = normX.coerceIn(0.14, 0.86)
        }

        override fun nextStereo(out: DoubleArray) {
            airDriftPhase += TWO_PI * 0.038 / sampleRate
            filterSweepPhase += TWO_PI * 0.055 / sampleRate
            if (airDriftPhase > TWO_PI) airDriftPhase -= TWO_PI
            if (filterSweepPhase > TWO_PI) filterSweepPhase -= TWO_PI

            // Advance slow nocturnal minor chord progression
            chordSample++
            if (chordSample >= chordDurationSamples) {
                chordSample = 0
                chordIndex = (chordIndex + 1) % chordVoicings.size
            }
            val targetChord = chordVoicings[chordIndex]

            // Quiet, warm distant metropolitan skyline hum (~130 Hz, zero rain/static)
            val humCutoff = 122.0 + 22.0 * sin(airDriftPhase)
            val humL = humL2.process(humL1.process(brownL.next(), humCutoff), 135.0) * 0.34
            val humR = humR2.process(humR1.process(brownR.next(), humCutoff * 1.04), 140.0) * 0.34

            // Much quieter, far-off muffled avenue vehicle glide (minimal whoosh)
            var passL = 0.0
            var passR = 0.0
            if (!passActive) {
                passCooldown--
                if (passCooldown <= 0) {
                    passActive = true
                    passSample = 0
                    passDuration = (sampleRate * (3.6 + rng.nextDouble() * 2.8)).toInt()
                    passLeftToRight = rng.nextBoolean()
                    passPeakFreq = 200.0 + rng.nextDouble() * 110.0
                    passEngineFreq = 72.0 + rng.nextDouble() * 28.0
                    passEnginePhase = 0.0
                    passStrength = 0.18 + rng.nextDouble() * 0.14
                }
            } else {
                val u = passSample.toDouble() / passDuration.toDouble()
                val bell = sin(PI * u).pow(1.7)
                val doppler = 1.10 - 0.20 * u
                val freq = passPeakFreq * doppler
                val tireWash = trafficFilter.processBandPass(pink.next(), freq, 1.35) * 0.30
                passEnginePhase += TWO_PI * (passEngineFreq * doppler) / sampleRate
                val enginePurr = (sin(passEnginePhase) * 0.78 + sin(passEnginePhase * 2.0) * 0.22) * 0.11
                val carSig = (tireWash + enginePurr) * bell * passStrength
                val pan = if (passLeftToRight) (0.20 + 0.60 * u) else (0.80 - 0.60 * u)
                passL = carSig * (1.0 - pan) * 1.15
                passR = carSig * pan * 1.15

                passSample++
                if (passSample >= passDuration) {
                    passActive = false
                    passCooldown = (sampleRate * (5.5 + rng.nextDouble() * 6.0)).toInt()
                }
            }

            // Lush detuned analog-style subtle-Cyberpunk minor chord pad
            var rawPadL = 0.0
            var rawPadR = 0.0
            for (i in padFreqs.indices) {
                // Smooth ~1.3s portamento glide between chords
                padFreqs[i] += (targetChord[i] - padFreqs[i]) * 0.000022
                padLfoPhases[i] += TWO_PI * padLfoRates[i] / sampleRate
                if (padLfoPhases[i] > TWO_PI) padLfoPhases[i] -= TWO_PI
                val breath = 0.52 + 0.48 * (0.5 + 0.5 * sin(padLfoPhases[i]))

                val detune = 0.34 + i * 0.08
                padPhasesL[i] += TWO_PI * (padFreqs[i] - detune * 0.5) / sampleRate
                padPhasesR[i] += TWO_PI * (padFreqs[i] + detune * 0.5) / sampleRate
                if (padPhasesL[i] > TWO_PI) padPhasesL[i] -= TWO_PI
                if (padPhasesR[i] > TWO_PI) padPhasesR[i] -= TWO_PI

                val voiceL = (sin(padPhasesL[i]) * 0.74 + sin(padPhasesL[i] * 2.0) * 0.19 + sin(padPhasesL[i] * 3.0) * 0.05) *
                    breath * padWeights[i]
                val voiceR = (sin(padPhasesR[i]) * 0.74 + sin(padPhasesR[i] * 2.0) * 0.19 + sin(padPhasesR[i] * 3.0) * 0.05) *
                    breath * padWeights[i]

                if (i % 2 == 0) {
                    rawPadL += voiceL * 0.68 + voiceR * 0.32
                    rawPadR += voiceR * 0.68 + voiceL * 0.32
                } else {
                    rawPadL += voiceL * 0.34 + voiceR * 0.66
                    rawPadR += voiceR * 0.34 + voiceL * 0.66
                }
            }
            val padCutoff = 920.0 + 360.0 * (0.5 + 0.5 * sin(filterSweepPhase))
            val padL = padWarmL.process(rawPadL, padCutoff)
            val padR = padWarmR.process(rawPadR, padCutoff * 1.03)

            // Dreamy minor melodic synth phrases (occasional 2-note lyrical motifs)
            noteWait--
            if (noteWait <= 0) {
                triggerMinorNote()
                if (phraseRemaining > 0) {
                    phraseRemaining--
                    noteWait = (sampleRate * (0.62 + rng.nextDouble() * 0.48)).toInt()
                } else {
                    // 45% chance to form a gentle 2-note minor motif next time
                    phraseRemaining = if (rng.nextDouble() < 0.45) 1 else 0
                    noteWait = (sampleRate * (2.2 + rng.nextDouble() * 2.2)).toInt()
                }
            }

            var melL = 0.0
            var melR = 0.0
            for (v in 0 until noteVoiceCount) {
                if (!noteActive[v]) continue
                notePhase[v] += TWO_PI * noteFreq[v] / sampleRate
                if (notePhase[v] > TWO_PI) notePhase[v] -= TWO_PI
                val age = noteAge[v]++
                val attack = if (age < noteAttackSamples) {
                    sin((age.toDouble() / noteAttackSamples) * (PI * 0.5))
                } else {
                    1.0
                }
                val bellDecay = (1.0 / (1.0 + age * 0.00006)).coerceIn(0.08, 1.0)
                val sig = (sin(notePhase[v]) * 0.78 + sin(notePhase[v] * 2.0) * 0.18 * bellDecay + sin(notePhase[v] * 3.0) * 0.04 * bellDecay) *
                    noteAmp[v] * attack
                melL += sig * (1.0 - notePan[v])
                melR += sig * notePan[v]
                if (age >= noteAttackSamples) {
                    noteAmp[v] *= 0.999968 // ~3.5s smooth warm sustain tail
                    if (noteAmp[v] < 0.0006) {
                        noteActive[v] = false
                    }
                }
            }

            // Warm stereo ping-pong tape echo on the melody
            val delayedL = echoDampL.process(echoBufR[(echoIdx - echoTapL) and echoMask], 1450.0)
            val delayedR = echoDampR.process(echoBufL[(echoIdx - echoTapR) and echoMask], 1450.0)
            echoBufL[echoIdx] = melL + delayedL * 0.36
            echoBufR[echoIdx] = melR + delayedR * 0.36
            echoIdx = (echoIdx + 1) and echoMask

            val songL = padL + melL + delayedL * 0.46
            val songR = padR + melR + delayedR * 0.46

            out[0] = (humL + passL + songL) * 1.22
            out[1] = (humR + passR + songR) * 1.22
        }
    }

    // 9. DARK NOISE: Pure ultra-warm deep brownian sub-bass stillness (double-smoothed, zero pink hiss)
    private class DarkNoiseGenerator(
        private val sampleRate: Int,
        private val rng: Random
    ) : AmbientGenerator {
        private val brownL = BrownNoise(rng, 0.9978)
        private val brownR = BrownNoise(rng, 0.9978)
        private val lpL = StateVariableFilter(sampleRate)
        private val lpR = StateVariableFilter(sampleRate)
        private val smoothL = OnePoleLowPass(sampleRate)
        private val smoothR = OnePoleLowPass(sampleRate)
        private var driftPhase = 0.0
        private var touchGlowEnv = 0.0
        private var touchPan = 0.5

        override fun onTouch(normX: Double, normY: Double, intensity: Double) {
            touchGlowEnv = (touchGlowEnv + 0.55 * intensity).coerceAtMost(1.0)
            touchPan = normX.coerceIn(0.15, 0.85)
        }

        override fun nextStereo(out: DoubleArray) {
            driftPhase += TWO_PI * 0.028 / sampleRate
            if (driftPhase > TWO_PI) driftPhase -= TWO_PI
            val cutoff = 235.0 + 55.0 * sin(driftPhase) + touchGlowEnv * 145.0
            touchGlowEnv *= 0.99993

            val filtL = smoothL.process(lpL.processLowPass(brownL.next(), cutoff, 0.68), 290.0 + touchGlowEnv * 120.0)
            val filtR = smoothR.process(lpR.processLowPass(brownR.next(), cutoff * 1.03, 0.68), 300.0 + touchGlowEnv * 120.0)

            val boostL = 1.0 + touchGlowEnv * (0.24 * (1.2 - touchPan))
            val boostR = 1.0 + touchGlowEnv * (0.24 * (0.2 + touchPan))
            out[0] = (filtL * 0.86 + filtR * 0.14) * 1.18 * boostL
            out[1] = (filtR * 0.86 + filtL * 0.14) * 1.18 * boostR
        }
    }

    // 10. WINTER WIND: Sweeping alpine mountain gusts rising from crisp stillness with aeolian peak whistles
    private class WinterWindGenerator(
        private val sampleRate: Int,
        private val rng: Random
    ) : AmbientGenerator {
        private val pinkL = PinkNoise(rng)
        private val pinkR = PinkNoise(rng)
        private val gustL = StateVariableFilter(sampleRate)
        private val gustR = StateVariableFilter(sampleRate)
        private val howlA = StateVariableFilter(sampleRate)
        private val howlB = StateVariableFilter(sampleRate)
        private val touchWhistle = StateVariableFilter(sampleRate)

        private var phaseA = 0.0
        private var phaseB = 2.1
        private var howlPhase = 0.8
        private var panPhase = 0.0
        private var touchGustEnv = 0.0
        private var touchGustPan = 0.5
        private var touchGustPitch = 650.0

        override fun onTouch(normX: Double, normY: Double, intensity: Double) {
            touchGustEnv = (touchGustEnv + 0.42 * intensity).coerceAtMost(0.75)
            touchGustPan = normX.coerceIn(0.12, 0.88)
            touchGustPitch = 460.0 + (1.0 - normY) * 580.0
        }

        override fun nextStereo(out: DoubleArray) {
            // Long, dramatic alpine wind arcs (~15.5s & ~24s) that drop down to crisp mountain quiet
            phaseA += TWO_PI * 0.064 / sampleRate
            phaseB += TWO_PI * 0.042 / sampleRate
            howlPhase += TWO_PI * 0.052 / sampleRate
            panPhase += TWO_PI * 0.075 / sampleRate
            if (phaseA > TWO_PI) phaseA -= TWO_PI
            if (phaseB > TWO_PI) phaseB -= TWO_PI
            if (howlPhase > TWO_PI) howlPhase -= TWO_PI
            if (panPhase > TWO_PI) panPhase -= TWO_PI

            val gustArcL = 0.18 + 0.56 * (0.5 + 0.5 * sin(phaseA)).pow(2.0) + 0.26 * (0.5 + 0.5 * cos(phaseB)).pow(1.8)
            val gustArcR = 0.18 + 0.56 * (0.5 + 0.5 * sin(phaseA + 0.9)).pow(2.0) + 0.26 * (0.5 + 0.5 * cos(phaseB - 0.8)).pow(1.8)

            val pL = pinkL.next()
            val pR = pinkR.next()

            // Sweeping low-mid mountain gust body
            val bodyL = gustL.processBandPass(pL, 240.0 + 360.0 * gustArcL, 1.7) * 0.68 * gustArcL
            val bodyR = gustR.processBandPass(pR, 260.0 + 360.0 * gustArcR, 1.7) * 0.68 * gustArcR

            // Two musical resonant aeolian mountain-ridge wind whistles panning smoothly across stereo
            val howlEnv = (0.5 + 0.5 * sin(howlPhase)).pow(2.6)
            val mono = (pL + pR) * 0.5
            val whistle1 = howlA.processBandPass(mono, 420.0 + 260.0 * gustArcL, 5.8) * 0.28 * howlEnv
            val whistle2 = howlB.processBandPass(mono, 790.0 + 340.0 * gustArcR, 6.2) * 0.18 * (howlEnv * gustArcR)
            val pan = 0.5 + 0.34 * sin(panPhase)

            // Interactive snow-swirl breeze whistle following touch
            var twL = 0.0
            var twR = 0.0
            if (touchGustEnv > 0.001) {
                val swirl = touchWhistle.processBandPass(mono, touchGustPitch, 4.4) * touchGustEnv * 0.34
                twL = swirl * (1.0 - touchGustPan) * 1.3
                twR = swirl * touchGustPan * 1.3
                touchGustEnv *= 0.99984
            }

            out[0] = (bodyL + whistle1 * (1.0 - pan) * 1.4 + whistle2 * pan * 1.2 + twL) * 0.96
            out[1] = (bodyR + whistle1 * pan * 1.4 + whistle2 * (1.0 - pan) * 1.2 + twR) * 0.96
        }
    }

    // 11. RESONANCE: Pure harmonic Tibetan singing-bowl drone & softly struck crystalline overtone bells (zero static)
    private class ResonanceGenerator(
        private val sampleRate: Int,
        private val rng: Random
    ) : AmbientGenerator {
        private val baseFreqs = doubleArrayOf(146.83, 220.00, 293.66, 329.63, 440.00)
        private val phasesL = DoubleArray(baseFreqs.size) { it * 0.7 }
        private val phasesR = DoubleArray(baseFreqs.size) { it * 1.1 }
        private val lfoPhases = DoubleArray(baseFreqs.size) { it * 1.3 }
        private val lfoRates = doubleArrayOf(0.052, 0.068, 0.041, 0.059, 0.076)
        private val weights = doubleArrayOf(0.30, 0.22, 0.17, 0.12, 0.09)

        // Gently struck harmonic singing-bowl chime blooming every ~7-12 seconds
        private val chimeNotes = doubleArrayOf(293.66, 329.63, 440.00, 587.33, 659.25)
        private var chimeEnv = 0.0
        private var chimeFreq = 440.0
        private var chimePhase1 = 0.0
        private var chimePhase2 = 0.0
        private var chimePan = 0.5
        private var chimeWait = sampleRate * 3

        override fun onTouch(normX: Double, normY: Double, intensity: Double) {
            val idx = ((1.0 - normY) * (chimeNotes.size - 1)).toInt().coerceIn(0, chimeNotes.size - 1)
            chimeEnv = (0.18 + intensity * 0.12).coerceAtMost(0.30)
            chimeFreq = chimeNotes[idx]
            chimePhase1 = 0.0
            chimePhase2 = 0.0
            chimePan = normX.coerceIn(0.14, 0.86)
            chimeWait = (sampleRate * (7.5 + rng.nextDouble() * 4.5)).toInt()
        }

        override fun nextStereo(out: DoubleArray) {
            var sumL = 0.0
            var sumR = 0.0

            for (i in baseFreqs.indices) {
                lfoPhases[i] += TWO_PI * lfoRates[i] / sampleRate
                if (lfoPhases[i] > TWO_PI) lfoPhases[i] -= TWO_PI

                val breath = 0.42 + 0.58 * (0.5 + 0.5 * sin(lfoPhases[i]))
                val detune = 0.35 + i * 0.12
                phasesL[i] += TWO_PI * (baseFreqs[i] - detune * 0.5) / sampleRate
                phasesR[i] += TWO_PI * (baseFreqs[i] + detune * 0.5) / sampleRate
                if (phasesL[i] > TWO_PI) phasesL[i] -= TWO_PI
                if (phasesR[i] > TWO_PI) phasesR[i] -= TWO_PI

                val overtoneL = sin(phasesL[i]) * 0.84 + sin(phasesL[i] * 2.0) * 0.16
                val overtoneR = sin(phasesR[i]) * 0.84 + sin(phasesR[i] * 2.0) * 0.16

                sumL += overtoneL * weights[i] * breath
                sumR += overtoneR * weights[i] * breath
            }

            // Soft singing-bowl chime with gentle metallic 2.756x partial
            var chimeL = 0.0
            var chimeR = 0.0
            if (chimeEnv < 0.0008) {
                chimeWait--
                if (chimeWait <= 0) {
                    chimeEnv = 0.22
                    chimeFreq = chimeNotes[rng.nextInt(chimeNotes.size)]
                    chimePhase1 = 0.0
                    chimePhase2 = 0.0
                    chimePan = 0.22 + rng.nextDouble() * 0.56
                    chimeWait = (sampleRate * (7.5 + rng.nextDouble() * 5.0)).toInt()
                }
            }
            if (chimeEnv > 0.0005) {
                chimePhase1 += TWO_PI * chimeFreq / sampleRate
                chimePhase2 += TWO_PI * (chimeFreq * 2.756) / sampleRate
                val shimmer = 0.85 + 0.15 * sin(chimePhase1 * 0.008)
                val sig = (sin(chimePhase1) * 0.78 + sin(chimePhase2) * 0.22) * chimeEnv * shimmer
                chimeL = sig * (1.0 - chimePan)
                chimeR = sig * chimePan
                chimeEnv *= 0.999982 // ~6.5s velvety singing-bowl decay
            }

            out[0] = (sumL * 0.74 + sumR * 0.26 + chimeL) * 0.92
            out[1] = (sumR * 0.74 + sumL * 0.26 + chimeR) * 0.92
        }
    }

    // 12. NIGHT TRAIN: Warm sleeper-cabin hum, continuous steel wheel-on-rail rolling rumble, heavy bogie rail joints & rare distant horn
    private class NightTrainGenerator(
        private val sampleRate: Int,
        private val rng: Random
    ) : AmbientGenerator {
        private val brownL = BrownNoise(rng, 0.9974)
        private val brownR = BrownNoise(rng, 0.9974)
        private val pinkL = PinkNoise(rng)
        private val pinkR = PinkNoise(rng)
        private val cabinL1 = OnePoleLowPass(sampleRate)
        private val cabinL2 = OnePoleLowPass(sampleRate)
        private val cabinR1 = OnePoleLowPass(sampleRate)
        private val cabinR2 = OnePoleLowPass(sampleRate)
        private val trackRollL = StateVariableFilter(sampleRate)
        private val trackRollR = StateVariableFilter(sampleRate)

        // Heavy damped rail-joint layers (NO hollow mid-range 540 Hz "hoof" resonance!)
        private val bogieThudFilter = StateVariableFilter(sampleRate)
        private val chassisShudderFilter = StateVariableFilter(sampleRate)
        private val steelFlangeFilter = StateVariableFilter(sampleRate)
        private val jointCabinDamp = OnePoleLowPass(sampleRate)

        private var swayPhase = 0.0
        private var motorPhase = 0.0
        private var cycleSample = 0
        // Realistic welded-rail passenger carriage cadence (~2.15s per rail section)
        private val cycleLength = (sampleRate * 2.15).toInt()
        private var bogieEnv = 0.0
        private var shudderEnv = 0.0
        private var flangeEnv = 0.0
        private var jointFreqJitter = 1.0
        private var railAccentPan = 0.5

        // Rare ultra-soft distant nocturnal locomotive chord (~every 26-40s)
        private var hornActive = false
        private var hornSample = 0
        private var hornDuration = 1
        private var hornPhaseA = 0.0
        private var hornPhaseB = 0.0
        private var hornPan = 0.35
        private var hornWait = sampleRate * 14

        override fun onTouch(normX: Double, normY: Double, intensity: Double) {
            val pan = normX.coerceIn(0.18, 0.82)
            if (normY < 0.50 && !hornActive && intensity >= 0.65) {
                hornActive = true
                hornSample = 0
                hornDuration = (sampleRate * (2.4 + rng.nextDouble() * 0.9)).toInt()
                hornPhaseA = 0.0
                hornPhaseB = 0.0
                hornPan = pan
                hornWait = (sampleRate * (24.0 + rng.nextDouble() * 14.0)).toInt()
            } else {
                triggerAxleJoint(strength = (0.72 + intensity * 0.38).coerceAtMost(1.10), pan = pan)
            }
        }

        private fun triggerAxleJoint(strength: Double, pan: Double) {
            val vary = 0.90 + rng.nextDouble() * 0.20
            bogieEnv = (bogieEnv + 0.85 * strength * vary).coerceAtMost(1.25)
            shudderEnv = (shudderEnv + 0.58 * strength * vary).coerceAtMost(0.95)
            flangeEnv = (flangeEnv + 0.28 * strength * vary).coerceAtMost(0.45)
            jointFreqJitter = 0.94 + rng.nextDouble() * 0.12
            railAccentPan = pan
        }

        override fun nextStereo(out: DoubleArray) {
            swayPhase += TWO_PI * 0.18 / sampleRate
            motorPhase += TWO_PI * 66.0 / sampleRate
            if (swayPhase > TWO_PI) swayPhase -= TWO_PI
            if (motorPhase > TWO_PI) motorPhase -= TWO_PI
            val sway = 0.88 + 0.12 * sin(swayPhase)

            val bL = brownL.next()
            val bR = brownR.next()
            val pL = pinkL.next()
            val pR = pinkR.next()

            // Layer 1: Warm, full interior sleeper-cabin rumble + continuous steel wheel-on-rail roll
            // Tuned with tablet-speaker-audible low-mid warmth (zero static hiss)
            val cabL = cabinL2.process(cabinL1.process(bL, 195.0), 170.0) * 0.92 * sway
            val cabR = cabinR2.process(cabinR1.process(bR, 205.0), 178.0) * 0.92 * sway
            val rollFreqL = 235.0 + 32.0 * sin(swayPhase * 1.3)
            val rollFreqR = 248.0 + 32.0 * cos(swayPhase * 1.1)
            val rollL = trackRollL.processBandPass(pL, rollFreqL, 0.80) * 0.46 * sway
            val rollR = trackRollR.processBandPass(pR, rollFreqR, 0.80) * 0.46 * sway
            val tractionPurr = (sin(motorPhase) * 0.58 + sin(motorPhase * 2.0) * 0.42) * 0.068 * sway

            // Layer 2: Authentic passenger-car bogie rail-joint rhythm:
            // Tight front-bogie pair (0.00s, 0.115s) -> rear-bogie pair (0.64s, 0.755s) -> long calm rolling glide
            val hit1 = 0
            val hit2 = (sampleRate * 0.115).toInt()
            val hit3 = (sampleRate * 0.640).toInt()
            val hit4 = (sampleRate * 0.755).toInt()
            when (cycleSample) {
                hit1 -> triggerAxleJoint(strength = 1.00, pan = 0.44)
                hit2 -> triggerAxleJoint(strength = 0.76, pan = 0.48)
                hit3 -> triggerAxleJoint(strength = 0.68, pan = 0.56)
                hit4 -> triggerAxleJoint(strength = 0.54, pan = 0.52)
            }
            cycleSample = (cycleSample + 1) % cycleLength

            // Heavy damped bogie thud + broadband chassis shudder + subtle muffled steel flange shimmer
            var railL = 0.0
            var railR = 0.0
            if (bogieEnv > 0.001 || shudderEnv > 0.001 || flangeEnv > 0.001) {
                val trackNoise = (pL + pR) * 0.5
                val subNoise = (bL + bR) * 0.5
                // Deep low-Q cushioned bogie suspension thump (~115 Hz, clearly audible weight on tablet speakers)
                val bogieThud = bogieThudFilter.processBandPass(
                    subNoise * 0.65 + trackNoise * 0.55,
                    115.0 * jointFreqJitter,
                    0.92
                ) * bogieEnv * 1.45
                // Low-Q damped undercarriage shudder (~245 Hz, Q=0.72 — zero woody hollow pitch!)
                val chassisShudder = chassisShudderFilter.processBandPass(
                    trackNoise,
                    245.0 * jointFreqJitter,
                    0.72
                ) * shudderEnv * 0.85
                // Brief muffled steel-wheel-on-rail contact (~1850 Hz damped through cabin insulation)
                val steelFlange = steelFlangeFilter.processBandPass(
                    trackNoise,
                    1850.0 * jointFreqJitter,
                    0.90
                ) * flangeEnv * 0.24
                val railSig = jointCabinDamp.process(bogieThud + chassisShudder + steelFlange, 1650.0)
                railL = railSig * (1.12 - railAccentPan * 0.26)
                railR = railSig * (0.86 + railAccentPan * 0.26)
                bogieEnv *= 0.9968    // ~72ms heavy floor weight decay
                shudderEnv *= 0.9952  // ~48ms carriage frame settle
                flangeEnv *= 0.9865   // ~17ms crisp damped steel joint contact
            }

            // Layer 3: Soft warm nocturnal train horn far ahead across the plains
            var hornL = 0.0
            var hornR = 0.0
            if (!hornActive) {
                hornWait--
                if (hornWait <= 0) {
                    hornActive = true
                    hornSample = 0
                    hornDuration = (sampleRate * (2.6 + rng.nextDouble() * 1.1)).toInt()
                    hornPhaseA = 0.0
                    hornPhaseB = 0.0
                    hornPan = 0.28 + rng.nextDouble() * 0.44
                }
            } else {
                val u = hornSample.toDouble() / hornDuration.toDouble()
                val env = sin(PI * u).pow(1.7) * 0.068
                // Subtle Doppler settle & classic warm minor-3rd locomotive chord (D#4 + F#4 softened)
                val drift = 1.0 - 0.015 * u
                hornPhaseA += TWO_PI * (311.13 * drift) / sampleRate
                hornPhaseB += TWO_PI * (369.99 * drift) / sampleRate
                val hornSig = (sin(hornPhaseA) * 0.58 + sin(hornPhaseB) * 0.42) * env
                hornL = hornSig * (1.0 - hornPan)
                hornR = hornSig * hornPan

                hornSample++
                if (hornSample >= hornDuration) {
                    hornActive = false
                    hornWait = (sampleRate * (26.0 + rng.nextDouble() * 14.0)).toInt()
                }
            }

            out[0] = (cabL + rollL + tractionPurr + railL + hornL) * 1.38
            out[1] = (cabR + rollR + tractionPurr + railR + hornR) * 1.38
        }
    }
}
