package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val BeatTheScrollDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = OnElectricCyan,
    primaryContainer = CyanContainer,
    onPrimaryContainer = OnCyanContainer,
    secondary = VibrantIndigo,
    onSecondary = OnVibrantIndigo,
    secondaryContainer = IndigoContainer,
    onSecondaryContainer = OnIndigoContainer,
    tertiary = EmeraldAccent,
    onTertiary = OnEmerald,
    tertiaryContainer = EmeraldContainer,
    onTertiaryContainer = OnEmeraldContainer,
    error = ErrorCoral,
    onError = OnErrorCoral,
    errorContainer = ErrorContainerCoral,
    onErrorContainer = OnErrorContainerCoral,
    background = SlateNavyDeep,
    onBackground = OnSurfaceLight,
    surface = SlateNavyDeep,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantSlate,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineSlate,
    outlineVariant = OutlineVariantSlate,
    surfaceDim = SlateNavyDim,
    surfaceBright = SlateNavyBright,
    surfaceContainerLowest = SlateNavyDim,
    surfaceContainerLow = SlateNavyLow,
    surfaceContainer = SlateNavyContainer,
    surfaceContainerHigh = SlateNavyHigh,
    surfaceContainerHighest = SlateNavyBright,
)

@Immutable
data class ExtendedColors(
    val amber: Color = AmberAccent,
    val onAmber: Color = OnAmber,
    val amberContainer: Color = AmberContainer,
    val onAmberContainer: Color = OnAmberContainer,
)

val LocalExtendedColors = staticCompositionLocalOf { ExtendedColors() }

val BeatTheScrollShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun BeatTheScrollTheme(
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(LocalExtendedColors provides ExtendedColors()) {
        MaterialTheme(
            colorScheme = BeatTheScrollDarkColorScheme,
            typography = BeatTheScrollTypography,
            shapes = BeatTheScrollShapes,
            content = content,
        )
    }
}
