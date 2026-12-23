package com.puresms.app.core.design.theme

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.themeSettingsDataStore by preferencesDataStore(name = "pure_sms_theme_settings")

interface PureSmsThemeSettingsStore {
    val settings: Flow<PureSmsThemeConfig>
    suspend fun save(config: PureSmsThemeConfig)
}

class DataStorePureSmsThemeSettingsStore(context: Context) : PureSmsThemeSettingsStore {
    private val dataStore = context.applicationContext.themeSettingsDataStore

    override val settings: Flow<PureSmsThemeConfig> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(androidx.datastore.preferences.core.emptyPreferences())
            else throw error
        }
        .map { preferences ->
            PureSmsThemeSettingsCodec.decode(preferences.asMap().mapKeys { it.key.name }
                .mapValues { it.value.toString() })
        }

    override suspend fun save(config: PureSmsThemeConfig) {
        val values = PureSmsThemeSettingsCodec.encode(config)
        dataStore.edit { preferences ->
            val themeKeys = setOf("mode", "accent", "on_accent", "custom_palette", "font", "typography_scale",
                "spacing_scale", "shape_scale", "spacing", "shapes")
            themeKeys.forEach { preferences.remove(stringPreferencesKey(it)) }
            values.forEach { (key, value) -> preferences[stringPreferencesKey(key)] = value }
        }
    }
}

/** Small, dependency-free codec so malformed saved preferences can be tested without Android storage. */
object PureSmsThemeSettingsCodec {
    fun encode(config: PureSmsThemeConfig): Map<String, String> = buildMap {
        put("mode", config.mode.name)
        config.accentArgb?.let { put("accent", it.toInt().toUInt().toString(16)) }
        config.onAccentArgb?.let { put("on_accent", it.toInt().toUInt().toString(16)) }
        config.customPalette?.let { put("custom_palette", encodePalette(it)) }
        put("font", validFontKey(config.fontFamilyKey))
        put("typography_scale", config.typographyScale.toString())
        put("spacing_scale", config.spacingScale.toString())
        put("shape_scale", config.shapeScale.toString())
        put("spacing", listOf(
            config.spacing.xSmall, config.spacing.small, config.spacing.medium, config.spacing.regular,
            config.spacing.large, config.spacing.xLarge, config.spacing.xxLarge, config.spacing.screenHorizontal,
            config.spacing.iconSmall, config.spacing.iconMedium, config.spacing.iconLarge, config.spacing.avatar
        ).joinToString(",") { it.value.toString() })
        put("shapes", listOf(
            config.shapes.smallRadius, config.shapes.mediumRadius, config.shapes.largeRadius,
            config.shapes.extraLargeRadius, config.shapes.bubbleRadius
        ).joinToString(",") { it.value.toString() })
    }

    fun decode(values: Map<String, String>): PureSmsThemeConfig {
        val defaults = PureSmsThemeDefaults.default
        val fontKey = values["font"]?.let(::validFontKey) ?: "system"
        return defaults.copy(
            mode = values["mode"]?.let { raw -> ThemeMode.entries.firstOrNull { it.name == raw } }
                ?: defaults.mode,
            accentArgb = values["accent"]?.toLongOrNull(16)?.takeIf { it in 0L..0xFFFF_FFFFL },
            onAccentArgb = values["on_accent"]?.toLongOrNull(16)?.takeIf { it in 0L..0xFFFF_FFFFL },
            customPalette = values["custom_palette"]?.let(::decodePalette)
                ?.takeIf(PureSmsColorScheme::hasAdequateTextContrast),
            fontFamily = fontFamilyFor(fontKey),
            fontFamilyKey = fontKey,
            typographyScale = values["typography_scale"]?.toFloatOrNull()
                ?.takeIf { it.isFinite() && it in 0.8f..1.4f } ?: defaults.typographyScale,
            spacingScale = values["spacing_scale"]?.toFloatOrNull()
                ?.takeIf { it.isFinite() && it in 0.75f..1.5f } ?: defaults.spacingScale,
            shapeScale = values["shape_scale"]?.toFloatOrNull()
                ?.takeIf { it.isFinite() && it in 0.75f..1.5f } ?: defaults.shapeScale,
            spacing = decodeFloats(values["spacing"], 12)?.let { v -> PureSmsSpacing(
                v[0].dp, v[1].dp, v[2].dp, v[3].dp, v[4].dp, v[5].dp, v[6].dp,
                v[7].dp, v[8].dp, v[9].dp, v[10].dp, v[11].dp
            ) } ?: defaults.spacing,
            shapes = decodeFloats(values["shapes"], 5)?.let { v -> PureSmsShapeConfig(
                v[0].dp, v[1].dp, v[2].dp, v[3].dp, v[4].dp
            ) } ?: defaults.shapes
        )
    }

