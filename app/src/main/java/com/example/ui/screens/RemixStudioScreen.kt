package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CompareArrows
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.AiRemixBlueprint
import com.example.audio.AudioTrackItem
import com.example.audio.RemixDspState
import com.example.audio.SavedCustomPreset
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidRotaryKnob
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.CrystalWhite
import com.example.ui.theme.MistSilver
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PrismAmber
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.PrismEmerald
import com.example.ui.theme.PrismRose
import com.example.ui.theme.PrismViolet
import com.example.ui.theme.SlateDim
import com.example.viewmodel.AiTaskState

private val AI_REMIX_DIRECTIVES = listOf(
    "Slowed + Cathedral Reverb" to "Transform this song into a dreamy, hypnotic Slowed + Cathedral Reverb 3AM night-drive remix with lush spacious hall tails and velvety warmth.",
    "Tokyo Nightcore Hyper" to "Transform this track into an energetic Tokyo Nightcore club remix: faster tempo, bright harmonic pitch lift, tight shimmer reverb, and punchy highs.",
    "8D Orbital Space" to "Create an immersive 8D Spatial Orbit headphone remix where the sound smoothly revolves around the listener inside a vast glassy chamber.",
    "Rainy Lo-Fi Vinyl" to "Reimagine this song as a nostalgic rainy midnight lo-fi cassette remix with warm analog tape drive, mellow rolled-off highs, and gentle room reverb.",
    "Underwater Dub Echo" to "Engineer a deep hypnotic underwater dub echo remix with rhythmic tempo-synced ping-pong delays, resonant low-pass sweep, and cavernous sub-bass."
)

