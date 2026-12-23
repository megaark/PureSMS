package com.puresms.app.core.design.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

@Immutable
data class PureSmsColorScheme(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val background: Color,
    val onBackground: Color,
    val conversationBackground: Color,
    val surface: Color,
    val onSurface: Color,
    val surfaceVariant: Color,
    val onSurfaceVariant: Color,
    val outline: Color,
    val error: Color,
    val incomingMessageBubble: Color,
    val outgoingMessageBubble: Color,
    val onIncomingMessage: Color,
    val onOutgoingMessage: Color,
    val unreadIndicator: Color,
    val divider: Color,
    val navigationSelected: Color,
    val navigationUnselected: Color,
    val isDark: Boolean
) {
    fun hasAdequateTextContrast(): Boolean {
        fun readable(foreground: Color, background: Color): Boolean {
            val lighter = maxOf(foreground.luminance(), background.luminance())
            val darker = minOf(foreground.luminance(), background.luminance())
            return (lighter + 0.05f) / (darker + 0.05f) >= 4.5f
        }
        return readable(onPrimary, primary) && readable(onPrimaryContainer, primaryContainer) &&
            readable(onSecondary, secondary) && readable(onSecondaryContainer, secondaryContainer) &&
            readable(onBackground, background) && readable(onSurface, surface) &&
            readable(onSurfaceVariant, surfaceVariant) &&
            readable(onIncomingMessage, incomingMessageBubble) &&
            readable(onOutgoingMessage, outgoingMessageBubble) && readable(error, background)
    }

    fun toMaterialColorScheme(): ColorScheme = if (isDark) {
            darkColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                secondary = secondary,
                onSecondary = onSecondary,
                secondaryContainer = secondaryContainer,
                onSecondaryContainer = onSecondaryContainer,
                background = background,
                onBackground = onBackground,
                surface = surface,
                onSurface = onSurface,
                surfaceVariant = surfaceVariant,
                onSurfaceVariant = onSurfaceVariant,
                outline = outline,
                error = error
            )
        } else {
            lightColorScheme(
                primary = primary,
                onPrimary = onPrimary,
                primaryContainer = primaryContainer,
                onPrimaryContainer = onPrimaryContainer,
                secondary = secondary,
                onSecondary = onSecondary,
                secondaryContainer = secondaryContainer,
                onSecondaryContainer = onSecondaryContainer,
                background = background,
                onBackground = onBackground,
                surface = surface,
                onSurface = onSurface,
                surfaceVariant = surfaceVariant,
                onSurfaceVariant = onSurfaceVariant,
                outline = outline,
                error = error
            )
        }
}

val LocalPureSmsColors = staticCompositionLocalOf {
    PureSmsThemeDefaults.lightColors
}

val androidx.compose.material3.MaterialTheme.pureSmsColors: PureSmsColorScheme
    @Composable get() = LocalPureSmsColors.current
