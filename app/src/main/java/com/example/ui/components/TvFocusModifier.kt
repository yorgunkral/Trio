package com.example.ui.components

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * Shared vibrant Blue color for Android TV / Amazon Fire Stick remote focus rings,
 * active Settings switches, and value highlights as requested.
 */
val TrioRemoteBlue = Color(0xFF3B82F6)
val TrioRemoteBlueLight = Color(0xFF60A5FA)
val TrioRemoteBlueBg = Color(0xFF13223D)

/**
 * Adds a crisp D-pad / Fire Stick remote focus border highlight (Blue) and subtle scale-up
 * when navigated with a hardware remote control or keyboard.
 */
fun Modifier.tvFocusHighlight(
    shape: Shape = RoundedCornerShape(14.dp),
    interactionSource: MutableInteractionSource? = null
): Modifier = composed {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val isFocused by source.collectIsFocusedAsState()
    this
        .scale(if (isFocused) 1.015f else 1f)
        .border(
            width = if (isFocused) 2.5.dp else 0.dp,
            color = if (isFocused) TrioRemoteBlue else Color.Transparent,
            shape = shape
        )
}

/**
 * Clickable modifier with automatic Blue D-pad remote focus highlight for Phone, Tablet, Android TV, and Fire Stick.
 */
fun Modifier.tvClickable(
    shape: Shape = RoundedCornerShape(14.dp),
    enabled: Boolean = true,
    onClick: () -> Unit
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val isFocused by source.collectIsFocusedAsState()
    this
        .scale(if (isFocused) 1.015f else 1f)
        .border(
            width = if (isFocused) 2.5.dp else 0.dp,
            color = if (isFocused) TrioRemoteBlue else Color.Transparent,
            shape = shape
        )
        .clickable(
            interactionSource = source,
            indication = androidx.compose.material3.ripple(color = TrioRemoteBlue.copy(alpha = 0.3f)),
            enabled = enabled,
            onClick = onClick
        )
}
