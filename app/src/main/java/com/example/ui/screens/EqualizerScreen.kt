package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AiEqRecommendation
import com.example.audio.AudioTrackItem
import com.example.audio.EqualizerState
import com.example.audio.PlaybackSnapshot
import com.example.audio.SavedCustomPreset
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidRotaryKnob
import com.example.ui.theme.AlertCoral
import com.example.ui.theme.CrystalWhite
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MistSilver
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PrismAmber
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.PrismEmerald
import com.example.ui.theme.PrismRose
import com.example.ui.theme.PrismViolet
import com.example.ui.theme.SlateDim
import com.example.viewmodel.AiTaskState

private data class BuiltInEqCurve(
    val name: String,
    val bands: List<Float>,
    val bass: Float,
    val width: Float
)

private val BUILT_IN_EQ_CURVES = listOf(
    BuiltInEqCurve("Crystal Reference", listOf(1.5f, 1.0f, 0.5f, 0f, 0f, 0.5f, 1.0f, 1.5f, 2.0f, 1.5f), 0.25f, 1.15f),
    BuiltInEqCurve("Deep Sub Club", listOf(7.5f, 6.0f, 3.0f, 0.5f, -1.5f, -0.5f, 1.0f, 2.5f, 3.5f, 2.5f), 0.72f, 1.25f),
    BuiltInEqCurve("Airy Vocals", listOf(-1.0f, -0.5f, 0.5f, 1.5f, 2.5f, 4.0f, 4.5f, 3.5f, 2.5f, 3.0f), 0.15f, 1.30f),
    BuiltInEqCurve("Analog Vinyl", listOf(3.0f, 2.5f, 2.0f, 1.5f, 0.5f, -0.5f, -1.5f, -2.5f, -4.0f, -5.5f), 0.35f, 0.95f),
    BuiltInEqCurve("Flat Mastering", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f), 0.0f, 1.0f)
)

private val AI_EQ_PROMPTS = listOf(
    "Auto-Master This Track" to "Analyze the active song's genre, BPM, and key and craft a balanced Grammy-level studio mastering EQ curve with crisp transients and clean sub-bass.",
    "Midnight Bass Warmth" to "Deep, velvety late-night sub-bass warmth with recessed harsh upper-mids and silky air for closed-back headphones.",
    "Crystal Vocal Clarity" to "Bring forward crystalline vocal presence, acoustic sparkle, and spacious wide soundstage without sibilance.",
    "Audiophile Spatial Stage" to "Reference audiophile curve maximizing stereo depth, micro-detail separation, and tight punchy low end.",
    "EDM Festival Impact" to "Massive tactile sub-bass punch, scooped muddy 250Hz low-mids, and shimmering high-end energy for club headphones."
)

