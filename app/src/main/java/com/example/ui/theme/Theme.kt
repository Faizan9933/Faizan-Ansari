package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LightColorScheme =
  lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = OnEmeraldPrimary,
    primaryContainer = MintContainer,
    onPrimaryContainer = OnMintContainer,
    secondary = SlateSecondary,
    onSecondary = OnSlateSecondary,
    secondaryContainer = SlateContainer,
    onSecondaryContainer = OnSlateContainer,
    tertiary = AmberTertiary,
    tertiaryContainer = AmberContainer,
    onTertiaryContainer = OnAmberContainer,
    error = CrimsonError,
    errorContainer = CrimsonContainer,
    onErrorContainer = OnCrimsonContainer,
    background = AlabasterBg,
    onBackground = InkOnSurface,
    surface = PureSurface,
    onSurface = InkOnSurface,
    surfaceVariant = SoftMintSurface,
    onSurfaceVariant = MutedOnSurface,
    outline = HairlineOutline,
    outlineVariant = HairlineOutline,
  )

private val DarkColorScheme =
  darkColorScheme(
    primary = BrightMintPrimary,
    onPrimary = OnBrightMint,
    primaryContainer = DarkMintContainer,
    onPrimaryContainer = MintContainer,
    secondary = SlateContainer,
    onSecondary = SlateSecondary,
    secondaryContainer = SlateSecondary,
    onSecondaryContainer = SlateContainer,
    tertiary = DarkAmberText,
    tertiaryContainer = DarkAmberContainer,
    onTertiaryContainer = DarkAmberText,
    error = DarkCrimsonText,
    errorContainer = DarkCrimsonContainer,
    onErrorContainer = DarkCrimsonText,
    background = DarkTealBg,
    onBackground = DarkOnSurface,
    surface = DarkCardSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkMutedOnSurface,
    outline = DarkOutline,
    outlineVariant = DarkOutline,
  )

val PharmacyShapes =
  Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
  )

@Composable
fun FaizanPharmacyTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit,
) {
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
  MaterialTheme(
    colorScheme = colorScheme,
    typography = AppTypography,
    shapes = PharmacyShapes,
    content = content,
  )
}
