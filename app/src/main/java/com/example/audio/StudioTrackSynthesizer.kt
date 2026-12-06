package com.example.audio

import android.content.Context
import com.example.R
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Generates four studio-grade, seamless stereo PCM compositions cached in app filesDir
 * so Auralis plays lush, responsive music immediately out of the box alongside user-imported tracks.
 */
object StudioTrackSynthesizer {
    const val SAMPLE_RATE = 44100
    private const val TWO_PI = 2.0 * PI

    fun ensureDemoTracks(context: Context): List<AudioTrackItem> {
        val dir = File(context.filesDir, "studio_tracks").apply { mkdirs() }
        val specs = listOf(
            DemoTrackSpec(
                id = "demo_midnight_glass",
                fileName = "midnight_glass_v1.wav",
                title = "Midnight Glass",
                artist = "Auralis Studio",
                album = "Refractions Vol. I",
                genre = "Melodic Electronic",
                bpm = 118,
                musicalKey = "D Minor",
                durationSec = 24,
                coverResId = R.drawable.img_cover_midnight_1796547672439,
                accentHex = 0xFF4CEBFF,
                secondaryHex = 0xFF6B5BFF,
                style = TrackStyle.MELODIC_ELECTRONIC
            ),
            DemoTrackSpec(
                id = "demo_velvet_horizon",
                fileName = "velvet_horizon_v1.wav",
                title = "Velvet Horizon",
                artist = "Solstice & Glass",
                album = "Amber Nocturne",
                genre = "Lo-Fi Chillhop",
                bpm = 84,
                musicalKey = "F Major 7",
                durationSec = 24,
                coverResId = R.drawable.img_cover_velvet_1796547684682,
                accentHex = 0xFFFFB86B,
                secondaryHex = 0xFFD96BFF,
                style = TrackStyle.LOFI_CHILL
            ),
            DemoTrackSpec(
                id = "demo_neon_drift",
                fileName = "neon_drift_v1.wav",
                title = "Neon Drift",
                artist = "Prism Vector",
                album = "Hologram Highway",
                genre = "Synthwave",
                bpm = 124,
                musicalKey = "A Minor",
                durationSec = 24,
                coverResId = R.drawable.img_cover_neon_1796547673737,
                accentHex = 0xFFFF4FD8,
                secondaryHex = 0xFF2CEEF0,
                style = TrackStyle.SYNTHWAVE
            ),
            DemoTrackSpec(
                id = "demo_ethereal_rain",
                fileName = "ethereal_rain_v1.wav",
                title = "Ethereal Rain",
                artist = "Kairo Mist",
                album = "Mercury Tides",
                genre = "Ambient Cinema",
                bpm = 74,
                musicalKey = "C Major 9",
                durationSec = 24,
                coverResId = R.drawable.img_cover_ethereal_1796547674967,
                accentHex = 0xFF64FFDA,
                secondaryHex = 0xFF7B9CFF,
                style = TrackStyle.AMBIENT_CINEMA
            )
        )

        return specs.map { spec ->
            val file = File(dir, spec.fileName)
            if (!file.exists() || file.length() < 44_100L) {
                val pcm = synthesizeTrack(spec)
                writeStereoWav(file, pcm, SAMPLE_RATE)
            }
            AudioTrackItem(
                id = spec.id,
                title = spec.title,
                artist = spec.artist,
                album = spec.album,
                genre = spec.genre,
                bpm = spec.bpm,
                musicalKey = spec.musicalKey,
                durationMs = spec.durationSec * 1000L,
                coverResId = spec.coverResId,
                accentHex = spec.accentHex,
                secondaryHex = spec.secondaryHex,
                filePath = file.absolutePath,
                isSynthesizedDemo = true
            )
        }
    }

    private enum class TrackStyle {
        MELODIC_ELECTRONIC,
        LOFI_CHILL,
        SYNTHWAVE,
        AMBIENT_CINEMA
    }

    private data class DemoTrackSpec(
        val id: String,
        val fileName: String,
        val title: String,
        val artist: String,
        val album: String,
        val genre: String,
        val bpm: Int,
        val musicalKey: String,
        val durationSec: Int,
        val coverResId: Int,
        val accentHex: Long,
        val secondaryHex: Long,
        val style: TrackStyle
    )

