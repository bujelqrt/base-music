# MusicBase

Kerangka dasar aplikasi pemutar musik Android native (Kotlin + Jetpack Compose Material3 + Media3) untuk memutar file audio lokal dengan kontrol pemutaran di notifikasi dan layar kunci. Tanpa streaming, akun, atau fitur unduhan.

## Cara Build

### 1. Lewat GitHub Actions (disarankan jika mesin lokal tanpa Android SDK)

1. Push proyek ini ke repositori GitHub milikmu.
2. Workflow [`.github/workflows/build.yml`](.github/workflows/build.yml) otomatis berjalan pada setiap `push`, atau dapat dipicu manual dari tab **Actions -> Build Debug APK -> Run workflow**.
3. Setelah selesai, unduh artefak **`musicbase-debug-apk`** yang berisi `app-debug.apk`.
4. Jika build atau tes unit gagal, artefak **`musicbase-build-reports`** otomatis diunggah untuk pemeriksaan laporan.

### 2. Secara Lokal

Prasyarat:
- JDK 17 (Temurin atau setara)
- Android SDK dengan `platforms;android-37.2` dan `build-tools;37.0.0` (`ANDROID_HOME` terkonfigurasi)
- Gradle 9.6.0+

Jalankan di root proyek:

```bash
# Opsional: buat Gradle wrapper di mesin lokal yang sudah memiliki Gradle 9.6.0
gradle wrapper --gradle-version 9.6.0

# Jalankan tes unit dan bangun APK debug
gradle testDebugUnitTest assembleDebug
```

File APK hasil build berada di:
`app/build/outputs/apk/debug/app-debug.apk`

## Cara Memasang APK

### Lewat ADB (emulator atau HP dengan USB Debugging aktif)

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### Langsung di HP Android (tanpa kabel/ADB)

1. Salin `app-debug.apk` ke penyimpanan HP (lewat USB, cloud drive, atau transfer lokal).
2. Buka file APK lewat aplikasi File Manager di HP.
3. Jika Android meminta izin, aktifkan **Pasang aplikasi tidak dikenal** (*Install unknown apps*) untuk aplikasi File Manager tersebut, lalu lanjutkan pemasangan.

## Cara Mengganti Nama Aplikasi dan `applicationId`

Nama aplikasi, `applicationId`, dan `namespace` dikumpulkan di satu tempat di [`gradle.properties`](gradle.properties):

```properties
APP_NAME=MusicBase
APP_ID=com.example.musicbase
APP_NAMESPACE=com.example.musicbase
```

- Ubah `APP_NAME` untuk mengganti nama aplikasi di launcher dan UI.
- Ubah `APP_ID` untuk mengganti ID paket unik aplikasi di Android.
- Jika mengganti `APP_NAMESPACE`, sesuaikan juga import `R` (atau struktur paket `com.example.musicbase`) di dalam folder `app/src/main/java/`.

## Cara Menaruh File Musik untuk Pengujian

Aplikasi membaca audio lokal dari `MediaStore.Audio.Media` dengan filter `IS_MUSIC = 1`.

### Di Emulator Android

```bash
# Kirim file audio ke folder Music di emulator
adb push lagu-contoh.mp3 /sdcard/Music/

# Paksa MediaStore memindai file baru (atau buka ulang aplikasi lalu ketuk "Muat ulang")
adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE -d file:///sdcard/Music/lagu-contoh.mp3
```

Atau cukup tarik-lepas (*drag and drop*) file `.mp3`/`.flac`/`.m4a` langsung ke jendela Android Emulator (file masuk ke `/sdcard/Download/` dan biasanya otomatis dipindai MediaStore).

### Di HP Android Fisik

1. Salin file audio (`.mp3`, `.m4a`, `.ogg`, atau `.flac`) ke folder **`Music`** di penyimpanan internal HP.
2. Buka **MusicBase**, berikan izin akses audio (dan notifikasi di Android 13+), lalu ketuk **Muat ulang** bila daftar belum langsung muncul.
