package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class RootxExtendedColors(
    val cardBorder: Color,
    val whatsappAccent: Color,
    val whatsappContainer: Color,
    val businessAccent: Color,
    val businessContainer: Color,
    val aiCyan: Color,
    val aiCyanContainer: Color,
    val incomingBubble: Color,
    val outgoingBubble: Color,
    val subtleDivider: Color,
    val softSurface: Color,
    val clayShadowDark: Color,
    val clayShadowLight: Color,
    val isDark: Boolean
)

private val LightExtendedColors = RootxExtendedColors(
    cardBorder = ClaySurfaceBorder,
    whatsappAccent = SignalEmeraldLight,
    whatsappContainer = SignalEmeraldLightContainer,
    businessAccent = BusinessAmberLight,
    businessContainer = BusinessAmberLightContainer,
    aiCyan = NeuralSapphire,
    aiCyanContainer = NeuralSapphireContainer,
    incomingBubble = ClayAiBubble,
    outgoingBubble = ClayUserBubble,
    subtleDivider = ClayDivider,
    softSurface = ClaySurfaceSoft,
    clayShadowDark = ClayShadowDark,
    clayShadowLight = ClayShadowLight,
    isDark = false
)

private val DarkExtendedColors = RootxExtendedColors(
    cardBorder = ObsidianBorder,
    whatsappAccent = SignalEmerald,
    whatsappContainer = SignalEmeraldContainer,
    businessAccent = BusinessAmber,
    businessContainer = BusinessAmberContainer,
    aiCyan = ElectricCyan,
    aiCyanContainer = ElectricCyanContainer,
    incomingBubble = ObsidianSurfaceHigh,
    outgoingBubble = SapphireDarkContainer,
    subtleDivider = Color(0xFF15243A),
    softSurface = ObsidianSurfaceHigh,
    clayShadowDark = Color(0xFF020408),
    clayShadowLight = Color(0xFF182A46),
    isDark = true
)

val LocalRootxColors = staticCompositionLocalOf { LightExtendedColors }

val RootxShapes = Shapes(
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp)
)

private val LightColorScheme = lightColorScheme(
    primary = NeuralSapphire,
    onPrimary = Color.White,
    primaryContainer = NeuralSapphireContainer,
    onPrimaryContainer = NeuralSapphireOnContainer,
    secondary = NeuralCyan,
    onSecondary = Color.White,
    secondaryContainer = NeuralCyanContainer,
    onSecondaryContainer = NeuralCyanOnContainer,
    tertiary = SignalEmeraldLight,
    onTertiary = Color.White,
    tertiaryContainer = SignalEmeraldLightContainer,
    onTertiaryContainer = Color(0xFF063D28),
    background = ClayBgTop,
    onBackground = PureInk,
    surface = ClaySurfaceWhite,
    onSurface = PureInk,
    surfaceVariant = ClaySurfaceSoft,
    onSurfaceVariant = PureInkMuted,
    surfaceContainerLowest = ClaySurfaceWhite,
    surfaceContainerLow = Color(0xFFF3F6FD),
    surfaceContainer = ClaySurfaceSoft,
    surfaceContainerHigh = ClaySurfaceHigh,
    surfaceContainerHighest = Color(0xFFDCE4F5),
    outline = Color(0xFFD5DEF2),
    outlineVariant = ClayDivider,
    error = DangerLight,
    onError = Color.White,
    errorContainer = DangerContainerLight,
    onErrorContainer = Color(0xFF7B1B34)
)

private val DarkColorScheme = darkColorScheme(
    primary = SapphireDark,
    onPrimary = Color(0xFF041C44),
    primaryContainer = SapphireDarkContainer,
    onPrimaryContainer = SapphireOnDarkContainer,
    secondary = ElectricCyan,
    onSecondary = Color(0xFF04202F),
    secondaryContainer = ObsidianSurfaceHighest,
    onSecondaryContainer = InkLight,
    tertiary = SignalEmerald,
    onTertiary = SignalEmeraldDark,
    tertiaryContainer = SignalEmeraldContainer,
    onTertiaryContainer = Color(0xFF7AF0B9),
    background = ObsidianBg,
    onBackground = InkLight,
    surface = ObsidianSurface,
    onSurface = InkLight,
    surfaceVariant = ObsidianSurfaceHigh,
    onSurfaceVariant = InkMutedDark,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceHigh,
    surfaceContainerHigh = ObsidianSurfaceHighest,
    surfaceContainerHighest = Color(0xFF213352),
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF14243A),
    error = DangerCoral,
    onError = Color(0xFF3A0714),
    errorContainer = DangerContainerDark,
    onErrorContainer = Color(0xFFFFB4C4)
)

object RootxTheme {
    val extended: RootxExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalRootxColors.current
}

@Composable
fun RootxWaAiTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(LocalRootxColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = RootxShapes,
            content = content
        )
    }
}
