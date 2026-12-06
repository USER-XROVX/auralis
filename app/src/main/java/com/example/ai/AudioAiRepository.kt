package com.example.ai

import android.util.Log
import com.example.audio.AiEqRecommendation
import com.example.audio.AiRemixBlueprint
import com.example.audio.AudioTrackItem
import com.example.audio.EqualizerState
import com.example.audio.RemixDspState
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AudioAiRepository"
private const val PRIMARY_MODEL = "gemini-4-carbon"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 85_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

/**
 * Gemini-powered AI Mastering Equalizer & AI Reverb/Remix Producer via Firebase AI Logic.
 * Uses gemini-4-carbon with ThinkingLevel.HIGH (without maxOutputTokens) for complex acoustic
 * engineering and multi-effect DSP remix synthesis, with transient failover to gemini-3.5-flash-lite.
 */
class AudioAiRepository {

    private val eqSchema = Schema.obj(
        properties = mapOf(
            "presetName" to Schema.string(description = "Short studio preset name (2-4 words)"),
            "bandsDb" to Schema.array(
                items = Schema.double(description = "Gain in dB between -12.0 and 12.0"),
                description = "Exactly 10 EQ band gains in dB for 31Hz, 62Hz, 125Hz, 250Hz, 500Hz, 1kHz, 2kHz, 4kHz, 8kHz, 16kHz"
            ),
            "bassBoost" to Schema.double(description = "Sub-bass shelf intensity from 0.0 to 1.0"),
            "stereoWidth" to Schema.double(description = "Stereo mid-side width multiplier from 0.7 to 1.6"),
            "preampDb" to Schema.double(description = "Preamp gain compensation in dB from -4.0 to 4.0"),
            "rationale" to Schema.string(description = "Concise mastering engineer rationale explaining the frequency choices (2-3 sentences)"),
            "listeningTip" to Schema.string(description = "One practical headphone or room acoustics listening tip")
        )
    )

    private val remixSchema = Schema.obj(
        properties = mapOf(
            "remixTitle" to Schema.string(description = "Creative remix edition name, e.g. 'Midnight Cathedral Slowed' or 'Tokyo Prism Nightcore'"),
            "vibeSummary" to Schema.string(description = "Short poetic 1-line summary of the sonic mood"),
            "productionNotes" to Schema.string(description = "Mastering producer notes detailing how reverb, speed, pitch, echo, and EQ shape this remix (2-3 sentences)"),
            "speedRatio" to Schema.double(description = "Playback speed multiplier from 0.70 to 1.35 (e.g. 0.84 for slowed+reverb, 1.22 for nightcore)"),
            "pitchSemitones" to Schema.double(description = "Pitch shift in semitones from -5.0 to 5.0"),
            "reverbMix" to Schema.double(description = "Stereo reverb wet mix from 0.0 to 0.88"),
            "reverbRoomSize" to Schema.double(description = "Reverb room size from 0.20 to 0.96"),
            "reverbDamping" to Schema.double(description = "High-frequency reverb damping from 0.10 to 0.85"),
            "echoMix" to Schema.double(description = "Ping-pong stereo delay wet mix from 0.0 to 0.65"),
            "echoDelayMs" to Schema.double(description = "Delay time in milliseconds from 90.0 to 620.0"),
            "echoFeedback" to Schema.double(description = "Delay feedback amount from 0.0 to 0.72"),
            "spatial8dDepth" to Schema.double(description = "8D binaural stereo orbit depth from 0.0 to 1.0"),
            "spatial8dSpeedHz" to Schema.double(description = "8D orbit rotation frequency in Hz from 0.08 to 0.45"),
            "warmthDrive" to Schema.double(description = "Analog tape warmth saturation from 0.0 to 0.90"),
            "lowPassCutoffHz" to Schema.double(description = "Low-pass filter cutoff in Hz from 2400.0 to 20000.0 (20000 means open/bright)"),
            "bassBoost" to Schema.double(description = "Sub-bass boost from 0.0 to 1.0"),
            "eqBandsDb" to Schema.array(
                items = Schema.double(description = "Gain in dB between -12.0 and 12.0"),
                description = "Exactly 10 EQ band gains in dB for 31Hz, 62Hz, 125Hz, 250Hz, 500Hz, 1kHz, 2kHz, 4kHz, 8kHz, 16kHz"
            )
        )
    )

