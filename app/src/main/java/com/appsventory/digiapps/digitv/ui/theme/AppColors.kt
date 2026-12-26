package com.appsventory.digiapps.digitv.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/**
 * Accent themes remain user-selectable.
 * Neutrals are quiet graphite — craft stays in content & one accent moment.
 */
enum class AccentTheme(
    val id: String,
    val label: String,
    val primary: Color,
    val primaryDark: Color,
    val live: Color
) {
    RED(
        id = "red",
        label = "Merah",
        primary = Color(0xFFE50914),
        primaryDark = Color(0xFFB20710),
        live = Color(0xFFFF3344)
    ),
    BLUE(
        id = "blue",
        label = "Biru",
        primary = Color(0xFF1E88E5),
        primaryDark = Color(0xFF1565C0),
        live = Color(0xFF42A5F5)
    ),
    GREEN(
        id = "green",
        label = "Hijau",
        primary = Color(0xFF2E7D32),
        primaryDark = Color(0xFF1B5E20),
        live = Color(0xFF66BB6A)
    ),
    PURPLE(
        id = "purple",
        label = "Ungu",
        primary = Color(0xFF7B1FA2),
        primaryDark = Color(0xFF4A148C),
        live = Color(0xFFAB47BC)
    ),
    ORANGE(
        id = "orange",
        label = "Oranye",
        primary = Color(0xFFEF6C00),
        primaryDark = Color(0xFFE65100),
        live = Color(0xFFFF9800)
    ),
    TEAL(
        id = "teal",
        label = "Teal",
        primary = Color(0xFF00897B),
        primaryDark = Color(0xFF00695C),
        live = Color(0xFF26A69A)
    ),
    PINK(
        id = "pink",
        label = "Pink",
        primary = Color(0xFFD81B60),
        primaryDark = Color(0xFFAD1457),
        live = Color(0xFFEC407A)
    );

    companion object {
        val DEFAULT = RED
        fun fromId(id: String?): AccentTheme =
            entries.find { it.id.equals(id, ignoreCase = true) } ?: DEFAULT
    }
}

object AppColors {
    var currentAccent by mutableStateOf(AccentTheme.DEFAULT)

    // Accent
    val Primary get() = currentAccent.primary
    val PrimaryDark get() = currentAccent.primaryDark
    val Live get() = currentAccent.live

    // Quiet neutral ramp (graphite, slightly cool)
    val Background = Color(0xFF0A0C10)
    val Surface = Color(0xFF12151B)
    val SurfaceElevated = Color(0xFF1A1E26)
    val SurfaceFocus = Color(0xFF222833)
    val SurfaceVariant = Color(0xFF1C2028)
    val Border = Color(0xFF2A303C)
    val BorderSubtle = Color(0xFF1E232C)

    // Text roles (three only)
    val TextPrimary = Color(0xFFF2F4F8)
    val TextSecondary = Color(0xFF9BA3B0)
    val TextMuted = Color(0xFF6B7280)

    // Semantic (toned down)
    val OnlineGreen = Color(0xFF34C759)
    val FavoriteYellow = Color(0xFFFFC107)
    val Danger = Color(0xFFFF5A5A)

    // Focus
    val FocusRing get() = Primary
    val FocusRingOnAccent = Color.White

    // Overlay
    val Scrim = Color.Black.copy(alpha = 0.72f)
    val ScrimLight = Color.Black.copy(alpha = 0.45f)

    // Backward-compatible aliases
    val LiveRed get() = Live
    val DangerRed get() = Danger
}