    private fun midiToHz(midi: Int): Double = 440.0 * Math.pow(2.0, (midi - 69) / 12.0)

    private fun synthesizeTrack(spec: DemoTrackSpec): ShortArray {
        val totalFrames = spec.durationSec * SAMPLE_RATE
        val out = ShortArray(totalFrames * 2)
        val beatDur = 60.0 / spec.bpm
        val barDur = beatDur * 4.0

        val chords: List<IntArray>
        val bassNotes: IntArray
        val arpPattern: IntArray

        when (spec.style) {
            TrackStyle.MELODIC_ELECTRONIC -> {
                // Dm9 -> Bbmaj7 -> Fmaj7 -> Csus4/C
                chords = listOf(
                    intArrayOf(50, 57, 60, 64, 65),
                    intArrayOf(46, 53, 57, 60, 62),
                    intArrayOf(53, 57, 60, 64, 69),
                    intArrayOf(48, 55, 60, 62, 67)
                )
                bassNotes = intArrayOf(38, 34, 41, 36)
                arpPattern = intArrayOf(0, 2, 4, 3, 2, 4, 1, 3)
            }
            TrackStyle.LOFI_CHILL -> {
                // Fmaj9 -> Em7 -> Dm9 -> Cmaj9
                chords = listOf(
                    intArrayOf(53, 57, 60, 64, 67),
                    intArrayOf(52, 55, 59, 62, 67),
                    intArrayOf(50, 53, 57, 60, 64),
                    intArrayOf(48, 52, 55, 59, 62)
                )
                bassNotes = intArrayOf(41, 40, 38, 36)
                arpPattern = intArrayOf(1, 3, 2, 4, 0, 2, 3, 1)
            }
            TrackStyle.SYNTHWAVE -> {
                // Am -> F -> C -> G
                chords = listOf(
                    intArrayOf(57, 60, 64, 69, 72),
                    intArrayOf(53, 57, 60, 65, 69),
                    intArrayOf(48, 55, 60, 64, 67),
                    intArrayOf(55, 59, 62, 67, 71)
                )
                bassNotes = intArrayOf(33, 29, 36, 31)
                arpPattern = intArrayOf(0, 1, 2, 3, 4, 3, 2, 1)
            }
            TrackStyle.AMBIENT_CINEMA -> {
                // Cmaj9 -> Am9 -> Fmaj7#11 -> G6
                chords = listOf(
                    intArrayOf(48, 55, 59, 62, 64),
                    intArrayOf(45, 52, 55, 59, 64),
                    intArrayOf(41, 48, 52, 57, 62),
                    intArrayOf(43, 50, 55, 59, 64)
                )
                bassNotes = intArrayOf(36, 33, 29, 31)
                arpPattern = intArrayOf(4, 2, 3, 1, 4, 3, 2, 0)
            }
        }

        // Precompute chord frequencies
        val chordFreqs = chords.map { chord -> DoubleArray(chord.size) { midiToHz(chord[it]) } }
        val bassFreqs = DoubleArray(bassNotes.size) { midiToHz(bassNotes[it]) }

        // Deterministic noise seed for hats/vinyl
        var noiseState = 0x13579BDF
        fun nextNoise(): Double {
            noiseState = noiseState * 1664525 + 1013904223
            return ((noiseState ushr 16) and 0x7FFF) / 16384.0 - 1.0
        }

        // Simple 1-pole smooth filter state for hi-hats & vinyl warmth
        var lastNoiseL = 0.0
        var lastNoiseR = 0.0

        for (frame in 0 until totalFrames) {
            val t = frame.toDouble() / SAMPLE_RATE
            val barIdx = ((t / barDur).toInt()) % chords.size
            val barPos = (t % barDur) / barDur
            val beatIdx = ((t / beatDur).toInt())
            val beatPos = (t % beatDur) / beatDur
            val halfBeatPos = ((t % (beatDur * 0.5)) / (beatDur * 0.5))
            val sixteenthIdx = (t / (beatDur * 0.25)).toInt()
            val sixteenthPos = (t % (beatDur * 0.25)) / (beatDur * 0.25)

            // Smooth crossfade envelope at start and end for seamless looping
            val fadeIn = (t / 0.35).coerceIn(0.0, 1.0)
            val fadeOut = ((spec.durationSec - t) / 0.45).coerceIn(0.0, 1.0)
            val masterEnv = fadeIn * fadeOut

            // 1. Lush stereo warm pad (detuned dual-oscillator per chord tone)
            val freqs = chordFreqs[barIdx]
            val padBreath = 0.68 + 0.32 * sin(TWO_PI * (t / (barDur * 2.0)))
            val sidechain = when (spec.style) {
                TrackStyle.MELODIC_ELECTRONIC, TrackStyle.SYNTHWAVE -> 0.42 + 0.58 * (1.0 - exp(-beatPos * 7.5))
                TrackStyle.LOFI_CHILL -> 0.72 + 0.28 * (1.0 - exp(-beatPos * 5.0))
                TrackStyle.AMBIENT_CINEMA -> 0.85 + 0.15 * sin(TWO_PI * barPos)
            }
            var padL = 0.0
            var padR = 0.0
            for (i in freqs.indices) {
                val f = freqs[i]
                val detune = 1.0 + (if (i % 2 == 0) 0.0028 else -0.0026)
                val w1 = sin(TWO_PI * f * t)
                val w2 = sin(TWO_PI * (f * detune) * t + i * 0.7) * 0.55
                val harm2 = sin(TWO_PI * (f * 2.0) * t) * if (spec.style == TrackStyle.SYNTHWAVE) 0.22 else 0.12
                val tone = (w1 + w2 + harm2) * 0.115
                val pan = (i.toDouble() / (freqs.size - 1)) * 0.6 + 0.2 // 0.2..0.8
                padL += tone * (1.0 - pan)
                padR += tone * pan
            }
            padL *= padBreath * sidechain
            padR *= padBreath * sidechain

            // 2. Deep Sub & Analog Bassline
            val bFreq = bassFreqs[barIdx]
            val bassEnv = when (spec.style) {
                TrackStyle.SYNTHWAVE -> exp(-halfBeatPos * 3.8)
                TrackStyle.MELODIC_ELECTRONIC -> 0.35 + 0.65 * exp(-beatPos * 2.2)
                TrackStyle.LOFI_CHILL -> exp(-barPos * 1.9) * (0.65 + 0.35 * exp(-beatPos * 3.0))
                TrackStyle.AMBIENT_CINEMA -> 0.55 + 0.45 * sin(PI * barPos)
            }
            val subSine = sin(TWO_PI * bFreq * t)
            val bassHarm = sin(TWO_PI * bFreq * 2.0 * t) * 0.28 + sin(TWO_PI * bFreq * 3.0 * t) * 0.08
            val bassSample = (subSine * 0.30 + bassHarm * 0.14) * bassEnv

            // 3. Crystalline Melodic Arpeggio / Pluck / Bell Lead
            val step = arpPattern[sixteenthIdx % arpPattern.size]
            val leadFreq = freqs[step % freqs.size] * (if (spec.style == TrackStyle.AMBIENT_CINEMA) 2.0 else 2.0)
            val arpTrigger = when (spec.style) {
                TrackStyle.MELODIC_ELECTRONIC -> (sixteenthIdx % 2 == 0) || (sixteenthIdx % 8 == 5)
                TrackStyle.SYNTHWAVE -> true
                TrackStyle.LOFI_CHILL -> (sixteenthIdx % 4 == 0) || (sixteenthIdx % 8 == 6)
                TrackStyle.AMBIENT_CINEMA -> (sixteenthIdx % 6 == 0)
            }
            var leadL = 0.0
            var leadR = 0.0
            if (arpTrigger) {
                val decayRate = if (spec.style == TrackStyle.AMBIENT_CINEMA) 2.2 else 7.5
                val env = exp(-sixteenthPos * decayRate) * (1.0 - exp(-sixteenthPos * 120.0))
                val bell = sin(TWO_PI * leadFreq * t) +
                    sin(TWO_PI * leadFreq * 2.0 * t) * 0.25 * exp(-sixteenthPos * 10.0) +
                    sin(TWO_PI * leadFreq * 3.0 * t) * 0.10 * exp(-sixteenthPos * 16.0)
                val stereoOrbit = 0.5 + 0.38 * sin(sixteenthIdx * 0.85)
                val amp = when (spec.style) {
                    TrackStyle.SYNTHWAVE -> 0.16
                    TrackStyle.MELODIC_ELECTRONIC -> 0.15
                    TrackStyle.LOFI_CHILL -> 0.14
                    TrackStyle.AMBIENT_CINEMA -> 0.13
                }
                leadL = bell * env * amp * (1.0 - stereoOrbit)
                leadR = bell * env * amp * stereoOrbit
            }

            // 4. Kick, Snare & Shimmering Percussion
            var percL = 0.0
            var percR = 0.0
            if (spec.style != TrackStyle.AMBIENT_CINEMA) {
                // Punchy Analog Kick
                val kickOn = when (spec.style) {
                    TrackStyle.MELODIC_ELECTRONIC, TrackStyle.SYNTHWAVE -> true
                    TrackStyle.LOFI_CHILL -> (beatIdx % 4 == 0) || (beatIdx % 4 == 2 && beatPos < 0.5)
                    else -> false
                }
                if (kickOn && beatPos < 0.32) {
                    val kt = beatPos * beatDur
                    val pitchSweep = 46.0 + 115.0 * exp(-kt * 36.0)
                    val kickEnv = exp(-kt * 11.5)
                    val kick = sin(TWO_PI * pitchSweep * kt) * kickEnv * 0.38
                    percL += kick
                    percR += kick
                }

                // Soft Snare / Clap on beats 2 & 4
                if (beatIdx % 2 == 1 && beatPos < 0.22) {
                    val st = beatPos * beatDur
                    val n = nextNoise()
                    val snareEnv = exp(-st * 22.0)
                    val body = sin(TWO_PI * 195.0 * st) * exp(-st * 30.0) * 0.14
                    val snap = n * snareEnv * 0.15
                    percL += body + snap * 0.92
                    percR += body + snap * 1.08
                }

                // Crisp Hi-Hat on offbeats / 8ths
                val hatEnv = exp(-halfBeatPos * 34.0)
                val rawN = nextNoise()
                val hpL = rawN - lastNoiseL * 0.86
                lastNoiseL = rawN
                val hpR = (nextNoise()) - lastNoiseR * 0.86
                lastNoiseR = rawN
                val hatGain = if (spec.style == TrackStyle.LOFI_CHILL) 0.032 else 0.048
                percL += hpL * hatEnv * hatGain
                percR += hpR * hatEnv * hatGain
            } else {
                // Gentle shimmering rain/air texture for Ambient Cinema
                val rawN = nextNoise()
                lastNoiseL = lastNoiseL * 0.94 + rawN * 0.06
                percL += lastNoiseL * 0.025
                percR += lastNoiseL * 0.025
            }

            // Gentle soft-clipping mastering glue
            val mixL = tanh((padL + bassSample + leadL + percL) * 1.25) * 0.88 * masterEnv
            val mixR = tanh((padR + bassSample + leadR + percR) * 1.25) * 0.88 * masterEnv

            out[frame * 2] = (mixL * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
            out[frame * 2 + 1] = (mixR * 32767.0).toInt().coerceIn(-32768, 32767).toShort()
        }

        return out
    }

    fun writeStereoWav(file: File, pcmInterleaved: ShortArray, sampleRate: Int) {
        val dataBytes = pcmInterleaved.size * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(36 + dataBytes)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(2) // Stereo
            putInt(sampleRate)
            putInt(sampleRate * 4) // Byte rate
            putShort(4) // Block align
            putShort(16) // Bits per sample
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(dataBytes)
        }.array()

        val pcmBytes = ByteArray(dataBytes)
        val bb = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
        for (sample in pcmInterleaved) {
            bb.putShort(sample)
        }

        FileOutputStream(file).use { fos ->
            fos.write(header)
            fos.write(pcmBytes)
        }
    }
}
