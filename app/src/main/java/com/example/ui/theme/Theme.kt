package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val ColorMixDarkHigh = androidx.compose.ui.graphics.Color(0xFF25373D)

private val DarkColorScheme = darkColorScheme(
    primary = TealPrimaryDark,
    onPrimary = TealOnPrimaryDark,
    primaryContainer = TealPrimaryContainerDark,
    onPrimaryContainer = TealOnPrimaryContainerDark,
    secondary = SlateSecondaryDark,
    onSecondary = SlateOnSecondaryDark,
    secondaryContainer = SlateSecondaryContainerDark,
    onSecondaryContainer = SlateOnSecondaryContainerDark,
    tertiary = CoralEmergencyDark,
    onTertiary = CoralOnEmergencyDark,
    tertiaryContainer = CoralEmergencyContainerDark,
    onTertiaryContainer = CoralOnEmergencyContainerDark,
    error = CoralEmergencyDark,
    onError = CoralOnEmergencyDark,
    errorContainer = CoralEmergencyContainerDark,
    onErrorContainer = CoralOnEmergencyContainerDark,
    background = DeepSlateBackgroundDark,
    onBackground = CrispOnSurfaceDark,
    surface = DeepSlateSurfaceDark,
    onSurface = CrispOnSurfaceDark,
    surfaceVariant = DeepSlateSurfaceVariantDark,
    onSurfaceVariant = MutedOnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = DeepSlateSurfaceVariantDark,
    surfaceContainerLowest = DeepSlateBackgroundDark,
    surfaceContainerLow = DeepSlateSurfaceDark,
    surfaceContainer = DeepSlateSurfaceVariantDark,
    surfaceContainerHigh = ColorMixDarkHigh
)

private val LightColorScheme = lightColorScheme(
    primary = TealPrimary,
    onPrimary = TealOnPrimary,
    primaryContainer = TealPrimaryContainer,
    onPrimaryContainer = TealOnPrimaryContainer,
    secondary = SlateSecondary,
    onSecondary = SlateOnSecondary,
    secondaryContainer = SlateSecondaryContainer,
    onSecondaryContainer = SlateOnSecondaryContainer,
    tertiary = CoralEmergency,
    onTertiary = CoralOnEmergency,
    tertiaryContainer = CoralEmergencyContainer,
    onTertiaryContainer = CoralOnEmergencyContainer,
    error = CoralEmergency,
    onError = CoralOnEmergency,
    errorContainer = CoralEmergencyContainer,
    onErrorContainer = CoralOnEmergencyContainer,
    background = AlabasterBackground,
    onBackground = InkOnSurface,
    surface = AlabasterSurface,
    onSurface = InkOnSurface,
    surfaceVariant = SoftMintSurfaceVariant,
    onSurfaceVariant = MutedOnSurfaceVariant,
    outline = SubtleOutline,
    outlineVariant = SubtleOutlineVariant,
    surfaceContainerLowest = PureWhiteSurface,
    surfaceContainerLow = AlabasterBackground,
    surfaceContainer = SoftMintSurfaceVariant,
    surfaceContainerHigh = TealPrimaryContainer
)

@Composable
fun MediMapTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
