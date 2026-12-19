# Changelog

Semua perubahan penting TokiPlay dicatat di file ini.

## 2.2 — 19 Desember 2026

- Mode folder **Hanya folder ini** (include-only) di Setelan >
  Library, sebagai kebalikan mode kecualikan folder: library hanya
  menampilkan lagu dari folder terpilih. Folder terpilih mengalahkan
  deteksi rekaman otomatis; filter durasi minimum tetap berlaku.
  Pilihan ikut tersimpan di backup dan restore.
- Widget layar utama dirapikan: tombol play berbingkai aksen,
  ripple sentuh, dan label aksesibilitas.
- Chip pilihan, termasuk Durasi minimum, tidak lagi terpotong.
- Permukaan menu dan dialog dirapikan: sudut membulat, garis tepi
  halus, elevasi lembut, dan ripple aksen.
- Tombol **Cek pembaruan** di Setelan > Tentang: hanya berjalan
  saat diketuk, memeriksa rilis terbaru di GitHub, menampilkan
  versi terpasang dan versi terbaru, serta menawarkan membuka
  halaman Release bila ada yang lebih baru. Tidak ada cek otomatis
  di latar belakang.
- versionCode 17. Daftar izin sama seperti 2.1; memutar musik
  tetap offline, tanpa akun dan tanpa tracking.

## 2.1 — 18 Desember 2026

- Tema bawaan baru **Polos Logo**: logo jam dan tombol putar
  geometris berwarna teal-emas, digambar dengan kode Canvas tanpa
  gambar karakter.
- Layar izin lagu, stiker Now Playing, keadaan kosong, dan cover
  cadangan memakai logo Polos.
- Tema maskot sebelumnya dihapus dari pemilih tema beserta berkas
  gambarnya. Tema Sakura, Neon Tokyo, Teal Warung, Senja Koplo,
  Bambu Malam, dan Foto Sendiri tetap tersedia sebagai pilihan.
- Pengguna lama yang memakai tema maskot otomatis berpindah ke
  Polos Logo; pilihan tema lain tidak berubah.
- versionCode 16. Jalur pemutaran, gapless, dan Setelan tidak
  berubah.

## 2.0.1 — 18 Desember 2026

- Tombol antrean ganda di Now Playing dihapus; antrean dibuka dari
  tombol **Antrean** di baris utama.
- Gapless kini memasang ulang player berikutnya secara berkala
  selama lagu berjalan dan saklar menyala, sehingga jalur transisi
  yang terlewat tidak lagi membuat gapless berhenti bekerja sampai
  lagu berganti.
- Indikator **GAPLESS AKTIF** tampil di Now Playing hanya bila
  saklar menyala dan player berikutnya benar-benar sudah terpasang.
  Saklar tetap mati secara bawaan.
- Strip dekoratif di tepi kiri header Library, Now Playing, dan
  Full Screen dihapus.
- Batas: gapless menghapus jeda antar-player, bukan keheningan
  atau fade yang sudah ada di awal/akhir berkas audio.
- versionCode 15, 7 izin termasuk INTERNET untuk lirik online
  opt-in yang mati secara bawaan.

## 2.0 — 18 Desember 2026

- **Gapless** ditambahkan sebagai saklar opt-in di
  Setelan > Putaran > Suara lanjutan, mati secara bawaan. Saat
  mati, jalur pemutaran sama seperti versi 1.9.3.
- Saat menyala, lagu berikutnya disiapkan diam-diam dan dipasang
  melalui `setNextMediaPlayer`; framework Android memulai lagu
  berikutnya di akhir lagu yang berjalan.
- Shuffle direncanakan sejak awal agar lagu berikutnya dapat
  disiapkan. Mengganti shuffle, repeat, antrean, atau play-next
  merencanakan ulang lagu berikutnya. Repeat semua membungkus ke
  lagu pertama.
- Repeat satu lagu, A-B repeat aktif, dan sleep timer akhir lagu
  memakai transisi biasa karena `setNextMediaPlayer` tidak bekerja
  saat looping.
- Efek audio dipindahkan ke sesi lagu baru setelah transisi.
  Kecepatan dan pitch diterapkan setelah lagu baru berbunyi.
