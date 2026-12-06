package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AudioAiRepository
import com.example.audio.AiEqRecommendation
import com.example.audio.AiRemixBlueprint
import com.example.audio.AudioDecoder
import com.example.audio.AudioTrackItem
import com.example.audio.AuralisAudioEngine
import com.example.audio.AuralisTab
import com.example.audio.EqualizerState
import com.example.audio.PlaybackSnapshot
import com.example.audio.RemixDspState
import com.example.audio.SavedCustomPreset
import com.example.audio.StudioTrackSynthesizer
import com.example.audio.WidgetVisualStyle
import com.example.data.AuralisPreferences
import com.example.data.WidgetCustomizationState
import com.example.widget.AuralisGlassWidgetProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "AuralisViewModel"

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data class Thinking(val statusText: String) : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

class AuralisViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val engine = AuralisAudioEngine.getInstance(appContext)
    private val aiRepo = AudioAiRepository()
    private val preferences = AuralisPreferences(appContext)

    val tracks: StateFlow<List<AudioTrackItem>> = engine.tracks
    val currentTrack: StateFlow<AudioTrackItem?> = engine.currentTrack
    val playback: StateFlow<PlaybackSnapshot> = engine.playback
    val eqState: StateFlow<EqualizerState> = engine.eqState
    val remixState: StateFlow<RemixDspState> = engine.remixState

    val widgetCustomization: StateFlow<WidgetCustomizationState> =
        preferences.widgetCustomization.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = WidgetCustomizationState()
        )

    val savedPresets: StateFlow<List<SavedCustomPreset>> =
        preferences.savedPresets.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _selectedTab = MutableStateFlow(AuralisTab.PLAYER)
    val selectedTab: StateFlow<AuralisTab> = _selectedTab.asStateFlow()

    private val _aiEqState = MutableStateFlow<AiTaskState<AiEqRecommendation>>(AiTaskState.Idle)
    val aiEqState: StateFlow<AiTaskState<AiEqRecommendation>> = _aiEqState.asStateFlow()

    private val _aiRemixState = MutableStateFlow<AiTaskState<AiRemixBlueprint>>(AiTaskState.Idle)
    val aiRemixState: StateFlow<AiTaskState<AiRemixBlueprint>> = _aiRemixState.asStateFlow()

    private val _isBouncingRemix = MutableStateFlow(false)
    val isBouncingRemix: StateFlow<Boolean> = _isBouncingRemix.asStateFlow()

    private val _toastBanner = MutableStateFlow<String?>(null)
    val toastBanner: StateFlow<String?> = _toastBanner.asStateFlow()

    private val _isLibraryReady = MutableStateFlow(false)
    val isLibraryReady: StateFlow<Boolean> = _isLibraryReady.asStateFlow()

    init {
        engine.setWidgetSyncCallback {
            AuralisGlassWidgetProvider.syncAllWidgets(appContext)
        }
        viewModelScope.launch {
            val demoTracks = withContext(Dispatchers.IO) {
                StudioTrackSynthesizer.ensureDemoTracks(appContext)
            }
            if (engine.tracks.value.isEmpty()) {
                engine.setLibraryTracks(demoTracks, autoSelectFirst = true)
            }
            _isLibraryReady.value = true
            AuralisGlassWidgetProvider.syncAllWidgets(appContext)
        }
    }

    fun selectTab(tab: AuralisTab) {
        _selectedTab.value = tab
    }

    fun clearBanner() {
        _toastBanner.value = null
    }

    // --- Transport & Library ---

    fun togglePlayPause() = engine.togglePlayPause()
    fun nextTrack() = engine.nextTrack()
    fun previousTrack() = engine.previousTrack()
    fun seekTo(fraction: Float) = engine.seekToFraction(fraction)
    fun toggleRepeat() = engine.toggleRepeat()
    fun toggleShuffle() = engine.toggleShuffle()

    fun selectTrack(track: AudioTrackItem) {
        viewModelScope.launch {
            engine.loadTrack(track, autoPlay = true)
        }
    }

    fun importAudioUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val imported = withContext(Dispatchers.IO) {
                AudioDecoder.extractTrackMetadata(appContext, uri)
            }
            engine.addTrack(imported, playImmediately = true)
            _toastBanner.value = "Loaded \"${imported.title}\" into Auralis DSP Engine"
        }
    }

    // --- Manual 10-Band Equalizer Controls ---

    fun toggleEqEnabled(enabled: Boolean) {
        engine.updateEqualizer(eqState.value.copy(enabled = enabled))
    }

    fun updateEqBand(index: Int, gainDb: Float) {
        val current = eqState.value
        val updatedBands = current.bandsDb.toMutableList()
        if (index in updatedBands.indices) {
            updatedBands[index] = gainDb.coerceIn(-12f, 12f)
            engine.updateEqualizer(
                current.copy(
                    enabled = true,
                    presetName = "Custom Sculpt",
                    bandsDb = updatedBands
                )
            )
        }
    }

    fun updateBassBoost(value: Float) {
        engine.updateEqualizer(eqState.value.copy(enabled = true, bassBoost = value.coerceIn(0f, 1f)))
    }

    fun updateStereoWidth(value: Float) {
        engine.updateEqualizer(eqState.value.copy(enabled = true, stereoWidth = value.coerceIn(0.6f, 1.7f)))
    }

    fun updatePreamp(value: Float) {
        engine.updateEqualizer(eqState.value.copy(enabled = true, preampDb = value.coerceIn(-6f, 6f)))
    }

    fun applyBuiltInEqPreset(name: String, bands: List<Float>, bass: Float, width: Float) {
        engine.updateEqualizer(
            EqualizerState(
                enabled = true,
                presetName = name,
                bandsDb = bands,
                bassBoost = bass,
                stereoWidth = width,
                preampDb = 0f,
                aiRationale = ""
            )
        )
    }

    // --- AI Equalizer Architect (Gemini 4 Carbon · High Thinking) ---

    fun generateAiEqualizer(userPrompt: String) {
        if (userPrompt.isBlank()) return
        viewModelScope.launch {
            _aiEqState.value = AiTaskState.Thinking("Deep Acoustic Thinking (Gemini High Thinking)...")
            try {
                val recommendation = aiRepo.designAiEqualizer(
                    track = currentTrack.value,
                    currentEq = eqState.value,
                    userRequest = userPrompt.trim(),
                    onStatusUpdate = { status ->
                        _aiEqState.value = AiTaskState.Thinking(status)
                    }
                )
                engine.updateEqualizer(
                    EqualizerState(
                        enabled = true,
                        presetName = recommendation.presetName,
                        bandsDb = recommendation.bandsDb,
                        bassBoost = recommendation.bassBoost,
                        stereoWidth = recommendation.stereoWidth,
                        preampDb = recommendation.preampDb,
                        aiRationale = recommendation.rationale
                    )
                )
                _aiEqState.value = AiTaskState.Success(recommendation)
                _toastBanner.value = "Applied AI EQ: ${recommendation.presetName}"
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI Equalizer timed out", e)
                _aiEqState.value = AiTaskState.Error("AI Acoustic Engineer timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Equalizer failed", e)
                _aiEqState.value = AiTaskState.Error(e.localizedMessage ?: "Failed to synthesize AI EQ curve.")
            }
        }
    }

    fun saveCurrentEqPreset() {
        val eq = eqState.value
        viewModelScope.launch {
            preferences.addCustomPreset(
                SavedCustomPreset(
                    id = "eq_${System.currentTimeMillis()}",
                    name = eq.presetName,
                    isRemix = false,
                    eqState = eq
                )
            )
            _toastBanner.value = "Saved EQ preset \"${eq.presetName}\""
        }
    }

    // --- Manual Reverb & Remix Studio Controls ---

    fun updateRemix(transform: (RemixDspState) -> RemixDspState) {
        engine.updateRemix(transform(remixState.value))
    }

    fun toggleDryWetCompare() {
        val cur = remixState.value
        engine.updateRemix(cur.copy(bypassDryCompare = !cur.bypassDryCompare))
    }

    fun resetRemixToOriginal() {
        engine.updateRemix(RemixDspState())
        _toastBanner.value = "Reset Remix DSP rack to Original Master"
    }

    fun applyQuickRemixTemplate(
        title: String,
        summary: String,
        speed: Float,
        pitch: Float,
        reverbMix: Float,
        roomSize: Float,
        damping: Float,
        echoMix: Float,
        echoDelayMs: Float,
        spatial8d: Float,
        warmth: Float,
        lowPassHz: Float
    ) {
        engine.updateRemix(
            RemixDspState(
                enabled = true,
                bypassDryCompare = false,
                remixTitle = title,
                vibeSummary = summary,
                productionNotes = "Studio template loaded live — adjust knobs or ask Gemini AI to evolve it further.",
                speedRatio = speed,
                pitchSemitones = pitch,
                reverbMix = reverbMix,
                reverbRoomSize = roomSize,
                reverbDamping = damping,
                echoMix = echoMix,
                echoDelayMs = echoDelayMs,
                echoFeedback = 0.40f,
                spatial8dDepth = spatial8d,
                spatial8dSpeedHz = 0.20f,
                warmthDrive = warmth,
                lowPassCutoffHz = lowPassHz
            )
        )
    }

    // --- AI Reverb & Remix Producer (Gemini 4 Carbon · High Thinking) ---

    fun generateAiRemix(userPrompt: String) {
        if (userPrompt.isBlank()) return
        viewModelScope.launch {
            _aiRemixState.value = AiTaskState.Thinking("Deep Acoustic Thinking (Gemini High Thinking)...")
            try {
                val blueprint = aiRepo.designAiRemix(
                    track = currentTrack.value,
                    currentRemix = remixState.value,
                    userPrompt = userPrompt.trim(),
                    onStatusUpdate = { status ->
                        _aiRemixState.value = AiTaskState.Thinking(status)
                    }
                )
                engine.updateEqualizer(
                    eqState.value.copy(
                        enabled = true,
                        presetName = blueprint.remixTitle,
                        bandsDb = blueprint.eqBandsDb,
                        bassBoost = blueprint.bassBoost,
                        aiRationale = blueprint.productionNotes
                    )
                )
                engine.updateRemix(
                    RemixDspState(
                        enabled = true,
                        bypassDryCompare = false,
                        remixTitle = blueprint.remixTitle,
                        vibeSummary = blueprint.vibeSummary,
                        productionNotes = blueprint.productionNotes,
                        speedRatio = blueprint.speedRatio,
                        pitchSemitones = blueprint.pitchSemitones,
                        reverbMix = blueprint.reverbMix,
                        reverbRoomSize = blueprint.reverbRoomSize,
                        reverbDamping = blueprint.reverbDamping,
                        echoMix = blueprint.echoMix,
                        echoDelayMs = blueprint.echoDelayMs,
                        echoFeedback = blueprint.echoFeedback,
                        spatial8dDepth = blueprint.spatial8dDepth,
                        spatial8dSpeedHz = blueprint.spatial8dSpeedHz,
                        warmthDrive = blueprint.warmthDrive,
                        lowPassCutoffHz = blueprint.lowPassCutoffHz
                    )
                )
                if (!playback.value.isPlaying) {
                    engine.play()
                }
                _aiRemixState.value = AiTaskState.Success(blueprint)
                _toastBanner.value = "AI Remix Live: ${blueprint.remixTitle}"
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI Remix timed out", e)
                _aiRemixState.value = AiTaskState.Error("AI Remix Producer timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Remix failed", e)
                _aiRemixState.value = AiTaskState.Error(e.localizedMessage ?: "Failed to generate AI Remix.")
            }
        }
    }

    fun saveCurrentRemixPreset() {
        val rmx = remixState.value
        val eq = eqState.value
        viewModelScope.launch {
            preferences.addCustomPreset(
                SavedCustomPreset(
                    id = "rmx_${System.currentTimeMillis()}",
                    name = rmx.remixTitle,
                    isRemix = true,
                    eqState = eq,
                    remixState = rmx
                )
            )
            _toastBanner.value = "Saved remix preset \"${rmx.remixTitle}\""
        }
    }

    fun applySavedPreset(preset: SavedCustomPreset) {
        preset.eqState?.let { engine.updateEqualizer(it) }
        preset.remixState?.let { engine.updateRemix(it) }
        _toastBanner.value = "Loaded \"${preset.name}\""
    }

    fun bounceAndSaveRemixTrack() {
        if (_isBouncingRemix.value) return
        viewModelScope.launch {
            _isBouncingRemix.value = true
            val result = engine.renderCurrentRemixToWav()
            _isBouncingRemix.value = false
            result.onSuccess { remixedTrack ->
                // Reset live DSP so playing the bounced WAV doesn't double-apply reverb/pitch
                engine.updateRemix(RemixDspState())
                engine.addTrack(remixedTrack, playImmediately = true)
                _toastBanner.value = "Bounced & added \"${remixedTrack.title}\" to Library!"
            }.onFailure { err ->
                _toastBanner.value = "Remix export failed: ${err.localizedMessage ?: "Unknown error"}"
            }
        }
    }

    // --- Liquid Glass Widget Customization ---

    fun updateWidgetStyle(style: WidgetVisualStyle) {
        viewModelScope.launch {
            preferences.saveWidgetCustomization(widgetCustomization.value.copy(selectedStyle = style))
            AuralisGlassWidgetProvider.syncAllWidgets(appContext)
        }
    }

    fun updateWidgetFrost(frost: Float) {
        viewModelScope.launch {
            preferences.saveWidgetCustomization(
                widgetCustomization.value.copy(glassFrostIntensity = frost.coerceIn(0.2f, 1f))
            )
        }
    }

    fun updateWidgetGlow(glow: Float) {
        viewModelScope.launch {
            preferences.saveWidgetCustomization(
                widgetCustomization.value.copy(specularGlow = glow.coerceIn(0.2f, 1f))
            )
        }
    }
}