    private val eqSystemInstruction = content {
        text(
            "You are a Grammy-winning mastering audio engineer inside Auralis, a professional music player. " +
                "Given track metadata, current EQ state, and the listener's acoustic request, reason deeply about " +
                "psychoacoustics, Fletcher-Munson loudness curves, headphone impedance resonance, and musical genre balance " +
                "to output a precise, musical, distortion-free 10-band graphic EQ curve (31Hz to 16kHz) as strict JSON."
        )
    }

    private val remixSystemInstruction = content {
        text(
            "You are an elite electronic music producer and spatial remix engineer inside Auralis Studio. " +
                "Given the active song's genre, BPM, musical key, and the user's creative remix prompt (such as " +
                "Slowed + Cathedral Reverb, Nightcore, 8D Spatial Orbit, Lo-Fi Vinyl Rain, Dub Echo, Vaporwave, or custom moods), " +
                "design a cohesive, authentic real-time DSP remix recipe with harmonic tempo/pitch alignment, stereo Freeverb sizing, " +
                "tempo-synced ping-pong echo delay in ms, 8D orbit motion, analog tape warmth, filter cutoff, and a matching 10-band EQ curve."
        )
    }

    private fun buildEqModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = eqSchema
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = eqSystemInstruction
        )

    private fun buildRemixModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = remixSchema
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = remixSystemInstruction
        )

    private val primaryEqModel by lazy {
        buildEqModel(PRIMARY_MODEL, ThinkingLevel.HIGH)
    }

    private val fallbackEqModel by lazy {
        buildEqModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private val primaryRemixModel by lazy {
        buildRemixModel(PRIMARY_MODEL, ThinkingLevel.HIGH)
    }

    private val fallbackRemixModel by lazy {
        buildRemixModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun streamJsonWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String,
        onStatusUpdate: (String) -> Unit
    ): String {
        try {
            onStatusUpdate("Deep Acoustic Thinking (Gemini High Thinking)...")
            return withTimeout(PRIMARY_TIMEOUT_MS) {
                val sb = StringBuilder()
                primary.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        sb.append(delta)
                        onStatusUpdate("Sculpting acoustic curve...")
                    }
                }
                sb.toString()
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model transient failure; failing over to $FALLBACK_MODEL", e)
        }

        onStatusUpdate("Switching to fast studio model...")
        return withTimeout(FALLBACK_TIMEOUT_MS) {
            val sb = StringBuilder()
            fallback.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                }
            }
            sb.toString()
        }
    }

    suspend fun designAiEqualizer(
        track: AudioTrackItem?,
        currentEq: EqualizerState,
        userRequest: String,
        onStatusUpdate: (String) -> Unit
    ): AiEqRecommendation {
        val prompt = buildString {
            appendLine("Track Title: ${track?.title ?: "Unknown Track"}")
            appendLine("Artist: ${track?.artist ?: "Unknown"}")
            appendLine("Genre: ${track?.genre ?: "Electronic / Modern"} | BPM: ${track?.bpm ?: 110} | Key: ${track?.musicalKey ?: "Unknown"}")
            appendLine("Current 10-band EQ (dB): ${currentEq.bandsDb.joinToString(", ") { "%.1f".format(it) }}")
            appendLine("Listener Request: $userRequest")
            appendLine("Design a polished 10-band EQ curve (exactly 10 values for 31Hz, 62Hz, 125Hz, 250Hz, 500Hz, 1kHz, 2kHz, 4kHz, 8kHz, 16kHz), bassBoost (0..1), stereoWidth (0.7..1.6), preampDb (-4..4), rationale, and listeningTip.")
        }

        val jsonString = streamJsonWithFallback(
            primary = primaryEqModel,
            fallback = fallbackEqModel,
            prompt = prompt,
            onStatusUpdate = onStatusUpdate
        )

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI Equalizer returned an empty response.")
        }

        val json = JSONObject(jsonString)
        val rawBands = json.getJSONArray("bandsDb")
        val bands = List(10) { idx ->
            if (idx < rawBands.length()) {
                rawBands.optDouble(idx, 0.0).toFloat().coerceIn(-12f, 12f)
            } else {
                0f
            }
        }
        return AiEqRecommendation(
            presetName = json.optString("presetName", "AI Studio Master").ifBlank { "AI Studio Master" },
            bandsDb = bands,
            bassBoost = json.optDouble("bassBoost", 0.3).toFloat().coerceIn(0f, 1f),
            stereoWidth = json.optDouble("stereoWidth", 1.15).toFloat().coerceIn(0.6f, 1.7f),
            preampDb = json.optDouble("preampDb", 0.0).toFloat().coerceIn(-6f, 6f),
            rationale = json.optString("rationale", "Balanced harmonic curve tuned for clarity and headroom."),
            listeningTip = json.optString("listeningTip", "Toggle A/B compare to hear transient and sub-bass refinement.")
        )
    }

    suspend fun designAiRemix(
        track: AudioTrackItem?,
        currentRemix: RemixDspState,
        userPrompt: String,
        onStatusUpdate: (String) -> Unit
    ): AiRemixBlueprint {
        val bpm = track?.bpm ?: 110
        val quarterNoteMs = (60_000.0 / bpm.coerceIn(60, 180)).toInt()
        val prompt = buildString {
            appendLine("Source Track: ${track?.title ?: "Audio Track"} by ${track?.artist ?: "Artist"}")
            appendLine("Genre: ${track?.genre ?: "Electronic"} | BPM: $bpm (1/4 note = ${quarterNoteMs}ms) | Key: ${track?.musicalKey ?: "Unknown"}")
            appendLine("Current Remix State: ${currentRemix.remixTitle}, reverb=${"%.2f".format(currentRemix.reverbMix)}, speed=${"%.2f".format(currentRemix.speedRatio)}")
            appendLine("Remix Directive: $userPrompt")
            appendLine("Compute a cohesive, unmistakable real-time DSP remix recipe with reverb, speed, pitch, tempo-synced echoDelayMs, 8D spatial orbit, analog warmth, lowPassCutoffHz, bassBoost, and 10-band EQ curve.")
        }

        val jsonString = streamJsonWithFallback(
            primary = primaryRemixModel,
            fallback = fallbackRemixModel,
            prompt = prompt,
            onStatusUpdate = onStatusUpdate
        )

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI Remix Producer returned an empty response.")
        }

        val json = JSONObject(jsonString)
        val rawBands = json.getJSONArray("eqBandsDb")
        val eqBands = List(10) { idx ->
            if (idx < rawBands.length()) {
                rawBands.optDouble(idx, 0.0).toFloat().coerceIn(-12f, 12f)
            } else {
                0f
            }
        }
        return AiRemixBlueprint(
            remixTitle = json.optString("remixTitle", "AI Liquid Remix").ifBlank { "AI Liquid Remix" },
            vibeSummary = json.optString("vibeSummary", "Custom spatial remix engineered by Gemini."),
            productionNotes = json.optString("productionNotes", "Custom reverb, pitch, and tonal balance applied live."),
            speedRatio = json.optDouble("speedRatio", 1.0).toFloat().coerceIn(0.65f, 1.40f),
            pitchSemitones = json.optDouble("pitchSemitones", 0.0).toFloat().coerceIn(-6f, 6f),
            reverbMix = json.optDouble("reverbMix", 0.45).toFloat().coerceIn(0f, 0.90f),
            reverbRoomSize = json.optDouble("reverbRoomSize", 0.78).toFloat().coerceIn(0.15f, 0.98f),
            reverbDamping = json.optDouble("reverbDamping", 0.35).toFloat().coerceIn(0.05f, 0.95f),
            echoMix = json.optDouble("echoMix", 0.18).toFloat().coerceIn(0f, 0.70f),
            echoDelayMs = json.optDouble("echoDelayMs", quarterNoteMs.toDouble()).toFloat().coerceIn(80f, 650f),
            echoFeedback = json.optDouble("echoFeedback", 0.35).toFloat().coerceIn(0f, 0.75f),
            spatial8dDepth = json.optDouble("spatial8dDepth", 0.0).toFloat().coerceIn(0f, 1f),
            spatial8dSpeedHz = json.optDouble("spatial8dSpeedHz", 0.18).toFloat().coerceIn(0.05f, 0.60f),
            warmthDrive = json.optDouble("warmthDrive", 0.15).toFloat().coerceIn(0f, 1f),
            lowPassCutoffHz = json.optDouble("lowPassCutoffHz", 19000.0).toFloat().coerceIn(1800f, 20000f),
            bassBoost = json.optDouble("bassBoost", 0.35).toFloat().coerceIn(0f, 1f),
            eqBandsDb = eqBands
        )
    }
}
