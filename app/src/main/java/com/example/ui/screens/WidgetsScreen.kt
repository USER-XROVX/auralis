package com.example.ui.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddToHomeScreen
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.AudioTrackItem
import com.example.audio.EqualizerState
import com.example.audio.PlaybackSnapshot
import com.example.audio.RemixDspState
import com.example.audio.WidgetVisualStyle
import com.example.data.WidgetCustomizationState
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidSpectrumVisualizer
import com.example.ui.theme.CrystalWhite
import com.example.ui.theme.MistSilver
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.PrismEmerald
import com.example.ui.theme.PrismRose
import com.example.ui.theme.PrismViolet
import com.example.widget.AuralisGlassWidgetProvider

@Composable
fun WidgetsScreen(
    currentTrack: AudioTrackItem?,
    playback: PlaybackSnapshot,
    eqState: EqualizerState,
    remixState: RemixDspState,
    customization: WidgetCustomizationState,
    onSelectStyle: (WidgetVisualStyle) -> Unit,
    onFrostChange: (Float) -> Unit,
    onGlowChange: (Float) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleReverbQuick: () -> Unit,
    onToggle8dQuick: () -> Unit,
    onToggleEqQuick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accent = Color(currentTrack?.accentHex ?: 0xFF4CEBFF)
    val secondary = Color(currentTrack?.secondaryHex ?: 0xFF9B6DFF)
    var pinFeedback by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
            ) {
                Text(
                    text = "Liquid Glass Widgets",
                    style = MaterialTheme.typography.headlineMedium,
                    color = CrystalWhite
                )
                Text(
                    text = "LIVE INTERACTIVE GLASS DECKS & HOME SCREEN PINNING",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
        }

        // Style Selector Pills
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WidgetVisualStyle.entries.forEach { style ->
                    LiquidGlassPill(
                        text = when (style) {
                            WidgetVisualStyle.PRISM_DECK -> "Prism Deck"
                            WidgetVisualStyle.LIQUID_ORB -> "Orb Capsule"
                            WidgetVisualStyle.STUDIO_FX -> "FX Console"
                        },
                        selected = customization.selectedStyle == style,
                        onClick = { onSelectStyle(style) },
                        accentColor = accent,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("widget_style_${style.name.lowercase()}")
                    )
                }
            }
        }

        // Live Interactive Widget 1: Prism Glass Deck
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "1. Prism Glass Deck (4x2 Live Widget)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MistSilver
                )
                LiquidGlassCard(
                    cornerRadius = 30.dp,
                    accentColor = accent,
                    frostIntensity = customization.glassFrostIntensity,
                    glowIntensity = customization.specularGlow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Image(
                                painter = painterResource(
                                    id = currentTrack?.coverResId ?: R.drawable.img_cover_midnight_1796547672439
                                ),
                                contentDescription = stringResource(R.string.cd_album_artwork),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currentTrack?.title ?: "Midnight Glass",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CrystalWhite,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = currentTrack?.artist ?: "Auralis Studio",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MistSilver,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                LiquidSpectrumVisualizer(
                                    spectrum = playback.spectrum,
                                    isPlaying = playback.isPlaying,
                                    primaryColor = accent,
                                    secondaryColor = secondary,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(18.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(accent, secondary)))
                                    .clickable(onClick = onTogglePlayPause)
                                    .testTag("widget_preview_play_1"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.cd_play_pause),
                                    tint = ObsidianVoid
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                IconButton(
                                    onClick = onPrevious,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.10f))
                                ) {
                                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = CrystalWhite)
                                }
                                IconButton(
                                    onClick = onNext,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.10f))
                                ) {
                                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = CrystalWhite)
                                }
                            }
                            Text(
                                text = if (remixState.hasActiveFx) remixState.remixTitle else "EQ · ${eqState.presetName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Live Interactive Widget 2: Liquid Orb Capsule
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "2. Liquid Orb Capsule (Compact Floating Widget)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MistSilver
                )
                LiquidGlassCard(
                    cornerRadius = 50.dp,
                    accentColor = PrismViolet,
                    frostIntensity = customization.glassFrostIntensity,
                    glowIntensity = customization.specularGlow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Image(
                                painter = painterResource(
                                    id = currentTrack?.coverResId ?: R.drawable.img_cover_midnight_1796547672439
                                ),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, accent, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = currentTrack?.title ?: "Midnight Glass",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CrystalWhite,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (playback.isPlaying) "Playing · Liquid Glass" else "Paused",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconButton(
                                onClick = onTogglePlayPause,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.25f))
                                    .border(1.dp, accent, CircleShape)
                            ) {
                                Icon(
                                    imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play Pause",
                                    tint = CrystalWhite
                                )
                            }
                            IconButton(
                                onClick = onNext,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.10f))
                            ) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = CrystalWhite)
                            }
                        }
                    }
                }
            }
        }

        // Live Interactive Widget 3: Studio FX & Reverb Glass Console
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "3. Studio FX Console (Live Reverb, 8D & AI EQ Toggles)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MistSilver
                )
                LiquidGlassCard(
                    cornerRadius = 26.dp,
                    accentColor = PrismRose,
                    frostIntensity = customization.glassFrostIntensity,
                    glowIntensity = customization.specularGlow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val reverbOn = remixState.reverbMix > 0.08f && !remixState.bypassDryCompare
                        val orbitOn = remixState.spatial8dDepth > 0.1f && !remixState.bypassDryCompare
                        LiquidGlassPill(
                            text = if (reverbOn) "Reverb ON" else "Reverb",
                            selected = reverbOn,
                            onClick = onToggleReverbQuick,
                            accentColor = PrismRose,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("widget_quick_reverb"),
                            leadingIcon = {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = PrismRose, modifier = Modifier.size(15.dp))
                            }
                        )
                        LiquidGlassPill(
                            text = if (orbitOn) "8D ON" else "8D Space",
                            selected = orbitOn,
                            onClick = onToggle8dQuick,
                            accentColor = PrismEmerald,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("widget_quick_8d"),
                            leadingIcon = {
                                Icon(Icons.Rounded.SurroundSound, contentDescription = null, tint = PrismEmerald, modifier = Modifier.size(15.dp))
                            }
                        )
                        LiquidGlassPill(
                            text = if (eqState.enabled) "AI EQ ON" else "AI EQ",
                            selected = eqState.enabled,
                            onClick = onToggleEqQuick,
                            accentColor = PrismCyan,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("widget_quick_eq"),
                            leadingIcon = {
                                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = PrismCyan, modifier = Modifier.size(15.dp))
                            }
                        )
                    }
                }
            }
        }

        // Glass Refraction Customizer + Pin Home Screen Widget CTA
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
                    Text(
                        text = "Liquid Glass Material Optics",
                        style = MaterialTheme.typography.titleMedium,
                        color = CrystalWhite
                    )
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Glass Frost Depth", style = MaterialTheme.typography.bodySmall, color = MistSilver)
                            Text("${(customization.glassFrostIntensity * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = accent)
                        }
                        Slider(
                            value = customization.glassFrostIntensity,
                            onValueChange = onFrostChange,
                            valueRange = 0.25f..1.0f,
                            colors = SliderDefaults.colors(thumbColor = CrystalWhite, activeTrackColor = accent)
                        )
                    }
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Specular Edge Refraction", style = MaterialTheme.typography.bodySmall, color = MistSilver)
                            Text("${(customization.specularGlow * 100).toInt()}%", style = MaterialTheme.typography.labelSmall, color = PrismViolet)
                        }
                        Slider(
                            value = customization.specularGlow,
                            onValueChange = onGlowChange,
                            valueRange = 0.25f..1.0f,
                            colors = SliderDefaults.colors(thumbColor = CrystalWhite, activeTrackColor = PrismViolet)
                        )
                    }

                    Button(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                val manager = AppWidgetManager.getInstance(context)
                                val provider = ComponentName(context, AuralisGlassWidgetProvider::class.java)
                                if (manager.isRequestPinAppWidgetSupported) {
                                    manager.requestPinAppWidget(provider, null, null)
                                    pinFeedback = "Home Screen Widget pin prompt requested!"
                                } else {
                                    pinFeedback = "Long-press your Android home screen → Widgets → Auralis Liquid Glass."
                                }
                            } else {
                                pinFeedback = "Long-press your Android home screen → Widgets → Auralis Liquid Glass."
                            }
                        },
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent,
                            contentColor = ObsidianVoid
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("pin_home_widget_button")
                    ) {
                        Icon(Icons.Rounded.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Add Liquid Glass Widget to Home Screen", style = MaterialTheme.typography.labelLarge)
                    }

                    pinFeedback?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = PrismEmerald
                        )
                    }
                }
            }
        }
    }
}
