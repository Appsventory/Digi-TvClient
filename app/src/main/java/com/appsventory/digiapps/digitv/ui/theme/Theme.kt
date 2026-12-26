package com.appsventory.digiapps.digitv.ui.theme

import androidx.compose.runtime.Composable
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun DigiTVTheme(
    accent: AccentTheme = AppColors.currentAccent,
    content: @Composable () -> Unit
) {
    if (AppColors.currentAccent != accent) {
        AppColors.currentAccent = accent
    }

    val scheme = darkColorScheme(
        primary = accent.primary,
        onPrimary = AppColors.TextPrimary,
        primaryContainer = accent.primaryDark,
        background = AppColors.Background,
        surface = AppColors.Surface,
        surfaceVariant = AppColors.SurfaceVariant,
        onBackground = AppColors.TextPrimary,
        onSurface = AppColors.TextPrimary,
        onSurfaceVariant = AppColors.TextSecondary,
        border = AppColors.Border
    )

    MaterialTheme(
        colorScheme = scheme,
        typography = Typography,
        content = content
    )
}
