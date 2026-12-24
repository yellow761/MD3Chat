package com.md3chat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(28.dp),
    enabled: Boolean = true,
    elevation: Dp = 8.dp,
): Modifier {
    if (!enabled) return this
    val scheme = MaterialTheme.colorScheme
    val fill = scheme.surfaceContainerHigh.copy(alpha = 0.68f)
    val glare = Brush.linearGradient(
        colors = listOf(
            scheme.surfaceBright.copy(alpha = 0.85f),
            scheme.surfaceBright.copy(alpha = 0.06f),
            scheme.scrim.copy(alpha = 0.30f),
        ),
        start = Offset.Zero,
        end = Offset.Infinite,
    )
    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            clip = false,
            ambientColor = scheme.primary.copy(alpha = 0.28f),
            spotColor = scheme.primary.copy(alpha = 0.28f),
        )
        .background(color = fill, shape = shape)
        .border(width = 1.dp, brush = glare, shape = shape)
}
