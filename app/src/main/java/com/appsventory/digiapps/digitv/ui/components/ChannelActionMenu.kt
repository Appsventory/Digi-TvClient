package com.appsventory.digiapps.digitv.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.appsventory.digiapps.digitv.Channel
import com.appsventory.digiapps.digitv.ui.theme.AppColors

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun ChannelActionMenu(
    channel: Channel,
    isFavorite: Boolean,
    readyToFocus: Boolean = true,
    onToggleFavorite: () -> Unit,
    onHideChannel: () -> Unit,
    onDismiss: () -> Unit
) {
    var confirmHide by remember { mutableStateOf(false) }
    val favoriteFocusRequester = remember { FocusRequester() }
    val confirmHideFocusRequester = remember { FocusRequester() }

    // isArmed cuma boleh true setelah tombol yang tadi ditahan buat munculin
    // menu ini BENERAN dilepas (readyToFocus, dikirim dari ChannelCard lewat
    // event key-up asli — bukan delay tebak-tebakan). Sebelum itu, klik di
    // opsi manapun sengaja diabaikan supaya sisa tekanan tombol lama gak
    // nyasar jadi klik di opsi yang baru kefokus.
    var isArmed by remember { mutableStateOf(false) }

    // 1 efek buat 2 kejadian: (a) menu ini baru kebuka & tombol lama udah
    // lepas (readyToFocus jadi true), (b) pindah balik dari popup konfirmasi
    // hapus ke menu utama (confirmHide jadi false). Dua-duanya sama-sama
    // butuh: fokusin opsi yang relevan + nyalain isArmed. Sebelumnya cabang
    // (b) ini gak di-handle sama sekali -> fokus kabur ke layar Home.
    LaunchedEffect(readyToFocus, confirmHide) {
        if (!readyToFocus) return@LaunchedEffect
        isArmed = false
        if (confirmHide) {
            confirmHideFocusRequester.requestFocus()
        } else {
            favoriteFocusRequester.requestFocus()
        }
        isArmed = true
    }

    BackHandler {
        if (confirmHide) confirmHide = false
        else onDismiss()
    }

    // pointerInput dipakai, BUKAN Modifier.clickable(): clickable() otomatis
    // nambahin node ini ke daftar target focusable, jadi scrim se-layar penuh
    // ini bisa "curi" fokus D-pad sebelum focusRequester di atas sempat pindah
    // ke opsi menu pertama -> itu akar bug "gak bisa milih opsi apapun".
    // pointerInput cuma nangkep tap sentuh/mouse buat dismiss, gak nambah
    // node focusable baru. Buat remote TV, dismiss tetap lewat BackHandler.
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.Scrim)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { currentOnDismiss() })
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(min = 360.dp, max = 520.dp)
                .background(color = AppColors.Surface, shape = RoundedCornerShape(16.dp))
                .border(1.dp, AppColors.BorderSubtle, RoundedCornerShape(16.dp))
                .padding(24.dp)
                .pointerInput(Unit) {}, // Konsumsi tap biar gak tembus ke scrim di belakang
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (!confirmHide) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(text = "Aksi Channel", color = AppColors.TextSecondary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
                    Spacer(modifier = Modifier.height(5.dp))
                    Text(text = channel.name, color = AppColors.TextPrimary, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                Spacer(modifier = Modifier.height(8.dp))
                MenuOption(
                    text = if (isFavorite) "★  Hapus dari Favorit" else "☆  Tambahkan ke Favorit", 
                    textColor = if (isFavorite) AppColors.FavoriteYellow else AppColors.TextPrimary, 
                    focusRequester = favoriteFocusRequester, 
                    onClick = { if (isArmed) { onToggleFavorite(); onDismiss() } }
                )
                MenuOption(
                    text = "Hapus Channel", 
                    textColor = AppColors.DangerRed, 
                    onClick = { if (isArmed) confirmHide = true }
                )
                MenuOption(
                    text = "Batal", 
                    textColor = AppColors.TextSecondary, 
                    onClick = onDismiss
                )
            } else {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(text = "Sembunyikan Channel?", color = AppColors.TextPrimary, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(text = "Channel ini akan disembunyikan dari semua daftar.", color = AppColors.TextSecondary, style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(modifier = Modifier.height(8.dp))
                MenuOption(
                    text = "Ya, Sembunyikan", 
                    textColor = AppColors.DangerRed, 
                    focusRequester = confirmHideFocusRequester, 
                    onClick = { if (isArmed) { onHideChannel(); onDismiss() } }
                )
                MenuOption(
                    text = "Batal", 
                    textColor = AppColors.TextSecondary, 
                    onClick = { if (isArmed) confirmHide = false }
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun MenuOption(text: String, textColor: Color = AppColors.TextPrimary, focusRequester: FocusRequester? = null, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    // PENTING: JANGAN gabung .focusable() eksplisit dengan .clickable() di
    // node yang sama. .clickable() SUDAH bikin dirinya sendiri focusable di
    // dalam. Kalau ditambah .focusable() lagi (kayak sebelumnya), ada 2 focus
    // node numpuk di 1 Box: requestFocus() nempel ke focusable eksplisit,
    // tapi clickable() nunggu fokus di NODE FOCUSABLE-NYA SENDIRI (beda node)
    // buat mau ngerespon Enter/OK. Makanya kelihatan kayak harus 2x tekan:
    // tekan ke-1 cuma mindahin fokus dari node eksplisit ke node internal
    // clickable (fokus keliatan "hilang" sebentar, gak ada highlight-nya),
    // baru tekan ke-2 yang beneran ke-detect clickable dan micu onClick.
    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 2.dp).then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier).onFocusChanged { focused = it.isFocused }.background(color = if (focused) AppColors.Primary else AppColors.SurfaceElevated, shape = RoundedCornerShape(10.dp)).clickable(onClick = onClick).padding(horizontal = 18.dp, vertical = 15.dp), contentAlignment = Alignment.CenterStart) {
        Text(text = text, color = if (focused) Color.White else textColor, style = MaterialTheme.typography.bodyLarge, fontWeight = if (focused) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1)
    }
}
