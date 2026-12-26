package com.appsventory.digiapps.digitv.ui.components

import androidx.compose.runtime.Composable

enum class AccountStatusKind {
    PENDING,
    SUSPENDED,
    BLOCKED,
    REVOKED
}

data class AccountStatusPresentation(
    val kind: AccountStatusKind,
    val eyebrow: String,
    val title: String,
    val message: String,
    val nextStep: String
)

/** Friendly wording for every account state the server (or the live watcher) can report. */
fun accountStatusPresentation(status: String): AccountStatusPresentation? {
    val normalized = status.lowercase().replace("_", " ")
    return when {
        normalized.contains("revoked") || normalized.contains("dicabut") -> AccountStatusPresentation(
            kind = AccountStatusKind.REVOKED,
            eyebrow = "Perangkat dikeluarkan",
            title = "Sampai jumpa lagi!",
            message = "Admin mengeluarkan perangkat ini dari akun, jadi kamu keluar otomatis.",
            nextStep = "Buka Pengaturan lalu masuk lagi untuk menonton di perangkat ini."
        )
        normalized.contains("block") || normalized.contains("banned") ||
            normalized.contains("diblokir") -> AccountStatusPresentation(
            kind = AccountStatusKind.BLOCKED,
            eyebrow = "Akses ditutup",
            title = "Akunmu belum bisa menonton",
            message = "Admin menutup akses akun ini, jadi Digi belum bisa membuka siaran untuk saat ini.",
            nextStep = "Hubungi admin bila ini terasa keliru. Layar pulih otomatis bila akses dibuka lagi."
        )
        normalized.contains("suspend") || normalized.contains("ditangguhkan") ||
            normalized.contains("inactive") -> AccountStatusPresentation(
            kind = AccountStatusKind.SUSPENDED,
            eyebrow = "Akun dijeda",
            title = "Akunmu sedang istirahat",
            message = "Akun ini dijeda sementara oleh admin, jadi siaran berhenti dulu. Tenang, akunmu belum hilang kok.",
            nextStep = "Hubungi admin untuk mengaktifkannya lagi. Layar menyala sendiri setelah akun aktif."
        )
        normalized.contains("pending") || normalized.contains("panding") ||
            normalized.contains("menunggu") -> AccountStatusPresentation(
            kind = AccountStatusKind.PENDING,
            eyebrow = "Menunggu persetujuan",
            title = "Akunmu sedang disiapkan",
            message = "Admin akan segera memeriksa dan menyetujui akunmu. Sambil menunggu, Digi menjaga layar ini tetap hangat ya!",
            nextStep = "Layar ini terbuka otomatis begitu akun disetujui."
        )
        else -> null
    }
}

private fun AccountStatusKind.toScene(): SceneKind = when (this) {
    AccountStatusKind.PENDING -> SceneKind.PENDING
    AccountStatusKind.SUSPENDED -> SceneKind.SUSPENDED
    AccountStatusKind.BLOCKED -> SceneKind.BLOCKED
    AccountStatusKind.REVOKED -> SceneKind.REVOKED
}

@Composable
fun AccountStatusOverlay(
    status: String,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    animationsEnabled: Boolean = true
) {
    val presentation = accountStatusPresentation(status) ?: return
    val revoked = presentation.kind == AccountStatusKind.REVOKED
    StatusScene(
        kind = presentation.kind.toScene(),
        eyebrow = presentation.eyebrow,
        title = presentation.title,
        message = presentation.message,
        nextStep = presentation.nextStep,
        // A revoked device has nothing to re-check: the only way forward is signing in again.
        primaryLabel = if (revoked) "Buka Pengaturan" else "Cek sekarang",
        onPrimary = if (revoked) onOpenSettings else onRetry,
        secondaryLabel = if (revoked) null else "Pengaturan",
        onSecondary = if (revoked) null else onOpenSettings,
        animationsEnabled = animationsEnabled
    )
}
