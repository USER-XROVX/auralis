package com.example.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Real-time Stereo Studio DSP Engine:
 * - 10-Band Peaking Biquad Graphic Equalizer + Preamp + Sub-Bass Shelf + Stereo Mid/Side Width
 * - True Stereo Freeverb (4 damped comb filters + 2 allpass diffusers per channel)
 * - Stereo Ping-Pong Delay / Echo
 * - 8D Spatial Audio Orbit Panner
 * - Analog Tape Warmth (soft saturation) & Resonant Low-Pass Cutoff Filter
 * - Live 24-Band Spectral Energy Extraction for Liquid Glass Visualizer
 */
class DspAudioProcessor(private val sampleRate: Int = 44100) {

    // 10-band biquad EQ state (stereo)
    private val eqFiltersL = Array(10) { BiquadFilter() }
    private val eqFiltersR = Array(10) { BiquadFilter() }
    private val bassShelfL = BiquadFilter()
    private val bassShelfR = BiquadFilter()
    private val lowPassL = BiquadFilter()
    private val lowPassR = BiquadFilter()

    // True stereo Freeverb comb + allpass lines (sized relative to 44.1kHz)
    private val combDelaysL = intArrayOf(1116, 1188, 1277, 1356)
    private val combDelaysR = intArrayOf(1139, 1211, 1300, 1379)
    private val allpassDelaysL = intArrayOf(556, 441)
    private val allpassDelaysR = intArrayOf(579, 464)

    private val combsL = Array(4) { CombFilter(scaleDelay(combDelaysL[it])) }
    private val combsR = Array(4) { CombFilter(scaleDelay(combDelaysR[it])) }
    private val allpassesL = Array(2) { AllpassFilter(scaleDelay(allpassDelaysL[it])) }
    private val allpassesR = Array(2) { AllpassFilter(scaleDelay(allpassDelaysR[it])) }

    // Stereo ping-pong echo delay line (up to 1.0s)
    private val maxEchoSamples = sampleRate
    private val echoBufL = FloatArray(maxEchoSamples)
    private val echoBufR = FloatArray(maxEchoSamples)
    private var echoWriteIdx = 0

    // 8D spatial LFO phase
    private var orbitPhase = 0.0

    // Live 24-band Goertzel / multi-band analyzer frequencies (35 Hz -> 14 kHz logarithmic)
    private val analyzerFreqs = FloatArray(24) { idx ->
        (35.0 * (14000.0 / 35.0).pow(idx / 23.0)).toFloat()
    }
    private val smoothedSpectrum = FloatArray(24)

    @Volatile
    private var eqState: EqualizerState = EqualizerState()

    @Volatile
    private var remixState: RemixDspState = RemixDspState()

    @Volatile
    private var coefficientsDirty = true

    private fun scaleDelay(base44k: Int): Int =
        ((base44k.toDouble() * sampleRate) / 44100.0).toInt().coerceAtLeast(32)

    fun updateParameters(eq: EqualizerState, remix: RemixDspState) {
        eqState = eq
        remixState = remix
        coefficientsDirty = true
    }

    fun resetTails() {
        eqFiltersL.forEach { it.reset() }
        eqFiltersR.forEach { it.reset() }
        bassShelfL.reset()
        bassShelfR.reset()
        lowPassL.reset()
        lowPassR.reset()
        combsL.forEach { it.clear() }
        combsR.forEach { it.clear() }
        allpassesL.forEach { it.clear() }
        allpassesR.forEach { it.clear() }
        echoBufL.fill(0f)
        echoBufR.fill(0f)
        echoWriteIdx = 0
        orbitPhase = 0.0
        smoothedSpectrum.fill(0f)
    }