    private fun encodePalette(palette: PureSmsColorScheme): String =
        (listOf(
            palette.primary, palette.onPrimary, palette.primaryContainer, palette.onPrimaryContainer,
            palette.secondary, palette.onSecondary, palette.secondaryContainer, palette.onSecondaryContainer,
            palette.background, palette.onBackground, palette.conversationBackground, palette.surface,
            palette.onSurface, palette.surfaceVariant, palette.onSurfaceVariant, palette.outline, palette.error,
            palette.incomingMessageBubble, palette.outgoingMessageBubble, palette.onIncomingMessage,
            palette.onOutgoingMessage, palette.unreadIndicator, palette.divider, palette.navigationSelected,
            palette.navigationUnselected
        ).map { it.toArgb().toUInt().toString(16).padStart(8, '0') } + palette.isDark.toString())
            .joinToString(",")

    private fun decodePalette(encoded: String): PureSmsColorScheme? = runCatching {
        val parts = encoded.split(',')
        require(parts.size == 26)
        val colors = parts.take(25).map { raw ->
            val argb = raw.toLongOrNull(16) ?: error("Invalid color")
            require(argb in 0L..0xFFFF_FFFFL)
            Color(argb.toInt())
        }
        val dark = parts[25].toBooleanStrict()
        PureSmsColorScheme(
            primary = colors[0], onPrimary = colors[1], primaryContainer = colors[2], onPrimaryContainer = colors[3],
            secondary = colors[4], onSecondary = colors[5], secondaryContainer = colors[6], onSecondaryContainer = colors[7],
            background = colors[8], onBackground = colors[9], conversationBackground = colors[10], surface = colors[11],
            onSurface = colors[12], surfaceVariant = colors[13], onSurfaceVariant = colors[14], outline = colors[15],
            error = colors[16], incomingMessageBubble = colors[17], outgoingMessageBubble = colors[18],
            onIncomingMessage = colors[19], onOutgoingMessage = colors[20], unreadIndicator = colors[21],
            divider = colors[22], navigationSelected = colors[23], navigationUnselected = colors[24], isDark = dark
        )
    }.getOrNull()

    private fun decodeFloats(value: String?, size: Int): List<Float>? = runCatching {
        val parts = value?.split(',') ?: error("Missing values")
        require(parts.size == size)
        parts.map { it.toFloat().also { number -> require(number.isFinite() && number in 0f..200f) } }
    }.getOrNull()

    private fun validFontKey(value: String) = value.takeIf { it in setOf("system", "sans", "serif", "monospace", "cursive") } ?: "system"

    private fun fontFamilyFor(key: String) = when (validFontKey(key)) {
        "sans" -> androidx.compose.ui.text.font.FontFamily.SansSerif
        "serif" -> androidx.compose.ui.text.font.FontFamily.Serif
        "monospace" -> androidx.compose.ui.text.font.FontFamily.Monospace
        "cursive" -> androidx.compose.ui.text.font.FontFamily.Cursive
        else -> androidx.compose.ui.text.font.FontFamily.Default
    }
}
