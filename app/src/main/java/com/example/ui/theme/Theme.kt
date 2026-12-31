package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightAtelierColorScheme = lightColorScheme(
    primary = CoutureRose,
    onPrimary = Color.White,
    primaryContainer = CoutureBlushContainer,
    onPrimaryContainer = OnCoutureBlush,
    secondary = ChampagneGold,
    onSecondary = Color.White,
    secondaryContainer = ChampagneContainer,
    onSecondaryContainer = OnChampagne,
    tertiary = TelemetrySage,
    onTertiary = Color.White,
    tertiaryContainer = TelemetrySageContainer,
    onTertiaryContainer = Color(0xFF143526),
    background = AtelierIvory,
    onBackground = VelvetEspresso,
    surface = AtelierSilkSurface,
    onSurface = VelvetEspresso,
    surfaceVariant = AtelierParchment,
    onSurfaceVariant = MutedPlumInk,
    surfaceContainerLowest = AtelierSilkSurface,
    surfaceContainerLow = Color(0xFFFDFBF9),
    surfaceContainer = AtelierParchment,
    surfaceContainerHigh = AtelierWarmVariant,
    surfaceContainerHighest = Color(0xFFE4D8CE),
    outline = HairlineOutline,
    outlineVariant = SoftOutlineVariant,
    error = CoutureError,
    onError = Color.White,
    errorContainer = CoutureErrorContainer,
    onErrorContainer = Color(0xFF4B0C14),
)

private val DarkAtelierColorScheme = darkColorScheme(
    primary = DarkRosePrimary,
    onPrimary = DarkOnRosePrimary,
    primaryContainer = DarkRoseContainer,
    onPrimaryContainer = Color(0xFFFFD9E0),
    secondary = DarkChampagne,
    onSecondary = DarkOnChampagne,
    secondaryContainer = DarkChampagneContainer,
    onSecondaryContainer = Color(0xFFFBE7CE),
    tertiary = Color(0xFF8CD0AE),
    onTertiary = Color(0xFF0A3824),
    tertiaryContainer = Color(0xFF1E5039),
    onTertiaryContainer = Color(0xFFD2F5E3),
    background = DarkVelvetBg,
    onBackground = DarkInk,
    surface = DarkVelvetSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkVelvetCard,
    onSurfaceVariant = DarkMutedInk,
    surfaceContainerLowest = Color(0xFF140E10),
    surfaceContainerLow = DarkVelvetSurface,
    surfaceContainer = DarkVelvetCard,
    surfaceContainerHigh = DarkVelvetVariant,
    surfaceContainerHighest = Color(0xFF47373E),
    outline = DarkOutline,
    outlineVariant = Color(0xFF3E2F35),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

val BlossomShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun BlossomTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkAtelierColorScheme else LightAtelierColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = BlossomTypography,
        shapes = BlossomShapes,
        content = content
    )
}
