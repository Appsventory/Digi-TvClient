package com.appsventory.digiapps.digitv.ui.components

import androidx.compose.runtime.Composable

/**
 * Shown when no channels could be displayed. Picks the scene by cause: an account that is active but
 * has no channels yet, a connection problem, or an account that is not ready.
 */
@Composable
fun CatalogEmptyOverlay(
    message: String,
    isInternal: Boolean,
    accountStatus: String,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    animationsEnabled: Boolean = true
) {
    val active = accountStatus.contains("ACTIVE", ignoreCase = true) &&
        !accountStatus.contains("INACTIVE", ignoreCase = true)
    val offline = accountStatus.contains("NETWORK", ignoreCase = true) ||
        message.contains("tidak merespons", ignoreCase = true) ||
        message.contains("Gagal memuat", ignoreCase = true)

    val kind: SceneKind
    val eyebrow: String
    val title: String
    val description: String
    val nextStep: String
    when {
        offline -> {
            kind = SceneKind.OFFLINE
            eyebrow = "Tidak ada koneksi"
            title = "Digi tidak bisa terhubung"
            description = if (isInternal) {
                "Server tidak merespons. Pastikan TV terhubung ke internet dan server sedang menyala."
            } else {
                "Playlist tidak bisa dimuat. Pastikan TV terhubung ke internet dan alamat playlist benar."
            }
            nextStep = "Pilih Muat ulang untuk mencoba lagi, atau cek alamat server di Pengaturan."
        }
        active -> {
            kind = SceneKind.EMPTY
            eyebrow = "Katalog kosong"
            title = "Belum ada siaran di sini"
            description = if (isInternal) {
                "Akunmu aktif, tapi admin belum menambahkan channel untuk perangkat ini."
            } else {
                "Playlist berhasil dibuka, tetapi belum ada channel yang bisa ditampilkan."
            }
            nextStep = "Coba muat ulang sebentar lagi, atau minta admin menambahkan channel."
        }
        else -> {
            kind = SceneKind.PENDING
            eyebrow = "Belum siap"
            title = "Siaran belum bisa dimuat"
            description = "Status akun atau koneksi ke server belum memenuhi syarat untuk menampilkan channel."
            nextStep = "Periksa akun di Pengaturan, lalu pilih Muat ulang."
        }
    }
    StatusScene(
        kind = kind,
        eyebrow = eyebrow,
        title = title,
        message = description,
        nextStep = nextStep,
        detail = message.takeIf { it.isNotBlank() }?.let { "Detail: $it" },
        primaryLabel = "Muat ulang",
        onPrimary = onRetry,
        secondaryLabel = "Pengaturan",
        onSecondary = onOpenSettings,
        animationsEnabled = animationsEnabled
    )
}
