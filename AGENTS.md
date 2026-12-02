# Aturan proyek: base aplikasi pemutar musik Android (Kotlin)
- Bahasa: tulis laporan dalam Bahasa Indonesia, singkat. Teks di aplikasi juga Bahasa Indonesia (strings.xml).
- Ruang lingkup: hanya ubah isi folder ini. Jangan sentuh ~/buzzle-web, ~/buzzle-api, pm2, atau Caddy.
- Sumber daya: server kecil (RAM 1GB, disk terbatas). Jika RAM total < 4GB, sisa disk < 8GB, atau Android SDK belum ada, JANGAN memasang Android SDK atau Gradle cache di mesin ini; tulis kode saja dan build lewat GitHub Actions.
- Dependensi: hanya yang disebut di prompt tugas. Jangan tambah library lain tanpa izin. Jangan memakai versi dari ingatan: cek versi stabil terbaru di sumber resmi dan pastikan kompatibel.
- Keamanan: jangan simpan secret, keystore, atau token di repo. Jangan menambah izin Android yang tidak dipakai. Jangan push ke remote mana pun.
- Bukti: jangan menyatakan selesai tanpa menampilkan hasil perintah verifikasi. Jika kode belum pernah dikompilasi, katakan dengan jelas.
- Terminal: tampilkan perintah sebelum menjalankannya; hindari rm -rf di luar folder ini.