@Composable
fun RemixStudioScreen(
    currentTrack: AudioTrackItem?,
    remixState: RemixDspState,
    aiRemixState: AiTaskState<AiRemixBlueprint>,
    isBouncing: Boolean,
    savedPresets: List<SavedCustomPreset>,
    onGenerateAiRemix: (String) -> Unit,
    onUpdateRemix: ((RemixDspState) -> RemixDspState) -> Unit,
    onToggleDryWet: () -> Unit,
    onResetRemix: () -> Unit,
    onApplyQuickTemplate: (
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
    ) -> Unit,
    onSaveRemixPreset: () -> Unit,
    onBounceRemixWav: () -> Unit,
    onApplySavedPreset: (SavedCustomPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = Color(currentTrack?.accentHex ?: 0xFF4CEBFF)
    var promptText by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI Remix Studio",
                        style = MaterialTheme.typography.headlineMedium,
                        color = CrystalWhite
                    )
                    Text(
                        text = "${remixState.remixTitle.uppercase()} · ${if (remixState.bypassDryCompare) "DRY A/B" else "WET LIVE"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (remixState.bypassDryCompare) PrismAmber else PrismRose,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    LiquidGlassPill(
                        text = if (remixState.bypassDryCompare) "Dry" else "Wet",
                        selected = !remixState.bypassDryCompare,
                        onClick = onToggleDryWet,
                        accentColor = PrismAmber,
                        modifier = Modifier.testTag("dry_wet_ab_button"),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.CompareArrows,
                                contentDescription = "Toggle Dry Wet Compare",
                                tint = PrismAmber,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                    LiquidGlassPill(
                        text = "Reset",
                        selected = false,
                        onClick = onResetRemix,
                        accentColor = MistSilver,
                        modifier = Modifier.testTag("reset_remix_button"),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = "Reset Remix DSP",
                                tint = MistSilver,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }
        }

        // AI Reverb & Remix Producer Card (Gemini 4 Carbon · High Thinking)
        item {
            LiquidGlassCard(
                cornerRadius = 26.dp,
                accentColor = PrismRose,
                frostIntensity = 0.80f,
                glowIntensity = 0.92f,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Psychology,
                                contentDescription = null,
                                tint = PrismRose,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "AI Reverb & Remix Producer",
                                style = MaterialTheme.typography.titleMedium,
                                color = CrystalWhite
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(PrismRose.copy(alpha = 0.24f))
                                .border(1.dp, PrismRose.copy(alpha = 0.55f), RoundedCornerShape(50))
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "HIGH THINKING",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrystalWhite
                            )
                        }
                    }

                    // One-Tap AI Remix Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AI_REMIX_DIRECTIVES.forEach { (label, directive) ->
                            LiquidGlassPill(
                                text = label,
                                selected = false,
                                onClick = {
                                    promptText = label
                                    onGenerateAiRemix(directive)
                                },
                                accentColor = PrismRose,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = PrismRose,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = promptText,
                        onValueChange = { promptText = it },
                        placeholder = {
                            Text(
                                text = "e.g. Dreamy slowed cathedral reverb with warm echo...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateDim
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PrismRose,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                            focusedTextColor = CrystalWhite,
                            unfocusedTextColor = CrystalWhite,
                            cursorColor = PrismRose,
                            focusedContainerColor = Color.White.copy(alpha = 0.06f),
                            unfocusedContainerColor = Color.White.copy(alpha = 0.04f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_remix_prompt_input")
                    )

                    val isThinking = aiRemixState is AiTaskState.Thinking
                    Button(
                        onClick = {
                            val directive = promptText.ifBlank {
                                "Create a signature Slowed + Cathedral Reverb remix with dreamy stereo tails and silky bass warmth."
                            }
                            onGenerateAiRemix(directive)
                        },
                        enabled = !isThinking,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrismRose,
                            contentColor = ObsidianVoid,
                            disabledContainerColor = PrismRose.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("generate_ai_remix_button")
                    ) {
                        if (isThinking) {
                            CircularProgressIndicator(
                                color = ObsidianVoid,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = (aiRemixState as AiTaskState.Thinking).statusText,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Generate AI Reverb Remix",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    AnimatedVisibility(visible = aiRemixState is AiTaskState.Success || aiRemixState is AiTaskState.Error) {
                        when (aiRemixState) {
                            is AiTaskState.Success -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(PrismRose.copy(alpha = 0.14f))
                                        .border(1.dp, PrismRose.copy(alpha = 0.38f), RoundedCornerShape(16.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "LIVE REMIX · ${aiRemixState.data.remixTitle}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PrismRose
                                    )
                                    Text(
                                        text = aiRemixState.data.vibeSummary,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = CrystalWhite
                                    )
                                    Text(
                                        text = aiRemixState.data.productionNotes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MistSilver
                                    )
                                }
                            }
                            is AiTaskState.Error -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(AlertCoral.copy(alpha = 0.16f))
                                        .border(1.dp, AlertCoral.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = aiRemixState.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = AlertCoral
                                    )
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            }
        }

        // Instant One-Tap DSP Templates (Zero-latency auditioning)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Instant Live DSP Templates",
                    style = MaterialTheme.typography.titleMedium,
                    color = CrystalWhite
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LiquidGlassPill(
                        text = "Slowed + Reverb",
                        selected = remixState.remixTitle == "Slowed + Reverb",
                        onClick = {
                            onApplyQuickTemplate(
                                "Slowed + Reverb", "Dreamy slowed nocturnal reverb",
                                0.85f, -1.5f, 0.58f, 0.88f, 0.30f, 0.14f, 320f, 0f, 0.20f, 14500f
                            )
                        },
                        accentColor = PrismCyan
                    )
                    LiquidGlassPill(
                        text = "Nightcore",
                        selected = remixState.remixTitle == "Nightcore",
                        onClick = {
                            onApplyQuickTemplate(
                                "Nightcore", "High-energy accelerated pitch edit",
                                1.18f, 2.5f, 0.24f, 0.55f, 0.25f, 0.12f, 210f, 0f, 0.08f, 20000f
                            )
                        },
                        accentColor = PrismRose
                    )
                    LiquidGlassPill(
                        text = "8D Spatial Hall",
                        selected = remixState.remixTitle == "8D Spatial Hall",
                        onClick = {
                            onApplyQuickTemplate(
                                "8D Spatial Hall", "360° binaural orbiting glass hall",
                                1.0f, 0f, 0.44f, 0.82f, 0.32f, 0.10f, 260f, 0.92f, 0.10f, 19500f
                            )
                        },
                        accentColor = PrismViolet
                    )
                    LiquidGlassPill(
                        text = "Lo-Fi Rain Tape",
                        selected = remixState.remixTitle == "Lo-Fi Rain Tape",
                        onClick = {
                            onApplyQuickTemplate(
                                "Lo-Fi Rain Tape", "Warm analog cassette mellow filter",
                                0.93f, -0.5f, 0.36f, 0.65f, 0.65f, 0.18f, 340f, 0.20f, 0.68f, 4800f
                            )
                        },
                        accentColor = PrismAmber
                    )
                    savedPresets.filter { it.isRemix }.forEach { preset ->
                        LiquidGlassPill(
                            text = "★ ${preset.name}",
                            selected = remixState.remixTitle == preset.name,
                            onClick = { onApplySavedPreset(preset) },
                            accentColor = PrismEmerald
                        )
                    }
                }
            }
        }

        // Pro Liquid Glass DSP Knob Rack — Row 1: Time, Pitch & Reverb Mix
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentColor = accent,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Reverb, Pitch & Tempo Engine",
                        style = MaterialTheme.typography.titleMedium,
                        color = CrystalWhite
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        LiquidRotaryKnob(
                            label = "Speed",
                            value = remixState.speedRatio,
                            valueRange = 0.65f..1.40f,
                            formattedValue = "%.2fx".format(remixState.speedRatio),
                            accentColor = PrismCyan,
                            onValueChange = { v -> onUpdateRemix { it.copy(enabled = true, speedRatio = v) } },
                            testTagName = "knob_speed"
                        )
                        LiquidRotaryKnob(
                            label = "Pitch",
                            value = remixState.pitchSemitones,
                            valueRange = -6f..6f,
                            formattedValue = "%+.1fst".format(remixState.pitchSemitones),
                            accentColor = PrismRose,
                            onValueChange = { v -> onUpdateRemix { it.copy(enabled = true, pitchSemitones = v) } },
                            testTagName = "knob_pitch"
                        )
                        LiquidRotaryKnob(
                            label = "Reverb Wet",
                            value = remixState.reverbMix,
                            valueRange = 0f..0.90f,
                            formattedValue = "${(remixState.reverbMix * 100).toInt()}%",
                            accentColor = PrismViolet,
                            onValueChange = { v -> onUpdateRemix { it.copy(enabled = true, reverbMix = v) } },
                            testTagName = "knob_reverb_mix"
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        LiquidRotaryKnob(
                            label = "Room Size",
                            value = remixState.reverbRoomSize,
                            valueRange = 0.15f..0.98f,
                            formattedValue = "${(remixState.reverbRoomSize * 100).toInt()}%",
                            accentColor = PrismViolet,
                            onValueChange = { v -> onUpdateRemix { it.copy(enabled = true, reverbRoomSize = v) } },
                            testTagName = "knob_room_size"
                        )
                        LiquidRotaryKnob(
                            label = "Damping",
                            value = remixState.reverbDamping,
                            valueRange = 0.05f..0.95f,
                            formattedValue = "${(remixState.reverbDamping * 100).toInt()}%",
                            accentColor = PrismCyan,
                            onValueChange = { v -> onUpdateRemix { it.copy(enabled = true, reverbDamping = v) } },
                            testTagName = "knob_damping"
                        )
                        LiquidRotaryKnob(
                            label = "8D Orbit",
                            value = remixState.spatial8dDepth,
                            valueRange = 0f..1f,
                            formattedValue = "${(remixState.spatial8dDepth * 100).toInt()}%",
                            accentColor = PrismEmerald,
                            onValueChange = { v -> onUpdateRemix { it.copy(enabled = true, spatial8dDepth = v) } },
                            testTagName = "knob_8d_orbit"
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        LiquidRotaryKnob(
                            label = "Echo Mix",
                            value = remixState.echoMix,
                            valueRange = 0f..0.70f,
                            formattedValue = "${(remixState.echoMix * 100).toInt()}%",
                            accentColor = PrismAmber,
                            onValueChange = { v -> onUpdateRemix { it.copy(enabled = true, echoMix = v) } },
                            testTagName = "knob_echo_mix"
                        )
                        LiquidRotaryKnob(
                            label = "Delay Time",
                            value = remixState.echoDelayMs,
                            valueRange = 80f..650f,
                            formattedValue = "${remixState.echoDelayMs.toInt()}ms",
                            accentColor = PrismAmber,
                            onValueChange = { v -> onUpdateRemix { it.copy(enabled = true, echoDelayMs = v) } },
                            testTagName = "knob_echo_delay"
                        )
                        LiquidRotaryKnob(
                            label = "Tape Warmth",
                            value = remixState.warmthDrive,
                            valueRange = 0f..1f,
                            formattedValue = "${(remixState.warmthDrive * 100).toInt()}%",
                            accentColor = PrismRose,
                            onValueChange = { v -> onUpdateRemix { it.copy(enabled = true, warmthDrive = v) } },
                            testTagName = "knob_warmth"
                        )
                    }

                    // Resonant Low-Pass Cutoff Sweep
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Lo-Fi / Underwater Filter Cutoff",
                                style = MaterialTheme.typography.titleSmall,
                                color = MistSilver
                            )
                            Text(
                                text = if (remixState.lowPassCutoffHz >= 19000f) "OPEN (20kHz)" else "${"%.1f".format(remixState.lowPassCutoffHz / 1000f)} kHz",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                        }
                        Slider(
                            value = remixState.lowPassCutoffHz,
                            onValueChange = { hz -> onUpdateRemix { it.copy(enabled = true, lowPassCutoffHz = hz) } },
                            valueRange = 1800f..20000f,
                            colors = SliderDefaults.colors(
                                thumbColor = CrystalWhite,
                                activeTrackColor = accent,
                                inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                            ),
                            modifier = Modifier.testTag("slider_lpf_cutoff")
                        )
                    }
                }
            }
        }

        // Studio Export / Bounce Remix WAV & Save Preset Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onSaveRemixPreset,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White.copy(alpha = 0.12f),
                        contentColor = CrystalWhite
                    ),
                    modifier = Modifier
                        .weight(0.42f)
                        .height(52.dp)
                        .testTag("save_remix_preset_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BookmarkAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Save Preset", maxLines = 1)
                }

                Button(
                    onClick = onBounceRemixWav,
                    enabled = !isBouncing,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrismEmerald,
                        contentColor = ObsidianVoid
                    ),
                    modifier = Modifier
                        .weight(0.58f)
                        .height(52.dp)
                        .testTag("bounce_remix_wav_button")
                ) {
                    if (isBouncing) {
                        CircularProgressIndicator(
                            color = ObsidianVoid,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Rendering WAV...")
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.DownloadDone,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bounce Remix Track", maxLines = 1)
                    }
                }
            }
        }
    }
}
