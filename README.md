# DigiTV

Aplikasi Android TV untuk menonton channel dari playlist M3U atau layanan DigiTV internal. Antarmuka dioptimalkan untuk navigasi memakai remote TV.

## Screenshot

### Beranda

![Beranda DigiTV](docs/screenshots/home.png)

### Daftar channel

![Daftar channel DigiTV](docs/screenshots/channels.png)

### Pengaturan

![Pengaturan DigiTV](docs/screenshots/settings.png)

## Fitur

- Memuat channel dari playlist M3U melalui URL atau file lokal.
- Menampilkan panduan program (EPG) dari XMLTV.
- Menyimpan channel favorit dan channel tersembunyi.
- Mengatur kualitas video dan jeda buffer.
- Menyediakan mode sumber eksternal dan login layanan internal DigiTV.
- Mendukung navigasi remote TV dan integrasi Android TV.

## Kebutuhan

- Android Studio dengan dukungan Android Gradle Plugin 8.13.2.
- Android SDK Platform 36.
- JDK yang didukung oleh Android Gradle Plugin 8.13.2.

## Menjalankan proyek

1. Clone repository dan buka folder ini di Android Studio.
2. Pasang Android SDK Platform 36 saat diminta.
3. Jalankan konfigurasi `app` pada emulator Android TV atau perangkat Android TV.

Build debug dari terminal:

```bash
./gradlew assembleDebug
```

APK debug dibuat di `app/build/outputs/apk/debug/`.

## Pengaturan sumber

Pilih sumber channel di halaman **Pengaturan**:

- **Eksternal:** masukkan URL playlist M3U/M3U8 atau pilih file lokal. URL XMLTV dapat diisi untuk EPG.
- **Internal:** masukkan origin layanan, email, dan password akun DigiTV.

Kredensial layanan internal disimpan di penyimpanan privat aplikasi. Jangan commit kredensial, file `local.properties`, atau kunci signing.

## Catatan decoder FFmpeg

Ekstensi decoder FFmpeg Media3 tidak disertakan dalam repository. Dukungan AC3/EAC3/DTS memerlukan build decoder terpisah karena ketersediaan dan lisensi codec. Tanpa ekstensi itu, aplikasi memakai decoder yang tersedia pada perangkat.
