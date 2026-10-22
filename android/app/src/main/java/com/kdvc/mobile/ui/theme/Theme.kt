package com.kdvc.mobile.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** KDVC purple brand, used when dynamic color isn't available (Android < 12). */
private object Brand {
    val Primary = Color(0xFF4F378B)
    val PrimaryContainer = Color(0xFFEADDFF)
    val OnPrimaryContainer = Color(0xFF21005D)
    val PrimaryDark = Color(0xFFD0BCFF)
    val PrimaryContainerDark = Color(0xFF4F378B)
    val OnPrimaryContainerDark = Color(0xFFEADDFF)
}

private val LightColors = lightColorScheme(
    primary = Brand.Primary,
    onPrimary = Color.White,
    primaryContainer = Brand.PrimaryContainer,
    onPrimaryContainer = Brand.OnPrimaryContainer,
    secondaryContainer = Color(0xFFE8DEF8),
    onSecondaryContainer = Color(0xFF1D192B),
    background = Color(0xFFFEF7FF),
    onBackground = Color(0xFF1D1B20),
    surface = Color(0xFFFEF7FF),
    onSurface = Color(0xFF1D1B20),
    surfaceVariant = Color(0xFFE7E0EC),
    onSurfaceVariant = Color(0xFF49454F),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF7F2FA),
    surfaceContainer = Color(0xFFF3EDF7),
    surfaceContainerHigh = Color(0xFFECE6F0),
    surfaceContainerHighest = Color(0xFFE6E0E9),
    outline = Color(0xFF79747E),
    outlineVariant = Color(0xFFCAC4D0),
    error = Color(0xFFB3261E),
)

private val DarkColors = darkColorScheme(
    primary = Brand.PrimaryDark,
    onPrimary = Color(0xFF381E72),
    primaryContainer = Brand.PrimaryContainerDark,
    onPrimaryContainer = Brand.OnPrimaryContainerDark,
    secondaryContainer = Color(0xFF4A4458),
    onSecondaryContainer = Color(0xFFE8DEF8),
    background = Color(0xFF141218),
    onBackground = Color(0xFFE6E0E9),
    surface = Color(0xFF141218),
    onSurface = Color(0xFFE6E0E9),
    surfaceVariant = Color(0xFF49454F),
    onSurfaceVariant = Color(0xFFCAC4D0),
    surfaceContainerLowest = Color(0xFF0F0D13),
    surfaceContainerLow = Color(0xFF1D1B20),
    surfaceContainer = Color(0xFF211F26),
    surfaceContainerHigh = Color(0xFF2B2930),
    surfaceContainerHighest = Color(0xFF36343B),
    outline = Color(0xFF938F99),
    outlineVariant = Color(0xFF49454F),
    error = Color(0xFFF2B8B5),
)

/** Colors Material 3 doesn't have a slot for. */
@Immutable
data class ExtendedColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
)

private val LightExtended = ExtendedColors(
    success = Color(0xFF2E7D32),
    onSuccess = Color.White,
    successContainer = Color(0xFFD7F2D8),
    onSuccessContainer = Color(0xFF0B3D10),
)

private val DarkExtended = ExtendedColors(
    success = Color(0xFF8BD68F),
    onSuccess = Color(0xFF00390A),
    successContainer = Color(0xFF1E5222),
    onSuccessContainer = Color(0xFFD7F2D8),
)

private val LocalExtendedColors = staticCompositionLocalOf { LightExtended }

/** Spacing scale used across screens. */
object Spacing {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
}

/**
 * Theme-aware shortcuts. They read the current [MaterialTheme], so they follow
 * light/dark mode and dynamic color.
 */
object AppColors {
    val Primary: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primary
    val OnPrimary: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onPrimary
    val PrimaryContainer: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.primaryContainer
    val OnPrimaryContainer: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onPrimaryContainer
    val SecondaryContainer: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.secondaryContainer
    val OnSecondaryContainer: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSecondaryContainer
    val Background: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.background
    val OnBackground: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onBackground
    val Surface: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.surfaceContainerLow
    val OnSurface: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurface
    val OnSurfaceVariant: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.onSurfaceVariant
    val Outline: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.outlineVariant
    val Error: Color @Composable @ReadOnlyComposable get() = MaterialTheme.colorScheme.error
    val Success: Color @Composable @ReadOnlyComposable get() = LocalExtendedColors.current.success
    val OnSuccess: Color @Composable @ReadOnlyComposable get() = LocalExtendedColors.current.onSuccess
    val SuccessContainer: Color @Composable @ReadOnlyComposable get() = LocalExtendedColors.current.successContainer
    val OnSuccessContainer: Color @Composable @ReadOnlyComposable get() = LocalExtendedColors.current.onSuccessContainer
}

@Composable
fun KdvcTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    // Material You on Android 12+; brand colors elsewhere.
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme: ColorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    CompositionLocalProvider(LocalExtendedColors provides if (darkTheme) DarkExtended else LightExtended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = KdvcTypography,
            content = content,
        )
    }
}
