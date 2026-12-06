package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

private const val TAG = "AuralisAudioEngine"

data class PlaybackSnapshot(
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 24_000L,
    val repeatOne: Boolean = true,
    val shuffleEnabled: Boolean = false,
    val spectrum: List<Float> = List(24) { 0.08f },
    val bassEnergy: Float = 0.0f
)

/**
 * Singleton real-time AudioTrack streaming playback engine so both the Compose UI and the
 * Android Home Screen Liquid Glass Widget can control playback seamlessly.
 */
class AuralisAudioEngine private constructor(private val appContext: Context) {

    private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val dspProcessor = DspAudioProcessor(StudioTrackSynthesizer.SAMPLE_RATE)

    private val _playback = MutableStateFlow(PlaybackSnapshot())
    val playback: StateFlow<PlaybackSnapshot> = _playback.asStateFlow()

    private val _currentTrack = MutableStateFlow<AudioTrackItem?>(null)
    val currentTrack: StateFlow<AudioTrackItem?> = _currentTrack.asStateFlow()

    private val _tracks = MutableStateFlow<List<AudioTrackItem>>(emptyList())
    val tracks: StateFlow<List<AudioTrackItem>> = _tracks.asStateFlow()

    private val _eqState = MutableStateFlow(EqualizerState())
    val eqState: StateFlow<EqualizerState> = _eqState.asStateFlow()

    private val _remixState = MutableStateFlow(RemixDspState())
    val remixState: StateFlow<RemixDspState> = _remixState.asStateFlow()

    private val activeBufferRef = AtomicReference<DecodedAudioBuffer?>(null)
    private val playFlag = AtomicBoolean(false)

    @Volatile
    private var currentFramePos: Double = 0.0

    @Volatile
    private var seekRequestFrame: Double = -1.0

    private var streamJob: Job? = null
    private var onWidgetSync: (() -> Unit)? = null

    fun setWidgetSyncCallback(callback: () -> Unit) {
        onWidgetSync = callback
    }

    fun setLibraryTracks(list: List<AudioTrackItem>, autoSelectFirst: Boolean = true) {
        _tracks.value = list
        if (autoSelectFirst && _currentTrack.value == null && list.isNotEmpty()) {
            engineScope.launch {
                loadTrack(list.first(), autoPlay = false)
            }
        }
    }

    fun addTrack(track: AudioTrackItem, playImmediately: Boolean = true) {
        val updated = listOf(track) + _tracks.value.filterNot { it.id == track.id }
        _tracks.value = updated
        engineScope.launch {
            loadTrack(track, autoPlay = playImmediately)
        }
    }

    suspend fun loadTrack(track: AudioTrackItem, autoPlay: Boolean) {
        val wasPlaying = playFlag.get()
        stopAudioLoop()
        _currentTrack.value = track
        currentFramePos = 0.0
        dspProcessor.resetTails()

        val decoded = withContext(Dispatchers.IO) {
            AudioDecoder.decodeTrackToStereoPcm(appContext, track)
        }
        activeBufferRef.set(decoded)
        val duration = decoded?.durationMs ?: track.durationMs
        _playback.value = _playback.value.copy(
            isPlaying = false,
            positionMs = 0L,
            durationMs = duration,
            spectrum = List(24) { 0.06f },
            bassEnergy = 0f
        )
        onWidgetSync?.invoke()

        if (autoPlay || wasPlaying) {
            play()
        }
    }

    fun play() {
        val buffer = activeBufferRef.get()
        if (buffer == null) {
            val first = _currentTrack.value ?: _tracks.value.firstOrNull() ?: return
            engineScope.launch { loadTrack(first, autoPlay = true) }
            return
        }
        if (playFlag.compareAndSet(false, true)) {
            _playback.value = _playback.value.copy(isPlaying = true)
            startAudioLoop(buffer)
            onWidgetSync?.invoke()
        }
    }

    fun pause() {
        if (playFlag.compareAndSet(true, false)) {
            stopAudioLoop()
            _playback.value = _playback.value.copy(
                isPlaying = false,
                spectrum = List(24) { 0.06f },
                bassEnergy = 0f
            )
            onWidgetSync?.invoke()
        }
    }

    fun togglePlayPause() {
        if (playFlag.get()) pause() else play()
    }

