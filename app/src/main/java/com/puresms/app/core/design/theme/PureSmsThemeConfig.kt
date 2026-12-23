package com.puresms.app.core.design.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.font.FontFamily

@Immutable
data class PureSmsThemeConfig(
    val mode: ThemeMode = ThemeMode.SYSTEM,
    val lightPalette: PureSmsColorScheme = PureSmsThemeDefaults.lightColors,
    val darkPalette: PureSmsColorScheme = PureSmsThemeDefaults.darkColors,
    val amoledPalette: PureSmsColorScheme = PureSmsThemeDefaults.amoledColors,
    val customPalette: PureSmsColorScheme? = null,
    val accentArgb: Long? = null,
    val onAccentArgb: Long? = null,
    val fontFamily: FontFamily = FontFamily.Default,
    val fontFamilyKey: String = "system",
    val typographyScale: Float = 1f,
    val spacing: PureSmsSpacing = PureSmsSpacing(),
    val spacingScale: Float = 1f,
    val shapes: PureSmsShapeConfig = PureSmsShapeConfig(),
    val shapeScale: Float = 1f
) {
    init {
        require(typographyScale in 0.8f..1.4f)
        require(spacingScale in 0.75f..1.5f)
        require(shapeScale in 0.75f..1.5f)
    }
}
