package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.audio.AudioTrackItem
import com.example.audio.AuralisTab
import com.example.audio.PlaybackSnapshot
import com.example.firebase.configureAppCheck
import com.example.ui.components.LiquidAuroraBackdrop
import com.example.ui.components.LiquidFloatingDock
import com.example.ui.components.LiquidGlassCard
import com.example.ui.screens.EqualizerScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.RemixStudioScreen
import com.example.ui.screens.WidgetsScreen
import com.example.ui.theme.AuralisTheme
import com.example.ui.theme.CrystalWhite
import com.example.ui.theme.MistSilver
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.PrismEmerald
import com.example.ui.theme.PrismViolet
import com.example.viewmodel.AuralisViewModel
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE UI or Firebase operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )

        setContent {
            AuralisTheme {
                AuralisApp()
            }
        }
    }
}

@Composable
fun AuralisApp(
    vm: AuralisViewModel = viewModel()
) {
    val tracks by vm.tracks.collectAsStateWithLifecycle()
    val currentTrack by vm.currentTrack.collectAsStateWithLifecycle()
    val playback by vm.playback.collectAsStateWithLifecycle()
    val eqState by vm.eqState.collectAsStateWithLifecycle()
    val remixState by vm.remixState.collectAsStateWithLifecycle()
    val selectedTab by vm.selectedTab.collectAsStateWithLifecycle()
    val aiEqState by vm.aiEqState.collectAsStateWithLifecycle()
    val aiRemixState by vm.aiRemixState.collectAsStateWithLifecycle()
    val isBouncing by vm.isBouncingRemix.collectAsStateWithLifecycle()
    val savedPresets by vm.savedPresets.collectAsStateWithLifecycle()
    val widgetCustomization by vm.widgetCustomization.collectAsStateWithLifecycle()
    val toastBanner by vm.toastBanner.collectAsStateWithLifecycle()

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let { vm.importAudioUri(it) } }
    )

    BackHandler(enabled = selectedTab != AuralisTab.PLAYER) {
        vm.selectTab(AuralisTab.PLAYER)
    }

    LaunchedEffect(toastBanner) {
        if (toastBanner != null) {
            delay(3200L)
            vm.clearBanner()
        }
    }

    val primaryAccent = Color(currentTrack?.accentHex ?: 0xFF4CEBFF)
    val secondaryAccent = Color(currentTrack?.secondaryHex ?: 0xFF9B6DFF)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 720.dp

        LiquidAuroraBackdrop(
            primaryAccent = primaryAccent,
            secondaryAccent = secondaryAccent,
            bassEnergy = playback.bassEnergy
        )

        Row(modifier = Modifier.fillMaxSize()) {
            if (isExpanded) {
                NavigationRail(
                    containerColor = Color(0x990A1022),
                    contentColor = CrystalWhite,
                    modifier = Modifier
                        .fillMaxHeight()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    AuralisTab.entries.forEach { tab ->
                        val icon = when (tab) {
                            AuralisTab.PLAYER -> Icons.Rounded.Headphones
                            AuralisTab.EQUALIZER -> Icons.Rounded.GraphicEq
                            AuralisTab.REMIX -> Icons.Rounded.AutoAwesome
                            AuralisTab.WIDGETS -> Icons.Rounded.Widgets
                        }
                        NavigationRailItem(
                            selected = selectedTab == tab,
                            onClick = { vm.selectTab(tab) },
                            icon = { Icon(icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = ObsidianVoid,
                                selectedTextColor = CrystalWhite,
                                indicatorColor = primaryAccent,
                                unselectedIconColor = MistSilver,
                                unselectedTextColor = MistSilver
                            )
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "tab_content"
                ) { tab ->
                    when (tab) {
                        AuralisTab.PLAYER -> PlayerScreen(
                            tracks = tracks,
                            currentTrack = currentTrack,
                            playback = playback,
                            eqState = eqState,
                            remixState = remixState,
                            onTogglePlayPause = vm::togglePlayPause,
                            onNext = vm::nextTrack,
                            onPrevious = vm::previousTrack,
                            onSeek = vm::seekTo,
                            onToggleRepeat = vm::toggleRepeat,
                            onToggleShuffle = vm::toggleShuffle,
                            onSelectTrack = vm::selectTrack,
                            onImportAudioClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
                            onOpenEq = { vm.selectTab(AuralisTab.EQUALIZER) },
                            onOpenRemix = { vm.selectTab(AuralisTab.REMIX) },
                            onToggleDryWet = vm::toggleDryWetCompare
                        )

                        AuralisTab.EQUALIZER -> EqualizerScreen(
                            currentTrack = currentTrack,
                            playback = playback,
                            eqState = eqState,
                            aiEqState = aiEqState,
                            savedPresets = savedPresets,
                            onToggleEnabled = vm::toggleEqEnabled,
                            onUpdateBand = vm::updateEqBand,
                            onUpdateBassBoost = vm::updateBassBoost,
                            onUpdateStereoWidth = vm::updateStereoWidth,
                            onUpdatePreamp = vm::updatePreamp,
                            onApplyBuiltIn = vm::applyBuiltInEqPreset,
                            onGenerateAiEq = vm::generateAiEqualizer,
                            onSavePreset = vm::saveCurrentEqPreset,
                            onApplySavedPreset = vm::applySavedPreset
                        )

                        AuralisTab.REMIX -> RemixStudioScreen(
                            currentTrack = currentTrack,
                            remixState = remixState,
                            aiRemixState = aiRemixState,
                            isBouncing = isBouncing,
                            savedPresets = savedPresets,
                            onGenerateAiRemix = vm::generateAiRemix,
                            onUpdateRemix = vm::updateRemix,
                            onToggleDryWet = vm::toggleDryWetCompare,
                            onResetRemix = vm::resetRemixToOriginal,
                            onApplyQuickTemplate = vm::applyQuickRemixTemplate,
                            onSaveRemixPreset = vm::saveCurrentRemixPreset,
                            onBounceRemixWav = vm::bounceAndSaveRemixTrack,
                            onApplySavedPreset = vm::applySavedPreset
                        )

                        AuralisTab.WIDGETS -> WidgetsScreen(
                            currentTrack = currentTrack,
                            playback = playback,
                            eqState = eqState,
                            remixState = remixState,
                            customization = widgetCustomization,
                            onSelectStyle = vm::updateWidgetStyle,
                            onFrostChange = vm::updateWidgetFrost,
                            onGlowChange = vm::updateWidgetGlow,
                            onTogglePlayPause = vm::togglePlayPause,
                            onNext = vm::nextTrack,
                            onPrevious = vm::previousTrack,
                            onToggleReverbQuick = {
                                val cur = remixState
                                if (cur.reverbMix > 0.08f && !cur.bypassDryCompare) {
                                    vm.updateRemix { it.copy(reverbMix = 0f, speedRatio = 1f, pitchSemitones = 0f, remixTitle = "Original Master") }
                                } else {
                                    vm.updateRemix {
                                        it.copy(
                                            enabled = true,
                                            bypassDryCompare = false,
                                            reverbMix = 0.56f,
                                            reverbRoomSize = 0.86f,
                                            speedRatio = 0.88f,
                                            pitchSemitones = -1.0f,
                                            remixTitle = "Liquid Cathedral Reverb"
                                        )
                                    }
                                }
                            },
                            onToggle8dQuick = {
                                val on = remixState.spatial8dDepth > 0.1f && !remixState.bypassDryCompare
                                vm.updateRemix {
                                    it.copy(
                                        enabled = true,
                                        bypassDryCompare = false,
                                        spatial8dDepth = if (on) 0f else 0.90f,
                                        remixTitle = if (on) "Original Master" else "8D Spatial Orbit"
                                    )
                                }
                            },
                            onToggleEqQuick = { vm.toggleEqEnabled(!eqState.enabled) }
                        )
                    }
                }

                // Bottom Overlay Stack: Compact Floating Mini-Player (on EQ & Remix tabs) + Floating Liquid Glass Dock
                Column(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AnimatedVisibility(
                        visible = selectedTab == AuralisTab.EQUALIZER || selectedTab == AuralisTab.REMIX,
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 }
                    ) {
                        FloatingGlassMiniPlayer(
                            track = currentTrack,
                            playback = playback,
                            accent = primaryAccent,
                            secondary = secondaryAccent,
                            onTogglePlay = vm::togglePlayPause,
                            onNext = vm::nextTrack,
                            onOpenPlayer = { vm.selectTab(AuralisTab.PLAYER) },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                        )
                    }

                    if (!isExpanded) {
                        LiquidFloatingDock(
                            selectedTab = selectedTab,
                            onSelectTab = vm::selectTab,
                            accentColor = primaryAccent
                        )
                    } else {
                        Spacer(modifier = Modifier.navigationBarsPadding())
                    }
                }

                // Floating Liquid Glass Status Banner
                androidx.compose.animation.AnimatedVisibility(
                    visible = toastBanner != null,
                    enter = fadeIn() + slideInVertically { -it },
                    exit = fadeOut() + slideOutVertically { -it },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 10.dp, start = 20.dp, end = 20.dp)
                ) {
                    toastBanner?.let { msg ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color(0xE00A1428))
                                .border(1.dp, PrismEmerald.copy(alpha = 0.65f), RoundedCornerShape(50))
                                .clickable { vm.clearBanner() }
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = msg,
                                style = MaterialTheme.typography.labelLarge,
                                color = CrystalWhite,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingGlassMiniPlayer(
    track: AudioTrackItem?,
    playback: PlaybackSnapshot,
    accent: Color,
    secondary: Color,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onOpenPlayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        cornerRadius = 26.dp,
        accentColor = accent,
        frostIntensity = 0.88f,
        glowIntensity = 0.85f,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenPlayer)
            .testTag("floating_mini_player")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Image(
                    painter = painterResource(
                        id = track?.coverResId ?: R.drawable.img_cover_midnight_1796547672439
                    ),
                    contentDescription = track?.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .border(1.dp, accent, CircleShape)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track?.title ?: "Midnight Glass",
                        style = MaterialTheme.typography.titleSmall,
                        color = CrystalWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (playback.isPlaying) "Live DSP Playing" else "Tap Play to audition",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        maxLines = 1
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(accent, secondary)))
                        .clickable(onClick = onTogglePlay)
                        .testTag("mini_player_play_pause"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play or pause",
                        tint = ObsidianVoid,
                        modifier = Modifier.size(22.dp)
                    )
                }
                IconButton(
                    onClick = onNext,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next track",
                        tint = CrystalWhite
                    )
                }
            }
        }
    }
}
