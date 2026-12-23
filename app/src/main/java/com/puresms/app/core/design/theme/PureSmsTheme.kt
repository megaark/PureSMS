package com.puresms.app.core.design.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.Color
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.luminance

val LocalPureSmsThemeConfig = androidx.compose.runtime.staticCompositionLocalOf {
    PureSmsThemeDefaults.default
}

@Composable
@Suppress("DEPRECATION") // Needed for status-bar colors while the app targets pre-35 behavior.
fun PureSmsTheme(
    config: PureSmsThemeConfig = PureSmsThemeDefaults.default,
    content: @Composable () -> Unit
) {
    val useDark = when (config.mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val customPalette = config.customPalette?.takeIf(PureSmsColorScheme::hasAdequateTextContrast)
    val palette = when {
        customPalette != null -> customPalette
        config.mode == ThemeMode.AMOLED -> config.amoledPalette
        useDark -> config.darkPalette
        else -> config.lightPalette
    }
    val accent = config.accentArgb?.let { Color(it.toInt()) }
    val onAccent = config.onAccentArgb?.let { Color(it.toInt()) }
    val requestedOnAccent = onAccent ?: palette.onPrimary
    val readableOnAccent = if (accent == null || contrastRatio(requestedOnAccent, accent) >= 4.5f) {
        requestedOnAccent
    } else if (contrastRatio(Color.White, accent) >= contrastRatio(Color.Black, accent)) {
        Color.White
    } else Color.Black
    val themedPalette = if (accent == null) palette else palette.copy(
        primary = accent,
        onPrimary = readableOnAccent,
        outgoingMessageBubble = accent,
        onOutgoingMessage = readableOnAccent,
        unreadIndicator = accent,
        navigationSelected = accent
    )
    val shapes = config.shapes.scaled(config.shapeScale).toTokens()
    val spacing = config.spacing.scaled(config.spacingScale)
    val typography = createPureSmsTypography(config.fontFamily, config.typographyScale)
    val materialColors = themedPalette.toMaterialColorScheme()
    val view = LocalView.current

    SideEffect {
        if (!view.isInEditMode) {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                window.statusBarColor = materialColors.background.toArgb()
                window.navigationBarColor = materialColors.surface.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !themedPalette.isDark
                controller.isAppearanceLightNavigationBars = !themedPalette.isDark
            }
        }
    }

    CompositionLocalProvider(
        LocalPureSmsColors provides themedPalette,
        LocalPureSmsShapes provides shapes,
        LocalPureSmsSpacing provides spacing,
        LocalPureSmsTypography provides typography,
        LocalPureSmsThemeConfig provides config
    ) {
        MaterialTheme(
            colorScheme = materialColors,
            typography = typography.material,
            shapes = shapes.material,
            content = content
        )
    }
}

private fun contrastRatio(first: Color, second: Color): Float {
    val brighter = maxOf(first.luminance(), second.luminance())
    val darker = minOf(first.luminance(), second.luminance())
    return (brighter + 0.05f) / (darker + 0.05f)
}