- Lagu berikutnya yang rusak atau gagal disiapkan dilewati sekali
  dengan pesan kesalahan yang jelas, tanpa mengganggu lagu yang
  sedang berjalan.
- Cadangan JSON ikut menyimpan saklar gapless; cadangan lama tanpa
  kunci tersebut tetap dapat dipulihkan.
- Batas: kemulusan transisi bergantung pada codec, berkas, dan
  perangkat. Berkas MP3 dengan padding encoder dapat tetap
  menyisakan celah kecil.
- Crossfade, ReplayGain, dan editor tag tidak termasuk versi ini.
- versionCode 14, 7 izin termasuk INTERNET untuk lirik online
  opt-in yang mati secara bawaan.

## 1.9.3 — 18 Desember 2026

- Layout Panel Manga diperbesar. Gambar mengisi panel dengan crop
  berfokus pada wajah atau karakter, termasuk untuk cover yang
  dimuat asinkron.
- Sleep timer dapat dibatalkan dengan aman pada hitung mundur
  terakhir tanpa meninggalkan volume teredam.
- Redaman volume akibat kehilangan fokus audio direset setelah
  kehilangan permanen.
- Cover asinkron tidak lagi menimpa cover lagu yang sedang
  ditampilkan saat berpindah lagu dengan cepat. Lagu tanpa album
  memakai kunci cache tersendiri.
- Nomor versi pada halaman Tentang, laporan bug, dan User-Agent
  lirik online kini dibaca dari paket aplikasi.
- Seek saat lagu disiapkan dibatasi ke durasi lagu.
- Slider volume mengikuti tombol volume fisik perangkat.
- Saklar Tampilan grid memperbarui library di latar belakang tanpa
  menggeser posisi Setelan.
- Mengetuk Lirik saat lirik masih dimuat menampilkan status
  pemuatan.
- versionCode 13, 7 izin termasuk INTERNET untuk lirik online
  opt-in yang mati secara bawaan.

## 1.9.2 — 18 Desember 2026

- Layout Panel Manga menjadi satu panel utuh: area gambar,
  stiker, garis pemisah, judul, artis, format, dan tombol favorit
  berada dalam satu bingkai.
- Gambar ditampilkan penuh tanpa crop pada versi ini, dan area
  gambar lebih tinggi dibanding versi 1.9.1.
- Layout Cincin Jam dan Visualizer Dominan tidak berubah.
- versionCode 12, 7 izin termasuk INTERNET untuk lirik online
  opt-in yang mati secara bawaan.

## 1.9.1 — 18 Desember 2026

- Tipografi diperkecil dan dibagi menjadi empat gaya font sistem:
  serif untuk judul, sans untuk menu dan library, mono untuk
  label dan angka, serta sans-condensed untuk chip dan tombol.
  Tidak ada font yang diunduh.
- Menu Setelan dibuat lebih ringkas dan lega dengan target sentuh
  minimal 48dp. Setelan tetap berupa halaman penuh.
- Tombol utama Now Playing dibuat sama rata, dan kartu Alat
  menampilkan status aktif A-B, Bookmark, dan Kecepatan.
- Bug posisi scroll Setelan yang kembali ke atas diperbaiki.
  Mengubah equalizer, saklar, chip, atau kontrol lain di Setelan
  tidak lagi menggeser posisi scroll.
- versionCode 11, 7 izin termasuk INTERNET untuk lirik online
  opt-in yang mati secara bawaan.

## 1.9 — 18 Desember 2026

- Setelan kembali menjadi halaman penuh yang dibuka dari tombol
  **Setelan** di header Library, Playlist, dan Favorit. Drawer
  geser dari versi 1.8 dihapus.
- Setelan dikelompokkan menjadi Tampilan, Putaran, Library, Lirik,
  Data, dan Tentang.
- Tombol Now Playing ditata ulang: Lirik, Full Screen, dan
  Antrean menjadi tombol utama; A-B, Bookmark, dan Kecepatan
  masuk kartu Alat dengan status aktif yang terlihat.
- versionCode 10, 7 izin termasuk INTERNET untuk lirik online
  opt-in yang mati secara bawaan.

## 1.8 — 18 Desember 2026

- Setelan menjadi drawer yang dapat dibuka dengan geser dari tepi
  kiri atau tombol menu di header.
