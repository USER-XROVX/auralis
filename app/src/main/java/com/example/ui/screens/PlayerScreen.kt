package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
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
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidGlassPill
import com.example.ui.components.LiquidSpectrumVisualizer
import com.example.ui.components.formatTimeMs
import com.example.ui.theme.CrystalWhite
import com.example.ui.theme.MistSilver
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.PrismEmerald
import com.example.ui.theme.PrismRose
import com.example.ui.theme.PrismViolet
import com.example.ui.theme.SlateDim

@Composable
fun PlayerScreen(
    tracks: List<AudioTrackItem>,
    currentTrack: AudioTrackItem?,
    playback: PlaybackSnapshot,
    eqState: EqualizerState,
    remixState: RemixDspState,
    onTogglePlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Float) -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
    onSelectTrack: (AudioTrackItem) -> Unit,
    onImportAudioClick: () -> Unit,
    onOpenEq: () -> Unit,
    onOpenRemix: () -> Unit,
    onToggleDryWet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = Color(currentTrack?.accentHex ?: 0xFF4CEBFF)
    val secondary = Color(currentTrack?.secondaryHex ?: 0xFF9B6DFF)
    val albumScale by animateFloatAsState(
        targetValue = if (playback.isPlaying) 1f + playback.bassEnergy * 0.035f else 0.96f,
        animationSpec = spring(stiffness = 220f, dampingRatio = 0.72f),
        label = "album_pulse"
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Header Bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "AURALIS",
                        style = MaterialTheme.typography.titleLarge,
                        color = CrystalWhite,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "LIQUID GLASS · 44.1KHZ DSP",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }

                LiquidGlassPill(
                    text = "Import Song",
                    selected = false,
                    onClick = onImportAudioClick,
                    accentColor = accent,
                    modifier = Modifier.testTag("import_audio_button"),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.cd_import_audio),
                            tint = accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
            }
        }

        // Hero Liquid Glass Album Art Prism
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                contentAlignment = Alignment.Center
            ) {
                LiquidGlassCard(
                    cornerRadius = 32.dp,
                    accentColor = accent,
                    frostIntensity = 0.78f,
                    glowIntensity = 0.92f,
                    modifier = Modifier
                        .fillMaxWidth(0.86f)
                        .aspectRatio(1f)
                        .scale(albumScale)
                ) {
                    Box(modifier = Modifier.fillMaxSize().padding(10.dp)) {
                        Image(
                            painter = painterResource(
                                id = currentTrack?.coverResId ?: R.drawable.img_cover_midnight_1796547672439
                            ),
                            contentDescription = stringResource(R.string.cd_album_artwork),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(24.dp))
                        )

                        // Top-left floating Hi-Res glass badge
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(12.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xA6080E1E))
                                .border(
                                    1.dp,
                                    Color.White.copy(alpha = 0.35f),
                                    RoundedCornerShape(50)
                                )
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (playback.isPlaying) PrismEmerald else SlateDim)
                            )
                            Text(
                                text = if (playback.isPlaying) "LIVE DSP" else "STANDBY",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrystalWhite
                            )
                        }

                        // Bottom-right active remix edition pill
                        if (remixState.hasActiveFx) {
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(12.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                accent.copy(alpha = 0.85f),
                                                secondary.copy(alpha = 0.85f)
                                            )
                                        )
                                    )
                                    .clickable(onClick = onToggleDryWet)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color(0xFF060A18),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = remixState.remixTitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF060A18),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // Track Metadata & Quick AI Studio Triggers
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = currentTrack?.title ?: "Midnight Glass",
                    style = MaterialTheme.typography.headlineMedium,
                    color = CrystalWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = "${currentTrack?.artist ?: "Auralis Studio"}  ·  ${currentTrack?.genre ?: "Electronic"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MistSilver,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${currentTrack?.bpm ?: 118} BPM  ·  ${currentTrack?.musicalKey ?: "D Minor"}  ·  EQ: ${if (eqState.enabled) eqState.presetName else "Flat"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally)
                ) {
                    LiquidGlassPill(
                        text = if (eqState.enabled) "AI EQ · ${eqState.presetName.take(12)}" else "AI Equalizer",
                        selected = eqState.enabled,
                        onClick = onOpenEq,
                        accentColor = accent,
                        modifier = Modifier.testTag("quick_open_eq_pill"),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                    LiquidGlassPill(
                        text = if (remixState.hasActiveFx) "Remix Active" else "AI Reverb Remix",
                        selected = remixState.hasActiveFx,
                        onClick = onOpenRemix,
                        accentColor = PrismRose,
                        modifier = Modifier.testTag("quick_open_remix_pill"),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = PrismRose,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
            }
        }

        // Liquid Glass Spectrum + Scrubber + Transport Console
        item {
            LiquidGlassCard(
                cornerRadius = 28.dp,
                accentColor = accent,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    LiquidSpectrumVisualizer(
                        spectrum = playback.spectrum,
                        isPlaying = playback.isPlaying,
                        primaryColor = accent,
                        secondaryColor = secondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    val progress = if (playback.durationMs > 0L) {
                        (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f

                    Slider(
                        value = progress,
                        onValueChange = onSeek,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("playback_scrubber"),
                        colors = SliderDefaults.colors(
                            thumbColor = CrystalWhite,
                            activeTrackColor = accent,
                            inactiveTrackColor = Color.White.copy(alpha = 0.16f)
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatTimeMs(playback.positionMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MistSilver
                        )
                        Text(
                            text = formatTimeMs(playback.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            color = MistSilver
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Tactile Transport Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onToggleShuffle,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("shuffle_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = stringResource(R.string.cd_shuffle),
                                tint = if (playback.shuffleEnabled) accent else SlateDim
                            )
                        }

                        IconButton(
                            onClick = onPrevious,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                                .testTag("prev_track_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipPrevious,
                                contentDescription = stringResource(R.string.cd_prev_track),
                                tint = CrystalWhite,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        // Glowing Refractive Liquid Glass Play / Pause Orb
                        Box(
                            modifier = Modifier
                                .size(70.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(accent, secondary)
                                    )
                                )
                                .border(
                                    width = 1.6.dp,
                                    brush = Brush.linearGradient(
                                        listOf(Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0.2f))
                                    ),
                                    shape = CircleShape
                                )
                                .clickable(onClick = onTogglePlayPause)
                                .testTag("play_pause_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(R.string.cd_play_pause),
                                tint = Color(0xFF050814),
                                modifier = Modifier.size(36.dp)
                            )
                        }

                        IconButton(
                            onClick = onNext,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                                .testTag("next_track_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SkipNext,
                                contentDescription = stringResource(R.string.cd_next_track),
                                tint = CrystalWhite,
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        IconButton(
                            onClick = onToggleRepeat,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("repeat_button")
                        ) {
                            Icon(
                                imageVector = if (playback.repeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                contentDescription = stringResource(R.string.cd_repeat),
                                tint = if (playback.repeatOne) accent else SlateDim
                            )
                        }
                    }
                }
            }
        }

        // Studio Queue & Library Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Studio Queue & Remixes",
                    style = MaterialTheme.typography.titleMedium,
                    color = CrystalWhite
                )
                Text(
                    text = "${tracks.size} TRACKS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MistSilver
                )
            }
        }

        // Track Rows
        items(tracks, key = { it.id }) { track ->
            val isCurrent = track.id == currentTrack?.id
            val rowAccent = Color(track.accentHex)
            LiquidGlassCard(
                cornerRadius = 20.dp,
                accentColor = if (isCurrent) rowAccent else PrismViolet,
                frostIntensity = if (isCurrent) 0.85f else 0.55f,
                glowIntensity = if (isCurrent) 0.90f else 0.45f,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .clickable { onSelectTrack(track) }
                    .testTag("track_row_${track.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = track.coverResId),
                        contentDescription = track.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = track.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (isCurrent) rowAccent else CrystalWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${track.artist} · ${track.genre}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MistSilver,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (track.isRenderedRemix) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(PrismRose.copy(alpha = 0.24f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = "AI REMIX",
                                style = MaterialTheme.typography.labelSmall,
                                color = PrismRose
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Icon(
                        imageVector = if (isCurrent && playback.isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = if (isCurrent) rowAccent else SlateDim,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
