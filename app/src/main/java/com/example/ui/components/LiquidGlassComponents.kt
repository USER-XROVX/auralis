package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.AuralisTab
import com.example.ui.theme.CrystalWhite
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.MistSilver
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.PrismCyan
import com.example.ui.theme.PrismViolet
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-screen liquid iridescent aurora backdrop that subtly breathes with live bass energy
 * and morphs smoothly to the active track's accent palette.
 */
@Composable
fun LiquidAuroraBackdrop(
    primaryAccent: Color,
    secondaryAccent: Color,
    bassEnergy: Float,
    modifier: Modifier = Modifier
) {
    val animPrimary by animateColorAsState(
        targetValue = primaryAccent,
        animationSpec = tween(750),
        label = "aurora_primary"
    )
    val animSecondary by animateColorAsState(
        targetValue = secondaryAccent,
        animationSpec = tween(750),
        label = "aurora_secondary"
    )
    val smoothBass by animateFloatAsState(
        targetValue = bassEnergy.coerceIn(0f, 1f),
        animationSpec = spring(stiffness = 180f, dampingRatio = 0.72f),
        label = "aurora_bass"
    )

    val infinite = rememberInfiniteTransition(label = "liquid_drift")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "drift_phase"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(color = ObsidianVoid)

        val w = size.width
        val h = size.height
        val pulse = 1f + smoothBass * 0.24f

        // Upper-left refractive cyan/accent orb
        val orb1Center = Offset(
            x = w * (0.22f + 0.12f * cos(phase)),
            y = h * (0.16f + 0.08f * sin(phase * 1.1f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    animPrimary.copy(alpha = 0.34f + smoothBass * 0.12f),
                    animPrimary.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = orb1Center,
                radius = w * 0.72f * pulse
            ),
            radius = w * 0.72f * pulse,
            center = orb1Center
        )

        // Mid-right ultraviolet / secondary prism orb
        val orb2Center = Offset(
            x = w * (0.84f + 0.10f * sin(phase * 0.85f)),
            y = h * (0.46f + 0.11f * cos(phase * 0.9f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    animSecondary.copy(alpha = 0.30f + smoothBass * 0.10f),
                    animSecondary.copy(alpha = 0.07f),
                    Color.Transparent
                ),
                center = orb2Center,
                radius = w * 0.68f * pulse
            ),
            radius = w * 0.68f * pulse,
            center = orb2Center
        )

        // Lower specular ambient sheen
        val orb3Center = Offset(
            x = w * (0.45f + 0.14f * cos(phase + 1.9f)),
            y = h * (0.86f + 0.06f * sin(phase * 0.7f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    animPrimary.copy(alpha = 0.18f),
                    animSecondary.copy(alpha = 0.09f),
                    Color.Transparent
                ),
                center = orb3Center,
                radius = w * 0.62f
            ),
            radius = w * 0.62f,
            center = orb3Center
        )
    }
}

/**
 * Translucent Liquid Glass container featuring frosted multi-stop refraction fill,
 * inner top-edge caustic sheen, and diagonal specular rim highlight border.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    accentColor: Color = PrismCyan,
    frostIntensity: Float = 0.72f,
    glowIntensity: Float = 0.75f,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val baseAlpha = (0.09f + frostIntensity * 0.09f).coerceIn(0.06f, 0.24f)
    val borderTopAlpha = (0.28f + glowIntensity * 0.30f).coerceIn(0.18f, 0.68f)

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = baseAlpha * 1.15f),
                        Color(0xFF0E172E).copy(alpha = 0.62f + frostIntensity * 0.16f),
                        accentColor.copy(alpha = baseAlpha * 0.55f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(900f, 900f)
                )
            )
            .drawBehind {
                // Subtle top caustic glass reflection bar
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.16f * glowIntensity),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.32f
                    ),
                    cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
                )
            }
            .border(
                width = 1.15.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White.copy(alpha = borderTopAlpha),
                        accentColor.copy(alpha = 0.30f * glowIntensity),
                        Color.White.copy(alpha = 0.08f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(750f, 750f)
                ),
                shape = shape
            ),
        content = content
    )
}

/**
 * Interactive Liquid Glass capsule button/chip with active specular glow.
 */
@Composable
fun LiquidGlassPill(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = PrismCyan,
    leadingIcon: @Composable (() -> Unit)? = null
) {
    val shape = RoundedCornerShape(50)
    val bgBrush = if (selected) {
        Brush.horizontalGradient(
            listOf(
                accentColor.copy(alpha = 0.34f),
                PrismViolet.copy(alpha = 0.28f)
            )
        )
    } else {
        Brush.horizontalGradient(
            listOf(
                Color.White.copy(alpha = 0.09f),
                Color.White.copy(alpha = 0.04f)
            )
        )
    }
    val borderBrush = if (selected) {
        Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.65f), accentColor.copy(alpha = 0.70f))
        )
    } else {
        Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.26f), Color.White.copy(alpha = 0.08f))
        )
    }

    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, borderBrush, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (leadingIcon != null) {
            leadingIcon()
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) CrystalWhite else MistSilver,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Real-time 24-band Liquid Glass Spectrum Visualizer reacting directly to the audio engine's
 * live DSP frequency output.
 */
