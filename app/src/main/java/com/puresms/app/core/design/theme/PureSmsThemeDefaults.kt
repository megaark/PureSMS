package com.puresms.app.core.design.theme

import androidx.compose.ui.graphics.Color

data class PureSmsAccentPreset(val label: String, val accentArgb: Long, val onAccentArgb: Long)

object PureSmsThemeDefaults {
    val accentPresets = listOf(
        PureSmsAccentPreset("Forest", 0xFF315C50L, 0xFFFFFFFFL),
        PureSmsAccentPreset("Blue", 0xFF315FA8L, 0xFFFFFFFFL),
        PureSmsAccentPreset("Plum", 0xFF6650A4L, 0xFFFFFFFFL),
        PureSmsAccentPreset("Berry", 0xFF9C4057L, 0xFFFFFFFFL),
        PureSmsAccentPreset("Amber", 0xFF8A4F00L, 0xFFFFFFFFL)
    )

    val lightColors = PureSmsColorScheme(
        primary = Color(0xFF315C50),
        onPrimary = Color.White,
        primaryContainer = Color(0xFFDCEAE3),
        onPrimaryContainer = Color(0xFF17211D),
        secondary = Color(0xFF789889),
        onSecondary = Color(0xFF17211D),
        secondaryContainer = Color(0xFFE5EEE9),
        onSecondaryContainer = Color(0xFF263B32),
        background = Color(0xFFF7F8F6),
        onBackground = Color(0xFF17211D),
        conversationBackground = Color(0xFFF7F8F6),
        surface = Color.White,
        onSurface = Color(0xFF17211D),
        surfaceVariant = Color(0xFFE9EFEB),
        onSurfaceVariant = Color(0xFF53645B),
        outline = Color(0xFF718078),
        error = Color(0xFFB3261E),
        incomingMessageBubble = Color(0xFFE9EFEB),
        outgoingMessageBubble = Color(0xFF315C50),
        onIncomingMessage = Color(0xFF17211D),
        onOutgoingMessage = Color.White,
        unreadIndicator = Color(0xFF315C50),
        divider = Color(0xFFD7E0DA),
        navigationSelected = Color(0xFF315C50),
        navigationUnselected = Color(0xFF53645B),
        isDark = false
    )

    val darkColors = PureSmsColorScheme(
        primary = Color(0xFFA5CBB9),
        onPrimary = Color(0xFF17382E),
        primaryContainer = Color(0xFF315C50),
        onPrimaryContainer = Color(0xFFE3F1E9),
        secondary = Color(0xFFAECBBB),
        onSecondary = Color(0xFF20372D),
        secondaryContainer = Color(0xFF364D42),
        onSecondaryContainer = Color(0xFFD8E8DE),
        background = Color(0xFF101713),
        onBackground = Color(0xFFE4ECE6),
        conversationBackground = Color(0xFF101713),
        surface = Color(0xFF151D18),
        onSurface = Color(0xFFE6EDE8),
        surfaceVariant = Color(0xFF303A33),
        onSurfaceVariant = Color(0xFFC1CBC4),
        outline = Color(0xFF89968E),
        error = Color(0xFFFFB4AB),
        incomingMessageBubble = Color(0xFF29352E),
        outgoingMessageBubble = Color(0xFF315C50),
        onIncomingMessage = Color(0xFFE6EDE8),
        onOutgoingMessage = Color.White,
        unreadIndicator = Color(0xFFA5CBB9),
        divider = Color(0xFF39433D),
        navigationSelected = Color(0xFFA5CBB9),
        navigationUnselected = Color(0xFFBEC8C1),
        isDark = true
    )

    val amoledColors = darkColors.copy(
        background = Color.Black,
        conversationBackground = Color.Black,
        surface = Color.Black,
        surfaceVariant = Color(0xFF171D19),
        incomingMessageBubble = Color(0xFF171D19),
        divider = Color(0xFF272E29)
    )

    val default = PureSmsThemeConfig()
}