- Pilihan bahasa dihapus; antarmuka memakai Bahasa Indonesia.
  Cadangan lama yang memuat kunci bahasa tetap dapat dipulihkan.
- Tema Foto Sendiri ditambahkan. Foto dipilih melalui pemilih
  sistem, disalin ke penyimpanan internal aplikasi dengan ukuran
  maksimal 1440px dan orientasi EXIF dihormati, lalu dipakai
  sebagai latar Library dan Now Playing. Foto tidak diunggah dan
  tidak masuk cadangan JSON.
- Pencarian lirik online ditambahkan sebagai fitur opt-in yang
  mati secara bawaan. Izin INTERNET hanya dipakai untuk fitur ini.
  Pencarian berjalan hanya setelah pengguna mengetuk tombol cari
  lirik online; hanya judul dan artis yang dikirim ke LRCLIB.
  Hasil yang dipilih pengguna disimpan di cache lokal.
- Batas: basis data LRCLIB berasal dari sumbangan komunitas,
  sehingga lagu lokal atau baru mungkin belum tersedia.
- Slider volume media, persentase, dan mute ditambahkan di Now
  Playing dan Full Screen.
- versionCode 9, total 7 izin.

## 1.7 — 18 Desember 2026

- Query MediaStore tidak lagi menyaring `IS_MUSIC`, sehingga
  berkas opus, ogg, midi, wav, dan format unduhan lain dapat
  tampil di library. Rekaman tetap disaring oleh detektor.
- Label format tampil di baris lagu, Now Playing, Full Screen, dan
  Detail lagu. Format yang tidak didukung codec perangkat
  menampilkan pesan kesalahan yang jelas.
- Dialog Lirik menyorot baris aktif dan bergeser otomatis. Scroll
  manual menahan auto-scroll selama 5 detik, dan baris lirik dapat
  diketuk untuk melompat ke bagian tersebut.
- Sumber lirik diperluas ke berkas `.lrc`, lirik tertanam MP3
  ID3 USLT/SYLT, FLAC/OGG/Opus `LYRICS`, M4A `©lyr`, dan berkas
  `.txt`. Lagu tanpa lirik menampilkan keadaan kosong; lirik tidak
  dibuat secara otomatis.
- Laporan Bug lokal ditambahkan di Setelan dan dapat disalin atau
  dibagikan melalui share sheet, tanpa server dan tanpa data
  pribadi otomatis.
- Mode Full Screen imersif menggantikan Mode Warung, dengan cover
  besar, lirik sebelum/saat/sesudah, progress gradien, dan kontrol
  minimal.
- Deteksi bahasa otomatis dan pilihan Indonesia/English
  ditambahkan pada versi ini. Sebagian teks penjelasan panjang
  tetap berbahasa Indonesia.
- Chip, kartu setelan, progress bar, dan ikon navigasi diperbarui
  dengan gaya visual yang lebih konsisten.
- versionCode 8, 6 izin tanpa INTERNET.

## 1.6 — 17 Desember 2026

- Karakter latar tema kini tetap terlihat pada mode terang dan
  mode otomatis terang, dengan penyesuaian warna dan scrim agar
  teks tetap terbaca.
- Mode otomatis membangun ulang tampilan saat tema gelap/terang
  sistem berubah.
- Cover cadangan, stiker Now Playing, thumbnail header, dan
  keadaan kosong mengikuti karakter tema aktif. Cover album asli
  tetap dipakai untuk lagu yang memilikinya.
- Chip sleep timer 15, 30, 45, dan 60 menit berbagi lebar layar
  secara merata dan tidak lagi terpotong.
- 6 izin tanpa INTERNET.

## 1.5 — 17 Desember 2026

- Setiap tema memiliki karakter latar orisinal di Library dan Now
  Playing: Sakura, Neon Tokyo, Teal Warung, Senja Koplo, Bambu
  Malam, dan tema maskot awal.
- Karakter berada di belakang konten dengan scrim adaptif untuk
  menjaga kontras teks.
- Saklar **Karakter latar tema** ditambahkan dan menyala secara
  bawaan.
- Thumbnail karakter tampil di header Library dan pratinjau tema.
  Mengganti tema langsung mengganti karakter latar.
