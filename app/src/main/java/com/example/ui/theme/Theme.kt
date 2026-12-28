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

private val DarkColorScheme =
  darkColorScheme(
    primary = AcousticMint,
    onPrimary = Color(0xFF04211A),
    primaryContainer = AcousticTealContainer,
    onPrimaryContainer = Color(0xFFA2F7E2),
    secondary = AcousticSky,
    onSecondary = Color(0xFF062534),
    secondaryContainer = AcousticSkyContainer,
    onSecondaryContainer = Color(0xFFC5EBFF),
    tertiary = AcousticAmber,
    onTertiary = Color(0xFF2B1A00),
    tertiaryContainer = AcousticAmberContainer,
    onTertiaryContainer = Color(0xFFFFDFA0),
    error = AcousticCoral,
    onError = Color(0xFF3A0710),
    errorContainer = AcousticCoralContainer,
    onErrorContainer = Color(0xFFFFCBD0),
    background = StudioBgDark,
    onBackground = StudioOnDark,
    surface = StudioSurfaceDark,
    onSurface = StudioOnDark,
    surfaceVariant = StudioSurfaceHighDark,
    onSurfaceVariant = StudioOnMutedDark,
    surfaceContainerLowest = StudioBgDark,
    surfaceContainerLow = StudioSurfaceDark,
    surfaceContainer = StudioSurfaceHighDark,
    surfaceContainerHigh = StudioSurfaceHighestDark,
    outline = StudioOutlineDark,
    outlineVariant = Color(0xFF1F343E)
  )

private val LightColorScheme =
  lightColorScheme(
    primary = AcousticMintDark,
    onPrimary = Color.White,
    primaryContainer = AcousticTealContainerLight,
    onPrimaryContainer = Color(0xFF003B2C),
    secondary = Color(0xFF0B6E99),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD0ECFA),
    onSecondaryContainer = Color(0xFF002A3D),
    tertiary = Color(0xFF9C6500),
    onTertiary = Color.White,
    tertiaryContainer = AcousticAmberContainerLight,
    onTertiaryContainer = Color(0xFF3A2400),
    error = Color(0xFFB4233C),
    onError = Color.White,
    errorContainer = Color(0xFFFFDCE1),
    onErrorContainer = Color(0xFF41000C),
    background = StudioBgLight,
    onBackground = StudioOnLight,
    surface = StudioSurfaceLight,
    onSurface = StudioOnLight,
    surfaceVariant = StudioSurfaceHighLight,
    onSurfaceVariant = StudioOnMutedLight,
    surfaceContainerLowest = StudioSurfaceLight,
    surfaceContainerLow = StudioBgLight,
    surfaceContainer = StudioSurfaceHighLight,
    surfaceContainerHigh = StudioSurfaceHighestLight,
    outline = StudioOutlineLight,
    outlineVariant = Color(0xFFD4E2E7)
  )

private val StudioShapes =
  Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
  )

@Composable
fun DualSpeakerTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  content: @Composable () -> Unit
) {
  // Keep intentional acoustic slate-teal palette across Android versions for brand consistency
  val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

  MaterialTheme(
    colorScheme = colorScheme,
    typography = Typography,
    shapes = StudioShapes,
    content = content
  )
}
