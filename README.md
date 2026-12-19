# TokiPlay

**Pemutar musik Android ringan, offline, tanpa iklan dan tanpa akun.**

TokiPlay memutar lagu yang sudah ada di HP kamu, bukan layanan
streaming. Library dibaca dari penyimpanan perangkat lewat MediaStore,
favorit, playlist, tema, dan equalizer tersimpan lokal di HP.
Aplikasi ini dibuat untuk semua orang yang cuma mau mendengarkan
koleksi lagunya sendiri tanpa diganggu iklan, login, atau langganan.

Versi rilis saat ini: **2.2**, terkonfirmasi berjalan baik di
Redmi Note 9 Pro (Android 12) milik pengembang.

## Fitur

- **Offline secara bawaan.** Tanpa iklan, tanpa akun, tanpa analytics.
  Fitur online hanya dua, keduanya atas ketukan pengguna sendiri:
  pencarian lirik opt-in (mati secara bawaan) dan tombol
  "Cek pembaruan" manual di Tentang. Tidak ada cek otomatis.
- **Library lengkap:** Lagu, Album, Artis, Folder, pencarian,
  Acak Semua, tab Baru dan Sering, sortir, grid/list, filter durasi
  minimum, mode folder kecualikan/hanya-folder-ini, dan penyembunyian rekaman serta voice note secara otomatis.
- **Now Playing** dengan tiga layout (Cincin Jam, Panel Manga,
  Visualizer Dominan), bentuk cover membulat/lingkaran/persegi,
  antrean, favorit, A-B repeat, bookmark posisi, kecepatan dan pitch.
- **Gapless opsional** (baru di 2.0): saklar di Setelan > Putaran,
  **mati secara bawaan**. Saat menyala, lagu berikutnya disiapkan
  diam-diam supaya transisi antar lagu tanpa jeda buatan, lengkap
  dengan indikator "GAPLESS AKTIF" di Now Playing. Catatan jujur:
  gapless menghapus jeda antar-player, bukan keheningan yang memang
  sudah ada di awal/akhir file MP3.
- **Lirik lokal:** file `.lrc` pendamping, lirik tertanam
  (MP3 ID3 USLT/SYLT, FLAC/OGG/Opus, M4A), dan file `.txt`,
  dengan sorotan baris aktif dan auto-scroll mengikuti lagu.
- **Lirik online opt-in:** saklar "Cari lirik online" di Setelan,
  **mati secara bawaan**. Saat mati, aplikasi tidak membuat koneksi
  apa pun. Saat menyala pun pencarian hanya jalan bila kamu mengetuk
  tombolnya pada lagu tanpa lirik, dan yang dikirim hanya judul dan
  artis lagu ke [LRCLIB](https://lrclib.net) (gratis, tanpa akun).
  Hasilnya disimpan ke cache lokal.
- **Tema:** bawaan Polos Logo (logo jam digambar kode, bersih tanpa
  gambar karakter), lima tema karakter opsional dengan karakter latar
  orisinal sendiri (Anime Sakura, Neon Tokyo,
  Teal Warung, Senja Koplo, Bambu Malam), enam warna aksen, mode
  gelap/terang/otomatis, latar mengikuti cover, dan **tema foto
  sendiri** dari galeri kamu. Foto tidak diunggah ke mana pun.
- **Equalizer 5 band** dengan preset (termasuk preset Koplo),
  bass boost, virtualizer, reverb, dan balance. Dukungan equalizer
  bergantung pada perangkat.
- **Sleep timer** dengan fade out: berdasarkan menit, akhir lagu,
  atau setelah sejumlah lagu.
- **Mode Full Screen** imersif dengan cover besar dan lirik berjalan.
- **Background playback**, notifikasi, kontrol headset/Bluetooth,
  dan widget.
- **Backup dan restore** playlist, favorit, dan pengaturan ke JSON,
  plus ekspor-impor playlist `.m3u`.
- **Ringan:** Kotlin native programatik, tanpa AndroidX/Media3,
  tanpa library iklan atau analytics. APK sekitar 1,2 MB.

Catatan jujur: visualizer adalah pola animasi mengikuti waktu putar,
bukan analisis gelombang asli, karena API visualizer Android meminta
izin mikrofon dan aplikasi ini sengaja tidak memintanya.

## Syarat

- Android 8.0 (API 26) atau lebih baru.
- Koleksi lagu di penyimpanan HP (MP3, FLAC, OGG/Opus, M4A, WAV, dan
  format lain yang codec-nya tersedia di perangkat).

## Cara build

Butuh JDK 17 dan Android SDK (compileSdk 34).

```bash
./gradlew assembleDebug
```

APK hasil build ada di `app/build/outputs/apk/debug/`.
Bisa juga dibuka sebagai proyek di Android Studio lalu Run.

Catatan: aset gambar karakter tema (file `.jpg` di
`app/src/main/res/drawable-nodpi/`) belum ikut terunggah di repo ini,
jadi build dari repo apa adanya belum akan berhasil sampai aset itu
ditambahkan. Kode sumbernya lengkap dan bisa dibaca serta dipelajari.

## Riwayat versi

Lihat [CHANGELOG.md](CHANGELOG.md).

## Tentang Mikumiteru

TokiPlay dibuat oleh Dapih, kreator di balik Mikumiteru, kanal lagu
orisinal Bahasa Indonesia.

- YouTube: https://www.youtube.com/@Mikumiteru
- TikTok: https://www.tiktok.com/@mikumiteru
- Instagram: https://www.instagram.com/dhazzelli
- Facebook: https://www.facebook.com/mikumiteruid
- Website: https://mikumiteru.nidjister.workers.dev

## Lisensi

Belum ada lisensi yang dipilih. Semua hak dilindungi undang-undang
(all rights reserved). Kode ini dibuka untuk dilihat dan dipelajari;
untuk penggunaan lain, hubungi pemilik lewat kanal di atas.