    private fun recalcCoefficients() {
        val eq = eqState
        val rmx = remixState
        val freqs = EqualizerState.BAND_FREQUENCIES_HZ
        for (i in 0 until 10) {
            val gain = if (eq.enabled) eq.bandsDb.getOrElse(i) { 0f }.coerceIn(-12f, 12f) else 0f
            eqFiltersL[i].setPeakingEq(sampleRate.toDouble(), freqs[i].toDouble(), 1.25, gain.toDouble())
            eqFiltersR[i].setPeakingEq(sampleRate.toDouble(), freqs[i].toDouble(), 1.25, gain.toDouble())
        }
        val bassDb = if (eq.enabled) eq.bassBoost.coerceIn(0f, 1f) * 9.0 else 0.0
        bassShelfL.setLowShelf(sampleRate.toDouble(), 85.0, 0.8, bassDb)
        bassShelfR.setLowShelf(sampleRate.toDouble(), 85.0, 0.8, bassDb)

        val lpfCutoff = rmx.lowPassCutoffHz.coerceIn(1200f, 20000f).toDouble()
        lowPassL.setLowPass(sampleRate.toDouble(), lpfCutoff, 0.75)
        lowPassR.setLowPass(sampleRate.toDouble(), lpfCutoff, 0.75)

        val feedback = (0.72f + rmx.reverbRoomSize.coerceIn(0.1f, 0.98f) * 0.24f).coerceAtMost(0.96f)
        val damp = rmx.reverbDamping.coerceIn(0.05f, 0.92f) * 0.65f
        for (i in 0 until 4) {
            combsL[i].feedback = feedback
            combsL[i].damp = damp
            combsR[i].feedback = feedback
            combsR[i].damp = damp
        }
        coefficientsDirty = false
    }

    /**
     * Effective playback speed multiplier combining Speed ratio + Pitch semitones.
     */
    fun effectiveResampleStep(): Double {
        val rmx = remixState
        if (!rmx.enabled || rmx.bypassDryCompare) return 1.0
        val pitchFactor = 2.0.pow(rmx.pitchSemitones.toDouble() / 12.0)
        return (rmx.speedRatio.toDouble() * pitchFactor).coerceIn(0.55, 1.75)
    }

