package com.puresms.app.core.design.theme

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PureSmsThemeSettingsCodecTest {
    @Test
    fun persistentSettingsRoundTrip() {
        val expected = PureSmsThemeDefaults.default.copy(
            mode = ThemeMode.AMOLED,
            customPalette = PureSmsThemeDefaults.amoledColors,
            accentArgb = 0xFF315FA8L,
            onAccentArgb = 0xFFFFFFFFL,
            fontFamily = FontFamily.Serif,
            fontFamilyKey = "serif",
            typographyScale = 1.2f,
            spacingScale = 1.1f,
            shapeScale = 1.25f,
            spacing = PureSmsSpacing(screenHorizontal = 22.dp, avatar = 52.dp),
            shapes = PureSmsShapeConfig(smallRadius = 10.dp, bubbleRadius = 24.dp)
        )

        assertEquals(expected, PureSmsThemeSettingsCodec.decode(PureSmsThemeSettingsCodec.encode(expected)))
    }

    @Test
    fun invalidSavedValuesFallBackToSafeDefaults() {
        val decoded = PureSmsThemeSettingsCodec.decode(mapOf(
            "mode" to "NOT_A_THEME",
            "accent" to "not-argb",
            "on_accent" to "-100",
            "custom_palette" to "broken",
            "font" to "unknown-font",
            "typography_scale" to "NaN",
            "spacing_scale" to "5.0",
            "shape_scale" to "Infinity",
            "spacing" to "4,broken",
            "shapes" to "1,2"
        ))

        assertEquals(PureSmsThemeDefaults.default, decoded)
        assertNull(decoded.customPalette)
    }

    @Test
    fun customPaletteWithInsufficientTextContrastIsDiscarded() {
        val lowContrastPalette = PureSmsThemeDefaults.lightColors.copy(
            onSurface = PureSmsThemeDefaults.lightColors.surface
        )
        val encoded = PureSmsThemeSettingsCodec.encode(
            PureSmsThemeDefaults.default.copy(customPalette = lowContrastPalette)
        )

        assertNull(PureSmsThemeSettingsCodec.decode(encoded).customPalette)
    }
}
