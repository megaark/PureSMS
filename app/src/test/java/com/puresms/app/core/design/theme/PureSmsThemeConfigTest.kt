package com.puresms.app.core.design.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotEquals
import org.junit.Test

class PureSmsThemeConfigTest {
    @Test
    fun defaultsUseSystemThemeAndPureSmsLightPalette() {
        val config = PureSmsThemeDefaults.default

        assertEquals(ThemeMode.SYSTEM, config.mode)
        assertEquals(PureSmsThemeDefaults.lightColors, config.lightPalette)
        assertEquals("system", config.fontFamilyKey)
        assertEquals(1f, config.typographyScale)
        assertNull(config.customPalette)
    }

    @Test
    fun darkAndAmoledPalettesAreAvailableWithoutScreenChanges() {
        assertEquals(true, PureSmsThemeDefaults.darkColors.isDark)
        assertEquals(true, PureSmsThemeDefaults.amoledColors.isDark)
        assertEquals(
            PureSmsThemeDefaults.darkColors.onSurface,
            PureSmsThemeDefaults.amoledColors.onSurface
        )
        assertNotEquals(
            PureSmsThemeDefaults.darkColors.background,
            PureSmsThemeDefaults.amoledColors.background
        )
    }
}
