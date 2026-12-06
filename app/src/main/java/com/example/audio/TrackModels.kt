package com.example.audio

import androidx.annotation.DrawableRes
import com.example.R

enum class AuralisTab(val label: String) {
    PLAYER("Player"),
    EQUALIZER("AI EQ"),
    REMIX("AI Remix"),
    WIDGETS("Widgets")
}

enum class WidgetVisualStyle(val title: String, val subtitle: String) {
    PRISM_DECK("Prism Glass Deck", "Wide frosted transport bar with live FX badges"),
    LIQUID_ORB("Liquid Orb Capsule", "Compact refractive glass player with aura ring"),
    STUDIO_FX("Studio FX Console", "Transport + one-tap Reverb, 8D & AI EQ triggers")
}

data class AudioTrackItem(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val bpm: Int,
    val musicalKey: String,
    val durationMs: Long,
    @DrawableRes val coverResId: Int = R.drawable.img_cover_midnight_1796547672439,
    val accentHex: Long = 0xFF4CEBFF,
    val secondaryHex: Long = 0xFF8C5EFF,
    val filePath: String? = null,
    val contentUri: String? = null,
    val isSynthesizedDemo: Boolean = false,
    val isRenderedRemix: Boolean = false,
    val remixTag: String? = null
)

data class EqualizerState(
    val enabled: Boolean = true,
    val presetName: String = "Crystal Reference",
    val bandsDb: List<Float> = listOf(1.5f, 1.0f, 0.5f, 0.0f, 0.0f, 0.5f, 1.0f, 1.5f, 2.0f, 1.5f),
    val bassBoost: Float = 0.25f,      // 0..1
    val stereoWidth: Float = 1.15f,    // 0.5..1.8
    val preampDb: Float = 0.0f,        // -6..+6 dB
    val aiRationale: String = ""
) {
    companion object {
        val BAND_FREQUENCIES_HZ = floatArrayOf(
            31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f
        )
        val BAND_LABELS = listOf(
            "31", "62", "125", "250", "500", "1K", "2K", "4K", "8K", "16K"
        )
    }
}

data class RemixDspState(
    val enabled: Boolean = true,
    val bypassDryCompare: Boolean = false,
    val remixTitle: String = "Original Master",
    val vibeSummary: String = "Clean transparent playback path",
    val productionNotes: String = "",
    val speedRatio: Float = 1.0f,          // 0.65..1.40
    val pitchSemitones: Float = 0.0f,      // -6.0..+6.0
    val reverbMix: Float = 0.0f,           // 0.0..0.90
    val reverbRoomSize: Float = 0.62f,     // 0.15..0.98
    val reverbDamping: Float = 0.35f,      // 0.05..0.95
    val echoMix: Float = 0.0f,             // 0.0..0.70
    val echoDelayMs: Float = 260f,         // 80..650 ms
    val echoFeedback: Float = 0.35f,       // 0.0..0.75
    val spatial8dDepth: Float = 0.0f,      // 0.0..1.0
    val spatial8dSpeedHz: Float = 0.18f,   // 0.05..0.60
    val warmthDrive: Float = 0.0f,         // 0.0..1.0
    val lowPassCutoffHz: Float = 20000f    // 1800..20000 Hz
) {
    val hasActiveFx: Boolean
        get() = enabled && !bypassDryCompare && (
            reverbMix > 0.02f ||
                echoMix > 0.02f ||
                spatial8dDepth > 0.02f ||
                warmthDrive > 0.02f ||
                lowPassCutoffHz < 18500f ||
                kotlin.math.abs(speedRatio - 1.0f) > 0.01f ||
                kotlin.math.abs(pitchSemitones) > 0.1f
            )
}

data class AiEqRecommendation(
    val presetName: String,
    val bandsDb: List<Float>,
    val bassBoost: Float,
    val stereoWidth: Float,
    val preampDb: Float,
    val rationale: String,
    val listeningTip: String
)

data class AiRemixBlueprint(
    val remixTitle: String,
    val vibeSummary: String,
    val productionNotes: String,
    val speedRatio: Float,
    val pitchSemitones: Float,
    val reverbMix: Float,
    val reverbRoomSize: Float,
    val reverbDamping: Float,
    val echoMix: Float,
    val echoDelayMs: Float,
    val echoFeedback: Float,
    val spatial8dDepth: Float,
    val spatial8dSpeedHz: Float,
    val warmthDrive: Float,
    val lowPassCutoffHz: Float,
    val bassBoost: Float,
    val eqBandsDb: List<Float>
)

data class SavedCustomPreset(
    val id: String,
    val name: String,
    val isRemix: Boolean,
    val eqState: EqualizerState? = null,
    val remixState: RemixDspState? = null
)