@Composable
fun LiquidSpectrumVisualizer(
    spectrum: List<Float>,
    isPlaying: Boolean,
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier
) {
    val idleTransition = rememberInfiniteTransition(label = "idle_wave")
    val idlePhase by idleTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "idle_phase"
    )

    Canvas(modifier = modifier) {
        val bars = spectrum.size.coerceAtLeast(16)
        val gap = size.width * 0.015f
        val barWidth = ((size.width - gap * (bars - 1)) / bars).coerceAtLeast(3f)
        val maxH = size.height

        for (i in 0 until bars) {
            val raw = spectrum.getOrElse(i) { 0.06f }
            val level = if (isPlaying) {
                raw.coerceIn(0.06f, 1.0f)
            } else {
                (0.10f + 0.07f * sin(idlePhase + i * 0.45f)).coerceIn(0.05f, 0.25f)
            }
            val barH = (maxH * level).coerceAtLeast(6f)
            val x = i * (barWidth + gap)
            val y = maxH - barH
            val t = i.toFloat() / (bars - 1).coerceAtLeast(1)
            val topColor = Color(
                red = primaryColor.red * (1f - t) + secondaryColor.red * t,
                green = primaryColor.green * (1f - t) + secondaryColor.green * t,
                blue = primaryColor.blue * (1f - t) + secondaryColor.blue * t,
                alpha = 0.95f
            )

            // Frosted luminous bar body
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.85f),
                        topColor,
                        topColor.copy(alpha = 0.20f)
                    ),
                    startY = y,
                    endY = maxH
                ),
                topLeft = Offset(x, y),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

/**
 * Tactile Studio Rotary Glass Knob supporting vertical drag gestures with luminous arc meter
 * and JetBrains Mono value readout.
 */
@Composable
fun LiquidRotaryKnob(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    formattedValue: String,
    accentColor: Color,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    knobSize: Dp = 74.dp,
    testTagName: String = ""
) {
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val normalized = ((value - valueRange.start) / span).coerceIn(0f, 1f)

    Column(
        modifier = modifier
            .then(if (testTagName.isNotEmpty()) Modifier.testTag(testTagName) else Modifier),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(knobSize)
                .pointerInput(valueRange) {
                    detectVerticalDragGestures { _, dragAmount ->
                        val delta = (-dragAmount / 240f) * span
                        val next = (value + delta).coerceIn(valueRange.start, valueRange.endInclusive)
                        onValueChange(next)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeW = 5.dp.toPx()
                val inset = strokeW
                val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
                val startAngle = 135f
                val maxSweep = 270f

                // Track ring
                drawArc(
                    color = Color.White.copy(alpha = 0.14f),
                    startAngle = startAngle,
                    sweepAngle = maxSweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )

                // Luminous active arc
                drawArc(
                    brush = Brush.sweepGradient(
                        listOf(accentColor, Color.White, accentColor)
                    ),
                    startAngle = startAngle,
                    sweepAngle = maxSweep * normalized,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )

                // Glass dial cap
                val center = Offset(size.width / 2f, size.height / 2f)
                val capR = size.minDimension * 0.34f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.24f),
                            Color(0xFF0E1832).copy(alpha = 0.90f)
                        ),
                        center = Offset(center.x - capR * 0.28f, center.y - capR * 0.28f),
                        radius = capR * 1.4f
                    ),
                    radius = capR,
                    center = center
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.35f),
                    radius = capR,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )

                // Specular pointer indicator dot
                val angleRad = Math.toRadians((startAngle + maxSweep * normalized).toDouble())
                val dotR = capR * 0.65f
                val dotPos = Offset(
                    x = center.x + (cos(angleRad) * dotR).toFloat(),
                    y = center.y + (sin(angleRad) * dotR).toFloat()
                )
                drawCircle(
                    color = accentColor,
                    radius = 3.2.dp.toPx(),
                    center = dotPos
                )
            }
            Text(
                text = formattedValue,
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = CrystalWhite
            )
        }
        Spacer(modifier = Modifier.height(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MistSilver,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Floating Liquid Glass Navigation Dock respecting WindowInsets.navigationBars.
 */
@Composable
fun LiquidFloatingDock(
    selectedTab: AuralisTab,
    onSelectTab: (AuralisTab) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassCard(
            cornerRadius = 32.dp,
            accentColor = accentColor,
            frostIntensity = 0.85f,
            glowIntensity = 0.92f,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AuralisTab.entries.forEach { tab ->
                    val isSelected = tab == selectedTab
                    val icon = when (tab) {
                        AuralisTab.PLAYER -> if (isSelected) Icons.Rounded.Headphones else Icons.Outlined.Headphones
                        AuralisTab.EQUALIZER -> if (isSelected) Icons.Rounded.GraphicEq else Icons.Outlined.GraphicEq
                        AuralisTab.REMIX -> if (isSelected) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome
                        AuralisTab.WIDGETS -> if (isSelected) Icons.Rounded.Widgets else Icons.Outlined.Widgets
                    }
                    val pillShape = RoundedCornerShape(24.dp)

                    Row(
                        modifier = Modifier
                            .testTag("nav_tab_${tab.name.lowercase()}")
                            .minimumInteractiveComponentSize()
                            .clip(pillShape)
                            .then(
                                if (isSelected) {
                                    Modifier
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(
                                                    accentColor.copy(alpha = 0.30f),
                                                    PrismViolet.copy(alpha = 0.24f)
                                                )
                                            )
                                        )
                                        .border(
                                            width = 1.dp,
                                            brush = Brush.linearGradient(
                                                listOf(
                                                    Color.White.copy(alpha = 0.60f),
                                                    accentColor.copy(alpha = 0.45f)
                                                )
                                            ),
                                            shape = pillShape
                                        )
                                } else {
                                    Modifier
                                }
                            )
                            .clickable { onSelectTab(tab) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = tab.label,
                            tint = if (isSelected) CrystalWhite else MistSilver,
                            modifier = Modifier.size(21.dp)
                        )
                        if (isSelected) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = CrystalWhite,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

fun formatTimeMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val min = totalSec / 60L
    val sec = totalSec % 60L
    return "%d:%02d".format(min, sec)
}