- Aset karakter dikompresi ke 640×800; ukuran APK sekitar 1,2 MB.

## 1.4 — 17 Desember 2026

- Freeze saat membuka Setelan diperbaiki. Nilai awal saklar kini
  dipasang sebelum listener, sehingga membangun layar tidak lagi
  memicu pembangunan ulang berulang.
- Render layar memiliki pengaman anti-rekursi dan menampilkan
  pesan bila layar gagal dibangun.
- Filter library dan Setelan membaca preferensi sekali per daftar,
  bukan sekali per lagu.

## 1.3 — 17 Desember 2026

- Autoplay yang tidak diinginkan saat aplikasi dibuka kembali
  diperbaiki. Kecepatan dan pitch kini diterapkan setelah lagu
  benar-benar mulai berbunyi.
- Pemulihan sesi secara bawaan tetap pause. Opsi lanjut putar
  otomatis tersedia dan mati secara bawaan.
- Dua tema baru ditambahkan, Senja Koplo dan Bambu Malam, sehingga
  total menjadi enam tema.
- Layout Now Playing Cincin Jam, Panel Manga, dan Visualizer
  Dominan ditambahkan, beserta bentuk cover membulat, lingkaran,
  dan persegi serta kepadatan library ringkas, nyaman, dan lega.
- Deteksi rekaman dan voice note ditambahkan dan menyala secara
  bawaan. Berkas yang disembunyikan dapat dilihat beserta alasannya
  dan dikembalikan melalui pengecualian per folder.
- Posisi scroll library diingat.

## 1.2 — 17 Desember 2026

- Antrean, lagu, posisi, shuffle, dan repeat dipulihkan setelah
  aplikasi ditutup, dalam keadaan pause. Lagu yang sudah terhapus
  dilewati.
- Pemutaran pause saat headset dicabut, dengan opsi lanjut saat
  Bluetooth tersambung.
- Sleep timer akhir lagu dan setelah sejumlah lagu ditambahkan.
- Library mendukung pengecualian folder, filter durasi minimum,
  enam mode sortir, tab Baru dan Sering, serta tampilan grid/list.
- Lirik tertanam ID3 USLT/SYLT dan FLAC `LYRICS` didukung selain
  berkas `.lrc`.
- Kecepatan, pitch, A-B repeat, bookmark posisi, balance,
  virtualizer, dan reverb ditambahkan.
- Cadangan dan pemulihan JSON serta ekspor-impor `.m3u` melalui
  berkas pilihan pengguna ditambahkan.
- Aplikasi tetap offline tanpa izin INTERNET.

## 1.1 — 17 Desember 2026

- Bug tombol Next yang membuat lagu baru diam diperbaiki dengan
  memakai ulang satu `AudioFocusRequest` selama aplikasi berjalan.
- Status preparing dan playWhenReady ditambahkan agar menekan play
  saat lagu disiapkan tidak menimbulkan kesalahan.
- Listener player lama diabaikan, fokus audio tertunda dan
  kehilangan fokus sementara ditangani, dan MediaSession `onPlay`
  tidak lagi berperilaku sebagai toggle.

## 1.0 — 17 Desember 2026

- Rilis awal pemutar musik Android offline tanpa iklan, tanpa
  akun, dan tanpa izin INTERNET.
- Lagu dibaca dari penyimpanan perangkat melalui MediaStore.
  Favorit, playlist, tema, dan equalizer tersimpan lokal.
- Library Lagu, Album, Artis, dan Folder dengan pencarian dan
  Acak Semua.
- Now Playing dengan cincin jam, visualizer animasi, lirik karaoke
  dari berkas `.lrc` pendamping, mini player, gesture geser dan
  ketuk dua kali, playlist, favorit, dan antrean.
- Equalizer 5 band dengan preset Koplo dan bass boost, sleep
  timer fade out, empat tema, enam warna aksen, mode
  gelap/terang/otomatis, latar mengikuti cover, pemutaran latar
  belakang dengan notifikasi, widget, dan Mode Warung.
- Batas: visualizer adalah pola animasi mengikuti waktu putar,
  bukan analisis gelombang asli, karena API visualizer Android
  meminta izin mikrofon. Equalizer bergantung pada dukungan
  perangkat.