    /**
     * Processes one output chunk of stereo interleaved 16-bit PCM directly from the source PCM buffer
     * starting at fractional frame position `startFramePos`. Returns the updated fractional frame position
     * and writes 24 live spectral bars into `spectrumOut` (optional).
     */
    fun processBlock(
        sourceStereoPcm: ShortArray,
        startFramePos: Double,
        outInterleaved: ShortArray,
        framesToRender: Int,
        loopAtEnd: Boolean,
        spectrumOut: FloatArray? = null
    ): Double {
        if (coefficientsDirty) {
            recalcCoefficients()
        }
        val eq = eqState
        val rmx = remixState
        val applyFx = rmx.enabled && !rmx.bypassDryCompare
        val totalSourceFrames = sourceStereoPcm.size / 2
        if (totalSourceFrames < 2) {
            outInterleaved.fill(0)
            return startFramePos
        }

        val step = effectiveResampleStep()
        val preampLinear = if (eq.enabled) 10.0.pow(eq.preampDb.coerceIn(-6f, 6f) / 20.0).toFloat() else 1f
        val stereoWidth = if (eq.enabled) eq.stereoWidth.coerceIn(0.5f, 1.8f) else 1f

        val revMix = if (applyFx) rmx.reverbMix.coerceIn(0f, 0.9f) else 0f
        val echoMix = if (applyFx) rmx.echoMix.coerceIn(0f, 0.7f) else 0f
        val echoDelaySamples = ((rmx.echoDelayMs.coerceIn(60f, 900f) / 1000f) * sampleRate)
            .toInt().coerceIn(256, maxEchoSamples - 1)
        val echoFb = rmx.echoFeedback.coerceIn(0f, 0.78f)
        val orbitDepth = if (applyFx) rmx.spatial8dDepth.coerceIn(0f, 1f) else 0f
        val orbitDelta = (2.0 * PI * rmx.spatial8dSpeedHz.coerceIn(0.04f, 0.8f)) / sampleRate
        val warmth = if (applyFx) rmx.warmthDrive.coerceIn(0f, 1f) else 0f
        val applyLpf = applyFx && rmx.lowPassCutoffHz < 18500f

        var framePos = startFramePos
        // Collect a mono window for real-time spectrum analysis
        val monoSampleWindow = if (spectrumOut != null) FloatArray(framesToRender) else null

        for (i in 0 until framesToRender) {
            if (framePos >= totalSourceFrames - 1) {
                if (loopAtEnd) {
                    framePos %= (totalSourceFrames - 1).toDouble()
                } else {
                    // Render reverb/echo tail smoothly even after track end
                    var l = 0f
                    var r = 0f
                    if (revMix > 0.005f) {
                        val (rl, rr) = processReverb(0f, 0f)
                        l += rl * revMix
                        r += rr * revMix
                    }
                    outInterleaved[i * 2] = floatToShort(l)
                    outInterleaved[i * 2 + 1] = floatToShort(r)
                    if (monoSampleWindow != null) monoSampleWindow[i] = (l + r) * 0.5f
                    continue
                }
            }

            // Linear-interpolated stereo resampling
            val idx0 = framePos.toInt().coerceIn(0, totalSourceFrames - 2)
            val frac = (framePos - idx0).toFloat()
            val idx1 = idx0 + 1
            val sL0 = sourceStereoPcm[idx0 * 2] / 32768f
            val sR0 = sourceStereoPcm[idx0 * 2 + 1] / 32768f
            val sL1 = sourceStereoPcm[idx1 * 2] / 32768f
            val sR1 = sourceStereoPcm[idx1 * 2 + 1] / 32768f

            var l = (sL0 + (sL1 - sL0) * frac) * preampLinear
            var r = (sR0 + (sR1 - sR0) * frac) * preampLinear

            // 1. 10-band Graphic EQ + Sub-Bass Shelf
            if (eq.enabled) {
                for (b in 0 until 10) {
                    l = eqFiltersL[b].process(l)
                    r = eqFiltersR[b].process(r)
                }
                if (eq.bassBoost > 0.01f) {
                    l = bassShelfL.process(l)
                    r = bassShelfR.process(r)
                }
                // Stereo Width (Mid-Side)
                if (abs(stereoWidth - 1f) > 0.02f) {
                    val mid = (l + r) * 0.5f
                    val side = (l - r) * 0.5f * stereoWidth
                    l = mid + side
                    r = mid - side
                }
            }

            // 2. Analog Tape Warmth Saturation + Low-Pass Filter (Lo-Fi / Underwater character)
            if (warmth > 0.01f) {
                val drive = 1f + warmth * 2.6f
                l = tanh((l * drive).toDouble()).toFloat() / (1f + warmth * 0.45f)
                r = tanh((r * drive).toDouble()).toFloat() / (1f + warmth * 0.45f)
            }
            if (applyLpf) {
                l = lowPassL.process(l)
                r = lowPassR.process(r)
            }

            // 3. Stereo Ping-Pong Echo / Delay
            if (echoMix > 0.005f) {
                var readIdx = echoWriteIdx - echoDelaySamples
                if (readIdx < 0) readIdx += maxEchoSamples
                val delL = echoBufL[readIdx]
                val delR = echoBufR[readIdx]
                // Ping-pong cross-feedback
                echoBufL[echoWriteIdx] = (l + delR * echoFb).coerceIn(-1.5f, 1.5f)
                echoBufR[echoWriteIdx] = (r + delL * echoFb).coerceIn(-1.5f, 1.5f)
                echoWriteIdx = (echoWriteIdx + 1) % maxEchoSamples
                l = l * (1f - echoMix * 0.35f) + delL * echoMix
                r = r * (1f - echoMix * 0.35f) + delR * echoMix
            } else {
                echoBufL[echoWriteIdx] = 0f
                echoBufR[echoWriteIdx] = 0f
                echoWriteIdx = (echoWriteIdx + 1) % maxEchoSamples
            }

            // 4. Stereo Freeverb Cathedral / Hall Reverb
            if (revMix > 0.005f) {
                val (wetL, wetR) = processReverb(l, r)
                val dryGain = 1f - revMix * 0.45f
                l = l * dryGain + wetL * revMix * 1.15f
                r = r * dryGain + wetR * revMix * 1.15f
            }

            // 5. 8D Spatial Orbit Audio Panner
            if (orbitDepth > 0.01f) {
                orbitPhase += orbitDelta
                if (orbitPhase > 2.0 * PI) orbitPhase -= 2.0 * PI
                val pan = sin(orbitPhase).toFloat() * orbitDepth // -1..+1
                val angle = (pan + 1f) * (PI.toFloat() * 0.25f) // 0..pi/2
                val gainL = cos(angle) * 1.28f
                val gainR = sin(angle) * 1.28f
                // Keep subtle proximity glow at center
                val blend = 1f - orbitDepth * 0.65f
                l *= (blend + (1f - blend) * gainL)
                r *= (blend + (1f - blend) * gainR)
            }

            // Mastering soft limiter prevents digital clipping
            l = softLimit(l)
            r = softLimit(r)

            outInterleaved[i * 2] = floatToShort(l)
            outInterleaved[i * 2 + 1] = floatToShort(r)
            if (monoSampleWindow != null) monoSampleWindow[i] = (l + r) * 0.5f

            framePos += step
        }

        if (spectrumOut != null && monoSampleWindow != null) {
            computeSpectrum24(monoSampleWindow, spectrumOut)
        }

        return framePos
    }

