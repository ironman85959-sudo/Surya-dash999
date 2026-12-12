package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SuryaDarkColorScheme = darkColorScheme(
    primary = SuryaGold,
    onPrimary = ObsidianNight,
    primaryContainer = SandstoneWarm,
    onPrimaryContainer = SuryaGoldLight,
    secondary = ChandraCyan,
    onSecondary = ObsidianNight,
    secondaryContainer = SanctumSurfaceElevated,
    onSecondaryContainer = ChandraCyan,
    tertiary = ChandraViolet,
    onTertiary = TextPrimary,
    background = ObsidianNight,
    onBackground = TextPrimary,
    surface = SanctumSurface,
    onSurface = TextPrimary,
    surfaceVariant = SanctumSurfaceElevated,
    onSurfaceVariant = TextMuted,
    outline = OutlineSubtle,
    error = DangerCrimson,
    onError = TextPrimary
)

private val SuryaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun SuryaDashTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = SuryaDarkColorScheme,
        typography = SuryaTypography,
        shapes = SuryaShapes,
        content = content
    )
}