@Composable
fun EqualizerScreen(
    currentTrack: AudioTrackItem?,
    playback: PlaybackSnapshot,
    eqState: EqualizerState,
    aiEqState: AiTaskState<AiEqRecommendation>,
    savedPresets: List<SavedCustomPreset>,
    onToggleEnabled: (Boolean) -> Unit,
    onUpdateBand: (Int, Float) -> Unit,
    onUpdateBassBoost: (Float) -> Unit,
    onUpdateStereoWidth: (Float) -> Unit,
    onUpdatePreamp: (Float) -> Unit,
    onApplyBuiltIn: (String, List<Float>, Float, Float) -> Unit,
    onGenerateAiEq: (String) -> Unit,
    onSavePreset: () -> Unit,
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
                        text = "AI Equalizer",
                        style = MaterialTheme.typography.headlineMedium,
                        color = CrystalWhite
                    )
                    Text(
                        text = eqState.presetName.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LiquidGlassPill(
                        text = "Save",
                        selected = false,
                        onClick = onSavePreset,
                        accentColor = accent,
                        modifier = Modifier.testTag("save_eq_preset_button"),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.BookmarkAdd,
                                contentDescription = "Save EQ preset",
                                tint = accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                    Switch(
                        checked = eqState.enabled,
                        onCheckedChange = onToggleEnabled,
                        modifier = Modifier.testTag("eq_master_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianVoid,
                            checkedTrackColor = accent,
                            uncheckedThumbColor = MistSilver,
                            uncheckedTrackColor = Color.White.copy(alpha = 0.14f)
                        )
                    )
                }
            }
        }

        // AI Acoustic Architect Card (Gemini 4 Carbon · High Thinking)
        item {
            LiquidGlassCard(
                cornerRadius = 26.dp,
                accentColor = PrismViolet,
                frostIntensity = 0.80f,
                glowIntensity = 0.90f,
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
                                tint = accent,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = "AI Acoustic Architect",
                                style = MaterialTheme.typography.titleMedium,
                                color = CrystalWhite
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(PrismViolet.copy(alpha = 0.28f))
                                .border(1.dp, PrismViolet.copy(alpha = 0.55f), RoundedCornerShape(50))
                                .padding(horizontal = 9.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "HIGH THINKING",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrystalWhite
                            )
                        }
                    }

                    // Quick AI Acoustic Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AI_EQ_PROMPTS.forEach { (label, directive) ->
                            LiquidGlassPill(
                                text = label,
                                selected = false,
                                onClick = {
                                    promptText = label
                                    onGenerateAiEq(directive)
                                },
                                accentColor = accent,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            )
                        }
                    }

                    // Custom Prompt Field
                    OutlinedTextField(
                        value = promptText,
                        onValueChange = { promptText = it },
                        placeholder = {
                            Text(
                                text = "Describe your headphones, room, or sound signature...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateDim
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accent,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                            focusedTextColor = CrystalWhite,
                            unfocusedTextColor = CrystalWhite,
                            cursorColor = accent,
                            focusedContainerColor = Color.White.copy(alpha = 0.06f),
                            unfocusedContainerColor = Color.White.copy(alpha = 0.04f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_eq_prompt_input")
                    )

                    val isThinking = aiEqState is AiTaskState.Thinking
                    Button(
                        onClick = {
                            val query = promptText.ifBlank {
                                "Auto-master this track for rich studio clarity, tight sub-bass, and lush spatial stereo balance."
                            }
                            onGenerateAiEq(query)
                        },
                        enabled = !isThinking,
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = ObsidianVoid,
                            disabledContainerColor = accent.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("generate_ai_eq_button")
                    ) {
                        if (isThinking) {
                            CircularProgressIndicator(
                                color = ObsidianVoid,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = (aiEqState as AiTaskState.Thinking).statusText,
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
                                text = "Design AI Equalizer Curve",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    // Transparent AI Result / Error Display
                    AnimatedVisibility(visible = aiEqState is AiTaskState.Success || aiEqState is AiTaskState.Error) {
                        when (aiEqState) {
                            is AiTaskState.Success -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(PrismEmerald.copy(alpha = 0.12f))
                                        .border(1.dp, PrismEmerald.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "AI MASTERING NOTES · ${aiEqState.data.presetName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PrismEmerald
                                    )
                                    Text(
                                        text = aiEqState.data.rationale,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = CrystalWhite
                                    )
                                    Text(
                                        text = "Tip: ${aiEqState.data.listeningTip}",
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
                                        text = aiEqState.message,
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

        // 10-Band Liquid Glass Graphic Equalizer with Live Spline Curve & Interactive Faders
        item {
            LiquidGlassCard(
                cornerRadius = 26.dp,
                accentColor = accent,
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
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "10-Band Parametric Response",
                                style = MaterialTheme.typography.titleMedium,
                                color = CrystalWhite
                            )
                        }
                        Text(
                            text = "±12 dB",
                            style = MaterialTheme.typography.labelSmall,
                            color = MistSilver
                        )
                    }

                    // Live Spline Curve + 10 Interactive Vertical Glass Faders
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                    ) {
                        val animatedBands = eqState.bandsDb.mapIndexed { idx, value ->
                            val anim by animateFloatAsState(
                                targetValue = if (eqState.enabled) value else 0f,
                                animationSpec = spring(stiffness = 220f, dampingRatio = 0.78f),
                                label = "eq_band_$idx"
                            )
                            anim
                        }

                        // Background Grid + Live Spectrum Ghost + Smooth Glowing Spline
                        Canvas(modifier = Modifier.fillMaxSize().padding(vertical = 20.dp)) {
                            val w = size.width
                            val h = size.height
                            val midY = h / 2f

                            // 0 dB and ±6 dB hairline grid
                            listOf(0.25f, 0.5f, 0.75f).forEach { ratio ->
                                drawLine(
                                    color = Color.White.copy(alpha = if (ratio == 0.5f) 0.22f else 0.08f),
                                    start = Offset(0f, h * ratio),
                                    end = Offset(w, h * ratio),
                                    strokeWidth = 1.dp.toPx()
                                )
                            }

                            // Subtle live FFT spectrum underlay
                            val specCount = playback.spectrum.size.coerceAtLeast(1)
                            val specStep = w / specCount
                            for (i in 0 until specCount) {
                                val mag = if (playback.isPlaying) playback.spectrum[i] else 0.05f
                                val barH = h * mag * 0.75f
                                drawLine(
                                    color = accent.copy(alpha = 0.14f),
                                    start = Offset(i * specStep + specStep * 0.5f, h),
                                    end = Offset(i * specStep + specStep * 0.5f, h - barH),
                                    strokeWidth = (specStep * 0.5f).coerceAtLeast(2f),
                                    cap = StrokeCap.Round
                                )
                            }

                            // Cubic Bézier Frequency Response Spline
                            val colW = w / 10f
                            val points = animatedBands.mapIndexed { i, db ->
                                val norm = ((db + 12f) / 24f).coerceIn(0f, 1f)
                                Offset(x = colW * i + colW / 2f, y = h * (1f - norm))
                            }
                            if (points.size >= 2) {
                                val curvePath = Path().apply {
                                    moveTo(points.first().x, points.first().y)
                                    for (i in 0 until points.lastIndex) {
                                        val p0 = points[i]
                                        val p1 = points[i + 1]
                                        val cx = (p0.x + p1.x) / 2f
                                        cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                                    }
                                }
                                val fillPath = Path().apply {
                                    addPath(curvePath)
                                    lineTo(points.last().x, midY)
                                    lineTo(points.first().x, midY)
                                    close()
                                }
                                drawPath(
                                    path = fillPath,
                                    brush = Brush.verticalGradient(
                                        listOf(
                                            accent.copy(alpha = 0.26f),
                                            PrismViolet.copy(alpha = 0.04f)
                                        )
                                    )
                                )
                                drawPath(
                                    path = curvePath,
                                    brush = Brush.horizontalGradient(listOf(accent, PrismViolet, PrismRose)),
                                    style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
                                )
                            }
                        }

                        // 10 Interactive Vertical Glass Fader Columns
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            EqualizerState.BAND_LABELS.forEachIndexed { idx, freqLabel ->
                                val db = animatedBands.getOrElse(idx) { 0f }
                                EqVerticalFaderColumn(
                                    freqLabel = freqLabel,
                                    gainDb = db,
                                    accent = accent,
                                    onDragGain = { newDb -> onUpdateBand(idx, newDb) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .testTag("eq_fader_$idx")
                                )
                            }
                        }
                    }
                }
            }
        }

        // Sub-Bass, Stereo Width & Preamp Liquid Glass Rotary Knobs
        item {
            LiquidGlassCard(
                cornerRadius = 24.dp,
                accentColor = accent,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    LiquidRotaryKnob(
                        label = "Sub-Bass",
                        value = eqState.bassBoost,
                        valueRange = 0f..1f,
                        formattedValue = "${(eqState.bassBoost * 100).toInt()}%",
                        accentColor = accent,
                        onValueChange = onUpdateBassBoost,
                        testTagName = "knob_bass_boost"
                    )
                    LiquidRotaryKnob(
                        label = "Stereo Width",
                        value = eqState.stereoWidth,
                        valueRange = 0.6f..1.7f,
                        formattedValue = "${(eqState.stereoWidth * 100).toInt()}%",
                        accentColor = PrismViolet,
                        onValueChange = onUpdateStereoWidth,
                        testTagName = "knob_stereo_width"
                    )
                    LiquidRotaryKnob(
                        label = "Preamp",
                        value = eqState.preampDb,
                        valueRange = -6f..6f,
                        formattedValue = "%+.1fdB".format(eqState.preampDb),
                        accentColor = PrismAmber,
                        onValueChange = onUpdatePreamp,
                        testTagName = "knob_preamp"
                    )
                }
            }
        }

        // Built-in & Saved EQ Presets
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Studio & Saved Curves",
                    style = MaterialTheme.typography.titleMedium,
                    color = CrystalWhite
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BUILT_IN_EQ_CURVES.forEach { preset ->
                        LiquidGlassPill(
                            text = preset.name,
                            selected = eqState.presetName == preset.name,
                            onClick = { onApplyBuiltIn(preset.name, preset.bands, preset.bass, preset.width) },
                            accentColor = accent
                        )
                    }
                    savedPresets.filter { !it.isRemix }.forEach { custom ->
                        LiquidGlassPill(
                            text = "★ ${custom.name}",
                            selected = eqState.presetName == custom.name,
                            onClick = { onApplySavedPreset(custom) },
                            accentColor = PrismEmerald
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EqVerticalFaderColumn(
    freqLabel: String,
    gainDb: Float,
    accent: Color,
    onDragGain: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .pointerInput(gainDb) {
                detectVerticalDragGestures { _, dragAmount ->
                    val deltaDb = (-dragAmount / 130f) * 24f
                    onDragGain((gainDb + deltaDb).coerceIn(-12f, 12f))
                }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "%+.0f".format(gainDb),
            fontFamily = JetBrainsMonoFamily,
            fontSize = 9.sp,
            color = if (gainDb > 0.4f) accent else MistSilver
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            // Vertical glass rail
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .fillMaxHeight(0.86f)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.14f))
            )

            // Specular Thumb positioned by gainDb (-12..+12)
            val norm = ((gainDb + 12f) / 24f).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxHeight(0.86f)
                    .width(20.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxHeight(norm.coerceAtLeast(0.08f))
                        .width(20.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(CrystalWhite)
                            .border(2.dp, accent, CircleShape)
                    )
                }
            }
        }

        Text(
            text = freqLabel,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 9.sp,
            color = SlateDim
        )
    }
}
