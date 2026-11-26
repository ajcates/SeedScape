package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.prefs.AppThemeMode

private val SeedscapeDarkColorScheme = darkColorScheme(
    primary = PrismIndigo,
    onPrimary = Color(0xFF0A0D24),
    primaryContainer = PrismIndigoContainer,
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = PrismCyan,
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF133A3A),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = PrismCoral,
    onTertiary = Color(0xFF3F071A),
    tertiaryContainer = PrismCoralContainer,
    onTertiaryContainer = Color(0xFFFFD6E0),
    background = StudioObsidian,
    onBackground = DarkOnSurface,
    surface = StudioSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = StudioSurfaceHigh,
    onSurfaceVariant = DarkOnSurfaceMuted,
    surfaceContainerLowest = StudioObsidian,
    surfaceContainerLow = StudioSurface,
    surfaceContainer = StudioSurfaceHigh,
    surfaceContainerHigh = StudioSurfaceHighest,
    surfaceContainerHighest = Color(0xFF2B324A),
    outline = StudioOutline,
    outlineVariant = StudioOutlineSubtle
)

private val SeedscapeLightColorScheme = lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = Color.White,
    primaryContainer = CobaltContainer,
    onPrimaryContainer = Color(0xFF111A59),
    secondary = TealSecondary,
    onSecondary = Color.White,
    secondaryContainer = TealContainer,
    onSecondaryContainer = Color(0xFF053330),
    tertiary = CoralTertiary,
    onTertiary = Color.White,
    tertiaryContainer = CoralContainer,
    onTertiaryContainer = Color(0xFF47081C),
    background = GalleryAlabaster,
    onBackground = LightOnSurface,
    surface = GallerySurface,
    onSurface = LightOnSurface,
    surfaceVariant = GallerySurfaceHigh,
    onSurfaceVariant = LightOnSurfaceMuted,
    outline = GalleryOutline,
    outlineVariant = Color(0xFFE6E3DA)
)

val SeedscapeShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SeedscapeTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> SeedscapeDarkColorScheme
        else -> SeedscapeLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SeedscapeTypography,
        shapes = SeedscapeShapes,
        content = content
    )
}
