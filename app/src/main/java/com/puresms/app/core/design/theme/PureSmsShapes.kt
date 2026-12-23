package com.puresms.app.core.design.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class PureSmsShapeConfig(
    val smallRadius: Dp = 8.dp,
    val mediumRadius: Dp = 14.dp,
    val largeRadius: Dp = 20.dp,
    val extraLargeRadius: Dp = 28.dp,
    val bubbleRadius: Dp = 20.dp
) {
    fun scaled(scale: Float) = copy(
        smallRadius = smallRadius * scale,
        mediumRadius = mediumRadius * scale,
        largeRadius = largeRadius * scale,
        extraLargeRadius = extraLargeRadius * scale,
        bubbleRadius = bubbleRadius * scale
    )
}

@Immutable
data class PureSmsShapeTokens(
    val material: Shapes,
    val card: Shape,
    val conversationItem: Shape,
    val messageBubble: Shape,
    val dialog: Shape
)

fun PureSmsShapeConfig.toTokens() = PureSmsShapeTokens(
    material = Shapes(
        small = RoundedCornerShape(smallRadius),
        medium = RoundedCornerShape(mediumRadius),
        large = RoundedCornerShape(largeRadius),
        extraLarge = RoundedCornerShape(extraLargeRadius)
    ),
    card = RoundedCornerShape(largeRadius),
    conversationItem = RoundedCornerShape(largeRadius),
    messageBubble = RoundedCornerShape(bubbleRadius),
    dialog = RoundedCornerShape(extraLargeRadius)
)

val LocalPureSmsShapes = staticCompositionLocalOf { PureSmsShapeConfig().toTokens() }