    fun seekToFraction(fraction: Float) {
        val buffer = activeBufferRef.get() ?: return
        val targetFrame = (fraction.coerceIn(0f, 1f) * (buffer.frameCount - 1)).toDouble()
        seekRequestFrame = targetFrame
        currentFramePos = targetFrame
        val posMs = ((targetFrame / buffer.sampleRate) * 1000.0).toLong()
        _playback.value = _playback.value.copy(positionMs = posMs)
    }

    fun nextTrack() {
        val list = _tracks.value
        if (list.isEmpty()) return
        val currentIdx = list.indexOfFirst { it.id == _currentTrack.value?.id }
        val nextIdx = if (_playback.value.shuffleEnabled && list.size > 1) {
            list.indices.filter { it != currentIdx }.random()
        } else {
            (currentIdx + 1) % list.size
        }
        engineScope.launch {
            loadTrack(list[nextIdx], autoPlay = true)
        }
    }

    fun previousTrack() {
        val list = _tracks.value
        if (list.isEmpty()) return
        if (_playback.value.positionMs > 3000L) {
            seekToFraction(0f)
            return
        }
        val currentIdx = list.indexOfFirst { it.id == _currentTrack.value?.id }.coerceAtLeast(0)
        val prevIdx = if (currentIdx - 1 < 0) list.lastIndex else currentIdx - 1
        engineScope.launch {
            loadTrack(list[prevIdx], autoPlay = true)
        }
    }

    fun toggleRepeat() {
        _playback.value = _playback.value.copy(repeatOne = !_playback.value.repeatOne)
    }

    fun toggleShuffle() {
        _playback.value = _playback.value.copy(shuffleEnabled = !_playback.value.shuffleEnabled)
    }

    fun updateEqualizer(newEq: EqualizerState) {
        _eqState.value = newEq
        dspProcessor.updateParameters(newEq, _remixState.value)
        onWidgetSync?.invoke()
    }

    fun updateRemix(newRemix: RemixDspState) {
        _remixState.value = newRemix
        dspProcessor.updateParameters(_eqState.value, newRemix)
        onWidgetSync?.invoke()
    }

    fun toggleQuickReverbFromWidget() {
        val cur = _remixState.value
        val updated = if (cur.reverbMix > 0.08f && !cur.bypassDryCompare) {
            cur.copy(reverbMix = 0f, speedRatio = 1.0f, pitchSemitones = 0f, remixTitle = "Original Master")
        } else {
            cur.copy(
                enabled = true,
                bypassDryCompare = false,
                reverbMix = 0.56f,
                reverbRoomSize = 0.86f,
                reverbDamping = 0.32f,
                speedRatio = 0.86f,
                pitchSemitones = -1.2f,
                remixTitle = "Liquid Cathedral Reverb"
            )
        }
        updateRemix(updated)
    }

    /**
     * Offline studio bounce: renders the currently loaded track through the full EQ + Reverb +
     * Pitch/Speed + Echo + 8D DSP chain and saves a real playable WAV file to filesDir/remixes/.
     */
    suspend fun renderCurrentRemixToWav(): Result<AudioTrackItem> = withContext(Dispatchers.IO) {
        try {
            val track = _currentTrack.value ?: return@withContext Result.failure(
                IllegalStateException("No track loaded")
            )
            val buffer = activeBufferRef.get() ?: AudioDecoder.decodeTrackToStereoPcm(appContext, track)
                ?: return@withContext Result.failure(IllegalStateException("Unable to decode track"))

            val eq = _eqState.value
            val rmx = _remixState.value.copy(enabled = true, bypassDryCompare = false)

            val offlineDsp = DspAudioProcessor(buffer.sampleRate)
            offlineDsp.updateParameters(eq, rmx)

            val step = offlineDsp.effectiveResampleStep()
            val tailFrames = if (rmx.reverbMix > 0.05f || rmx.echoMix > 0.05f) buffer.sampleRate * 2 else 0
            val outFrames = ((buffer.frameCount / step).toInt() + tailFrames)
                .coerceIn(buffer.sampleRate, buffer.sampleRate * 180)
            val renderedPcm = ShortArray(outFrames * 2)

            val blockSize = 1024
            val tempBlock = ShortArray(blockSize * 2)
            var srcPos = 0.0
            var writtenFrames = 0
            while (writtenFrames < outFrames) {
                val count = minOf(blockSize, outFrames - writtenFrames)
                srcPos = offlineDsp.processBlock(
                    sourceStereoPcm = buffer.stereoPcm,
                    startFramePos = srcPos,
                    outInterleaved = tempBlock,
                    framesToRender = count,
                    loopAtEnd = false,
                    spectrumOut = null
                )
                System.arraycopy(tempBlock, 0, renderedPcm, writtenFrames * 2, count * 2)
                writtenFrames += count
            }

            val remixDir = File(appContext.filesDir, "remixes").apply { mkdirs() }
            val safeSlug = rmx.remixTitle.lowercase().replace(Regex("[^a-z0-9]+"), "_").take(28)
            val outFile = File(remixDir, "${safeSlug}_${System.currentTimeMillis()}.wav")
            StudioTrackSynthesizer.writeStereoWav(outFile, renderedPcm, buffer.sampleRate)

            val label = rmx.remixTitle.ifBlank { "AI Studio Remix" }
            val remixedItem = track.copy(
                id = "remix_${System.currentTimeMillis()}",
                title = "${track.title} ($label)",
                artist = "${track.artist} · Auralis AI",
                album = "AI Remixed Masters",
                durationMs = (outFrames * 1000L) / buffer.sampleRate,
                filePath = outFile.absolutePath,
                contentUri = null,
                isSynthesizedDemo = false,
                isRenderedRemix = true,
                remixTag = label
            )
            Result.success(remixedItem)
        } catch (e: Exception) {
            Log.e(TAG, "Failed bouncing remix WAV", e)
            Result.failure(e)
        }
    }

