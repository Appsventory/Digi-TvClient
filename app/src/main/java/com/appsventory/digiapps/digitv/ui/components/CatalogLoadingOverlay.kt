package com.appsventory.digiapps.digitv.ui.components

import androidx.compose.runtime.Composable

@Composable
fun CatalogLoadingOverlay(isInternal: Boolean, animationsEnabled: Boolean = true) {
    StatusScene(
        kind = SceneKind.LOADING,
        eyebrow = "Sebentar ya",
        title = "Digi menyiapkan siaran",
        message = if (isInternal) {
            "Menghubungkan ke server dan memuat daftar channel…"
        } else {
            "Membuka playlist dan memuat daftar channel…"
        },
        showLoadingDots = true,
        animationsEnabled = animationsEnabled
    )
}
