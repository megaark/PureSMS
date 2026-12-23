package com.puresms.app.core.design.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable

@Immutable
data class PureSmsSpacing(
    val xSmall: Dp = 4.dp,
    val small: Dp = 8.dp,
    val medium: Dp = 12.dp,
    val regular: Dp = 16.dp,
    val large: Dp = 20.dp,
    val xLarge: Dp = 24.dp,
    val xxLarge: Dp = 32.dp,
    val screenHorizontal: Dp = 18.dp,
    val iconSmall: Dp = 16.dp,
    val iconMedium: Dp = 22.dp,
    val iconLarge: Dp = 56.dp,
    val avatar: Dp = 48.dp
) {
    fun scaled(scale: Float) = copy(
        xSmall = xSmall * scale,
        small = small * scale,
        medium = medium * scale,
        regular = regular * scale,
        large = large * scale,
        xLarge = xLarge * scale,
        xxLarge = xxLarge * scale,
        screenHorizontal = screenHorizontal * scale,
        iconSmall = iconSmall * scale,
        iconMedium = iconMedium * scale,
        iconLarge = iconLarge * scale,
        avatar = avatar * scale
    )
}

val LocalPureSmsSpacing = staticCompositionLocalOf { PureSmsSpacing() }

val MaterialTheme.pureSmsSpacing: PureSmsSpacing
    @Composable get() = LocalPureSmsSpacing.current