    private fun processReverb(inL: Float, inR: Float): Pair<Float, Float> {
        val inputMono = (inL + inR) * 0.018f
        var accL = 0f
        var accR = 0f
        for (c in 0 until 4) {
            accL += combsL[c].process(inputMono)
            accR += combsR[c].process(inputMono)
        }
        var outL = accL
        var outR = accR
        for (a in 0 until 2) {
            outL = allpassesL[a].process(outL)
            outR = allpassesR[a].process(outR)
        }
        // Subtle stereo width crossmix inside reverb tank
        return (outL * 0.85f + outR * 0.15f) to (outR * 0.85f + outL * 0.15f)
    }

    private fun computeSpectrum24(mono: FloatArray, out: FloatArray) {
        val n = mono.size.coerceAtMost(256)
        if (n < 32) return
        for (b in 0 until 24) {
            val freq = analyzerFreqs[b]
            val omega = (2.0 * PI * freq) / sampleRate
            val coeff = (2.0 * cos(omega)).toFloat()
            var q0 = 0f
            var q1 = 0f
            var q2 = 0f
            for (i in 0 until n) {
                // Hann window weighting for clean spectral bars
                q0 = coeff * q1 - q2 + mono[i]
                q2 = q1
                q1 = q0
            }
            val power = (q1 * q1 + q2 * q2 - q1 * q2 * coeff).coerceAtLeast(0f)
            val mag = (sqrt(power) / (n * 0.22f)).coerceIn(0f, 1.25f)
            // Perceptual weighting so high frequencies stay lively
            val tilt = 0.72f + (b / 23f) * 0.75f
            val target = (mag * tilt).coerceIn(0.03f, 1.0f)
            val prev = smoothedSpectrum[b]
            smoothedSpectrum[b] = if (target > prev) {
                prev * 0.35f + target * 0.65f
            } else {
                prev * 0.78f + target * 0.22f
            }
            out[b] = smoothedSpectrum[b]
        }
    }

    private fun softLimit(x: Float): Float =
        if (abs(x) <= 0.85f) x else tanh(x.toDouble()).toFloat()

    private fun floatToShort(x: Float): Short =
        (x * 32767f).toInt().coerceIn(-32768, 32767).toShort()

    // --- Internal DSP Primitives ---

