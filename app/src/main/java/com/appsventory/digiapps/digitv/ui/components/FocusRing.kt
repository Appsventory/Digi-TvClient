package com.appsventory.digiapps.digitv.ui.components

import androidx.compose.foundation.border
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.appsventory.digiapps.digitv.ui.theme.AppColors

/**
 * Quiet, deliberate focus ring for 10-foot UI.
 * Prefer white or primary depending on surface; never glow.
 */
fun Modifier.focusRing(
    shape: Shape,
    color: Color = AppColors.FocusRing,
    width: Dp = 2.5.dp
): Modifier = composed {
    var isFocused by remember { mutableStateOf(false) }
    this
        .onFocusChanged { isFocused = it.isFocused }
        .border(
            width = if (isFocused) width else 0.dp,
            color = if (isFocused) color else Color.Transparent,
            shape = shape
        )
}
