package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ColorTokenPrimaryContainer = androidx.compose.ui.graphics.Color(0xFF132D46)
private val ColorTokenSecondaryContainer = androidx.compose.ui.graphics.Color(0xFF261C47)

private val AuralisDarkColorScheme = darkColorScheme(
    primary = PrismCyan,
    onPrimary = ObsidianVoid,
    primaryContainer = ColorTokenPrimaryContainer,
    onPrimaryContainer = CrystalWhite,
    secondary = PrismViolet,
    onSecondary = CrystalWhite,
    secondaryContainer = ColorTokenSecondaryContainer,
    onSecondaryContainer = CrystalWhite,
    tertiary = PrismRose,
    onTertiary = CrystalWhite,
    background = ObsidianVoid,
    onBackground = CrystalWhite,
    surface = ObsidianDeep,
    onSurface = CrystalWhite,
    surfaceVariant = ObsidianSurface,
    onSurfaceVariant = MistSilver,
    outline = GlassBorderSubtle,
    error = AlertCoral,
    onError = ObsidianVoid
)

@Composable
fun AuralisTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AuralisDarkColorScheme,
        typography = AuralisTypography,
        content = content
    )
}