    private class BiquadFilter {
        private var b0 = 1.0
        private var b1 = 0.0
        private var b2 = 0.0
        private var a1 = 0.0
        private var a2 = 0.0
        private var z1 = 0.0
        private var z2 = 0.0

        fun reset() {
            z1 = 0.0
            z2 = 0.0
        }

        fun setPeakingEq(fs: Double, freq: Double, q: Double, gainDb: Double) {
            val f = freq.coerceIn(20.0, fs * 0.45)
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * f / fs
            val cosW = cos(w0)
            val alpha = sin(w0) / (2.0 * q)

            val nb0 = 1.0 + alpha * a
            val nb1 = -2.0 * cosW
            val nb2 = 1.0 - alpha * a
            val na0 = 1.0 + alpha / a
            val na1 = -2.0 * cosW
            val na2 = 1.0 - alpha / a

            b0 = nb0 / na0
            b1 = nb1 / na0
            b2 = nb2 / na0
            a1 = na1 / na0
            a2 = na2 / na0
        }

        fun setLowShelf(fs: Double, freq: Double, q: Double, gainDb: Double) {
            val f = freq.coerceIn(20.0, fs * 0.45)
            val a = 10.0.pow(gainDb / 40.0)
            val w0 = 2.0 * PI * f / fs
            val cosW = cos(w0)
            val sinW = sin(w0)
            val alpha = sinW / (2.0 * q)
            val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

            val nb0 = a * ((a + 1.0) - (a - 1.0) * cosW + twoSqrtAAlpha)
            val nb1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosW)
            val nb2 = a * ((a + 1.0) - (a - 1.0) * cosW - twoSqrtAAlpha)
            val na0 = (a + 1.0) + (a - 1.0) * cosW + twoSqrtAAlpha
            val na1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosW)
            val na2 = (a + 1.0) + (a - 1.0) * cosW - twoSqrtAAlpha

            b0 = nb0 / na0
            b1 = nb1 / na0
            b2 = nb2 / na0
            a1 = na1 / na0
            a2 = na2 / na0
        }

        fun setLowPass(fs: Double, freq: Double, q: Double) {
            val f = freq.coerceIn(120.0, fs * 0.47)
            val w0 = 2.0 * PI * f / fs
            val cosW = cos(w0)
            val alpha = sin(w0) / (2.0 * q)

            val nb0 = (1.0 - cosW) * 0.5
            val nb1 = 1.0 - cosW
            val nb2 = (1.0 - cosW) * 0.5
            val na0 = 1.0 + alpha
            val na1 = -2.0 * cosW
            val na2 = 1.0 - alpha

            b0 = nb0 / na0
            b1 = nb1 / na0
            b2 = nb2 / na0
            a1 = na1 / na0
            a2 = na2 / na0
        }

        fun process(input: Float): Float {
            val x = input.toDouble()
            val y = b0 * x + z1
            z1 = b1 * x - a1 * y + z2
            z2 = b2 * x - a2 * y
            return y.toFloat()
        }
    }

    private class CombFilter(size: Int) {
        private val buffer = FloatArray(size)
        private var idx = 0
        private var filterStore = 0f
        var feedback = 0.84f
        var damp = 0.25f

        fun clear() {
            buffer.fill(0f)
            idx = 0
            filterStore = 0f
        }

        fun process(input: Float): Float {
            val output = buffer[idx]
            filterStore = output * (1f - damp) + filterStore * damp
            buffer[idx] = input + filterStore * feedback
            idx++
            if (idx >= buffer.size) idx = 0
            return output
        }
    }

    private class AllpassFilter(size: Int) {
        private val buffer = FloatArray(size)
        private var idx = 0

        fun clear() {
            buffer.fill(0f)
            idx = 0
        }

        fun process(input: Float): Float {
            val bufOut = buffer[idx]
            val output = -input + bufOut
            buffer[idx] = input + bufOut * 0.5f
            idx++
            if (idx >= buffer.size) idx = 0
            return output
        }
    }
}
