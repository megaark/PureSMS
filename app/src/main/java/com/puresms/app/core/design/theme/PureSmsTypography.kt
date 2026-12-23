package com.puresms.app.core.design.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily

@Immutable
data class PureSmsTypography(
    val material: Typography,
    val message: TextStyle,
    val timestamp: TextStyle,
    val caption: TextStyle
)

fun createPureSmsTypography(
    fontFamily: FontFamily,
    scale: Float
): PureSmsTypography {
    val base = Typography()
    fun TextStyle.adjust() = copy(
        fontFamily = fontFamily,
        fontSize = fontSize * scale,
        lineHeight = lineHeight * scale
    )

    val material = Typography(
        displayLarge = base.displayLarge.adjust(),
        displayMedium = base.displayMedium.adjust(),
        displaySmall = base.displaySmall.adjust(),
        headlineLarge = base.headlineLarge.adjust(),
        headlineMedium = base.headlineMedium.adjust(),
        headlineSmall = base.headlineSmall.adjust(),
        titleLarge = base.titleLarge.adjust(),
        titleMedium = base.titleMedium.adjust(),
        titleSmall = base.titleSmall.adjust(),
        bodyLarge = base.bodyLarge.adjust(),
        bodyMedium = base.bodyMedium.adjust(),
        bodySmall = base.bodySmall.adjust(),
        labelLarge = base.labelLarge.adjust(),
        labelMedium = base.labelMedium.adjust(),
        labelSmall = base.labelSmall.adjust()
    )
    return PureSmsTypography(
        material = material,
        message = material.bodyLarge,
        timestamp = material.labelSmall,
        caption = material.bodySmall
    )
}

val LocalPureSmsTypography = staticCompositionLocalOf {
    createPureSmsTypography(FontFamily.Default, 1f)
}

val MaterialTheme.pureSmsTypography: PureSmsTypography
    @Composable get() = LocalPureSmsTypography.current