    private fun startAudioLoop(buffer: DecodedAudioBuffer) {
        streamJob?.cancel()
        streamJob = engineScope.launch(Dispatchers.IO) {
            val sr = buffer.sampleRate.coerceIn(16000, 96000)
            val minBufBytes = AudioTrack.getMinBufferSize(
                sr,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(8192)

            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBufBytes * 2)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (e: Exception) {
                Log.e(TAG, "Failed creating AudioTrack", e)
                playFlag.set(false)
                _playback.value = _playback.value.copy(isPlaying = false)
                return@launch
            }

            dspProcessor.updateParameters(_eqState.value, _remixState.value)

            val framesPerBlock = 1024
            val pcmBlock = ShortArray(framesPerBlock * 2)
            val spectrumBuf = FloatArray(24)
            var uiTickCounter = 0

            try {
                track.play()
                while (isActive && playFlag.get()) {
                    val reqSeek = seekRequestFrame
                    if (reqSeek >= 0.0) {
                        currentFramePos = reqSeek
                        seekRequestFrame = -1.0
                        dspProcessor.resetTails()
                    }

                    val loop = _playback.value.repeatOne
                    val nextPos = dspProcessor.processBlock(
                        sourceStereoPcm = buffer.stereoPcm,
                        startFramePos = currentFramePos,
                        outInterleaved = pcmBlock,
                        framesToRender = framesPerBlock,
                        loopAtEnd = loop,
                        spectrumOut = spectrumBuf
                    )
                    currentFramePos = nextPos

                    track.write(pcmBlock, 0, pcmBlock.size, AudioTrack.WRITE_BLOCKING)

                    uiTickCounter++
                    if (uiTickCounter % 2 == 0) {
                        val posMs = ((currentFramePos / sr) * 1000.0).toLong()
                            .coerceIn(0L, buffer.durationMs)
                        val bass = ((spectrumBuf[0] + spectrumBuf[1] + spectrumBuf[2] + spectrumBuf[3]) / 4f)
                            .coerceIn(0f, 1f)
                        _playback.value = _playback.value.copy(
                            isPlaying = true,
                            positionMs = posMs,
                            durationMs = buffer.durationMs,
                            spectrum = spectrumBuf.toList(),
                            bassEnergy = bass
                        )
                    }

                    if (!loop && currentFramePos >= buffer.frameCount - 2) {
                        nextTrack()
                        break
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Audio streaming loop error", e)
            } finally {
                runCatching { track.pause() }
                runCatching { track.flush() }
                runCatching { track.release() }
            }
        }
    }

    private fun stopAudioLoop() {
        playFlag.set(false)
        streamJob?.cancel()
        streamJob = null
    }

    companion object {
        @Volatile
        private var INSTANCE: AuralisAudioEngine? = null

        fun getInstance(context: Context): AuralisAudioEngine {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: AuralisAudioEngine(context.applicationContext).also { INSTANCE = it }
            }
        }
    }
}
