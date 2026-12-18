# TokiPlay 2.1

Changelog 2.1 (18 Des 2026): tema maskot dibuang, diganti Polos
Logo. Feedback pengguna pertama (Abbas): gambar karakter AI di
layar izin dan tema terasa cringe, minta gambar sendiri atau logo
saja. Keputusan Dapih: tema maskot/Anime Mikumiteru dihapus dari
pemilih tema, diganti Polos Logo sebagai tema bawaan install baru.
Logo jam+play geometris teal-emas digambar kode (Canvas), tanpa
gambar AI; layar izin lagu, stiker, dan cover cadangan memakai
logo itu. Tema Polos bersih tanpa lapisan gambar latar. Tema
karakter lain (Sakura, Neon Tokyo, Teal Warung, Senja Koplo,
Bambu Malam) dan Foto Sendiri tetap pilihan opsional. Indeks tema
0 tetap, jadi pengguna lama yang temanya maskot otomatis pindah
ke Polos Logo, tema lain tidak berubah. File char_mikumiteru.jpg,
mascot.jpg, mascot_face.jpg dibuang dari source. versionCode 16,
versionName 2.1. Jalur playback/gapless/Setelan tidak disentuh.

# TokiPlay 2.0.1

Changelog 2.0.1 (18 Des 2026): tiga laporan tes HP Dapih dari
screenshot v2.0: "Tombol antrean ada Dua say paling kanan atas,
gapless gak jalan, ada border garis2 ganggu di kiri".
1) Antrean dobel dibuang: ikon hamburger kanan atas Now Playing
dihapus (ia hanya membuka antrean, tidak ada menu lain yang
hilang), diganti spacer selebar tombol kiri supaya judul tetap
tengah. Antrean cukup tombol "Antrean" di baris utama v1.9.
2) Gapless tidak terasa jalan: saklar memang default mati dan
tidak ada tanda apa pun di Now Playing, jadi tidak bisa
dipastikan menyala/terpasang; selain itu pemasangan player
berikutnya hanya dipicu di titik tertentu (onPrepared, play,
promosi, saklar) dan ada jalur yang melewatkannya, mis. promosi
dari onCompletion sebelum player baru terdengar bunyi atau resume
dari jalur yang tidak memanggil arm, sekali terlewat tidak ada
yang memasang ulang sampai lagu berganti. Perbaikan: watchdog
di periodic Engine memasang ulang tiap 500 ms selama lagu bunyi
dan saklar menyala (armGapless no-op murah bila sudah terpasang,
tidak ada lagu berikutnya, atau lagu berikutnya terbukti rusak,
penjaga brokenNext mencegah coba-ulang tanpa henti), emit saat
terpasang, dan indikator pill "GAPLESS" di Now Playing yang
hanya tampil bila saklar menyala, terisi aksen + "GAPLESS AKTIF"
bila player berikutnya benar-benar sudah terpasang. Deskripsi
saklar di Setelan menyebut indikator ini. Saklar tetap default
mati sesuai desain 2.0. Batas jujur tetap: gapless menghapus
jeda antar-player, bukan keheningan/fade yang memang ada di
awal/akhir file MP3 (lagu AI hasil unduhan sering begitu), jadi
transisi sependek mungkin tetap menyisakan hening bawaan file.
3) Border garis-garis di kiri dibuang: strip sarung kotak-kotak
tepi kiri dihapus dari header Library, Now Playing, dan Full
Screen, class SarungStripView dibuang dari Views.kt.
Signer sama persis dengan 2.0 (SHA-256 identik), versionCode 15,
versionName 2.0.1, izin sama persis seperti 2.0 (7, termasuk
INTERNET opt-in lirik online default mati). Jalur bug Next,
autoplay, freeze/scroll Setelan, sleep timer, dan fitur lain
tidak disentuh selain watchdog gapless di atas. Rasa transisi
akhirnya hanya bisa dibuktikan di HP fisik Dapih. Repo GitHub
hanya setelah Dapih bilang cukup sempurna.

# TokiPlay 2.0

Changelog 2.0 (18 Des 2026): gapless sebagai fitur penutup
(Dapih: "Siap 2.0"). Satu fitur saja; crossfade, ReplayGain, dan
tag editor sengaja TIDAK masuk versi ini.
1) Saklar "Gapless" di Setelan > Putaran > Suara lanjutan,
default MATI. Mati = jalur putaran persis v1.9.3 (player
berikutnya tidak pernah disiapkan). Nilai awal saklar sebelum
listener (aturan freeze v1.4), mengubahnya tidak me-render ulang
Setelan (scroll tetap diam, aturan v1.9.1).
2) Menyala: dual-player resmi framework. Sesudah lagu sekarang
benar-benar bunyi, lagu berikutnya disiapkan diam-diam
(prepareAsync) lalu dipasang lewat setNextMediaPlayer; framework
yang men-start-nya di akhir lagu, aplikasi tidak pernah start()
player berikutnya sendiri. Promosi jadi player utama lewat
MEDIA_INFO_STARTED_AS_NEXT atau onCompletion player lama, mana
yang duluan, dijaga identitas supaya tidak dobel; player lama
dilepas, efek (EQ/bass/virtualizer/reverb) dipindah ke sesi
audio lagu baru, lalu lagu sesudahnya disiapkan lagi (rantai).
3) Hormati keadaan: shuffle direncanakan acak dari awal supaya
bisa disiapkan (ganti shuffle/repeat/antrean manual/play-next
merencanakan ulang); repeat semua membungkus ke lagu pertama;
repeat satu lagu, A-B aktif, dan sleep timer "akhir lagu ini"
memakai transisi biasa (setNextMediaPlayer tidak bekerja saat
looping); sleep timer per lagu dihitung di transisi; kecepatan/
pitch dipasang sesudah lagu baru bunyi, tidak disentuh saat
player disiapkan (bug autoplay v1.3); volume/balance/duck/fade
sleep timer diterapkan ke kedua player; satu AudioFocusRequest
seumur aplikasi tidak berubah (bug Next v1). Restore tetap
pause dan tidak menyiapkan gapless sebelum pengguna menekan
play, kecuali saklar opt-in autoplay lama menyala.
4) Lagu berikutnya rusak/gagal disiapkan: dicatat, lagu sekarang
tidak diganggu, transisi otomatis melompatinya sekali dengan
pesan format jujur yang sama seperti jalur error biasa. Tidak
crash, tidak autoplay di luar niat pengguna.
5) Backup JSON ikut membawa saklar gapless; backup lama tanpa
kunci itu tetap bisa di-restore (default mati).
Matriks regresi dari kode (bukan tes HP fisik): bug Next v1
lolos, autoplay v1.3 lolos, freeze Setelan v1.4 lolos, scroll
Setelan diam v1.9.1 lolos, sleep timer fade bisa dibatalkan
lolos, duck reset lolos, cover async ber-tag lolos, panel manga
besar + font empat suara tidak disentuh, format + pesan codec
lolos, lirik auto-scroll tidak disentuh, Full Screen tidak
disentuh, tema custom foto tidak disentuh, lirik online opt-in
default mati tidak disentuh, volume control tidak disentuh.
Batas jujur: kemulusan transisi akhir tergantung codec/file dan
perangkat (MP3 dengan padding encoder bisa tetap menyisakan
celah kecil); EQ pindah sesi sesaat sesudah transisi; kecepatan
bukan 100% diterapkan sesaat sesudah lagu baru bunyi. Semua itu
hanya bisa dibuktikan di HP fisik Dapih.
Signer sama v1-v1.9.3 (SHA-256 identik), versionCode 14,
versionName 2.0, izin sama persis seperti v1.9.3 (7, termasuk
INTERNET opt-in lirik online default mati). Repo GitHub hanya
setelah Dapih bilang cukup sempurna.

# TokiPlay 1.9.3

Changelog 1.9.3 (18 Des 2026): panel manga besar + audit krusial
sebelum 2.0 (disetujui Dapih "Gas v1.9.3 panel besar + audit
krusial"; laporan v1.9.2: panel manga terlalu kecil).
1) Panel Manga besar: FIT_CENTER v1.9.2 mengecilkan karakter
portrait. Sekarang gambar MENGISI panel dengan crop cerdas
FocalCropImageView (Views.kt): fokus digeser ke wajah/karakter
(portrait 0,60/0,30 karena karakter tema berdiri kanan-atas;
cover persegi/landscape 0,50/0,38 tengah-atas), matriks dihitung
ulang tiap bitmap/ukuran berubah termasuk cover async. Panel juga
lebih tinggi: padding kolom, visualizer manga 32->26dp, dan jarak
tombol/kartu Alat dipangkas khusus layout manga. Strip caption,
stiker TOKIPLAY, font empat suara, tombol utama, kartu Alat, dan
volume tetap. Layout Cincin Jam dan Visualizer Dominan tidak
berubah.
2) Audit krusial sebelum 2.0, dari kode (bukan tes HP fisik).
Lolos tanpa perubahan: bug Next v1 (satu AudioFocusRequest seumur
aplikasi, play saat prepare hanya mengubah niat, listener player
basi dijaga identitas), autoplay v1.3 (resume pause, saklar opt-in
default mati, speed/pitch pending sampai lagu bunyi, onPlay sistem
3 detik pertama restore diabaikan), freeze Setelan v1.4 (isChecked
awal sebelum listener di settingRow, guard render bersarang),
scroll Setelan v1.9.1 (restore sesudah layout, kontrol di-tempat),
sleep timer per lagu, resume antrean/posisi (lagu terhapus
dilewati, posisi hanya bila lagu masih ada), backup/restore JSON
dan .m3u (cocok path lalu id/nama file), laporan bug salin/bagikan,
format lagu + pesan codec jujur, lirik auto-scroll, Full Screen,
tema custom foto lokal, lirik online opt-in default mati (hanya
judul/artis ke LRCLIB saat diketuk).
Cacat nyata yang ditemukan audit dan diperbaiki:
a) Sleep timer menit: langkah fade anonim tidak bisa dibatalkan;
   membatalkan timer di 10 detik terakhir meninggalkan volume
   nyangkut teredam. Sekarang runnable fade disimpan, di-remove
   saat timer diganti/dimatikan, dan berhenti bila timer mati.
b) Duck fokus audio tidak reset setelah AUDIOFOCUS_LOSS permanen;
   putaran berikutnya bisa tetap 30% volume. Sekarang di-reset.
c) CoverLoader: tag target tidak dipasang di jalur cache, cover
   async lagu sebelumnya bisa menimpa cover lagu sekarang saat Next
   cepat; lagu tanpa album berbagi kunci cache albumId<=0. Tag
   selalu dipasang, kunci lagu tanpa album memakai -song.id.
d) String versi ditulis tangan basi (Tentang, laporan bug,
   User-Agent LRCLIB masih 1.9.1 di v1.9.2). Sekarang dari
   packageManager, tidak ditulis tangan lagi.
e) Seek saat prepare tidak di-clamp ke durasi; sekarang di-clamp.
f) Slider volume tidak mengikuti tombol volume fisik HP; tick
   sekarang menyinkronkan UI volume saat NP/Full Screen terbuka.
g) Saklar Tampilan grid tidak me-render library di belakang;
   sekarang renderContent(refreshSettings=false), scroll Setelan
   tetap diam.
h) Ketuk Lirik saat lirik masih dimuat async dilaporkan "tidak
   ada lirik"; sekarang ada penanda loading dan pesan tunggu.
Gapless sengaja TIDAK dibangun di v1.9.3.
Signer sama v1-v1.9.2 (SHA-256 identik), versionCode 13, izin sama
seperti v1.9.2 (7, termasuk INTERNET opt-in lirik online default
mati). Siap ke 2.0: gapless satu fitur, saklar default mati,
matriks tes regresi bug lama; repo GitHub hanya setelah Dapih
bilang cukup sempurna.

# TokiPlay 1.9.2

Changelog 1.9.2 (18 Des 2026): rapikan layout Panel Manga Now
Playing dari screenshot HP Dapih (disetujui "Gas v1.9.2 rapikan
panel manga"). Di v1.9.1 Panel Manga terasa dua kotak bertumpuk:
cover strip pendek berbingkai tinta, judul kotak kedua di bawahnya,
karakter tema kepotong di tengah, ditambah stiker karakter dobel
menimpa cover cadangan yang isinya karakter yang sama.
Sekarang Panel Manga satu panel utuh: bingkai tinta satu, area
gambar full-bleed di atas dengan gambar ditampilkan penuh
(FIT_CENTER, tidak di-crop; karakter tema, cover album asli, dan
bentuk cover membulat/lingkaran/persegi tetap bekerja), label
TOKIPLAY jadi stiker miring di panel yang sama, garis tinta, lalu
strip caption judul serif italic + artis/format + favorit menyatu
di dalam panel, tanpa kotak kedua dan tanpa stiker dobel. Panel
mengambil jatah tinggi cover+judul lama dan visualizer manga
dipendekkan 44->32dp, jadi area gambar lebih tinggi dari strip
v1.9.1. Font empat suara v1.9.1, tombol utama Lirik/Full Screen/
Antrean, kartu Alat berstatus aktif, volume, dan visualizer tetap.
Layout Cincin Jam dan Visualizer Dominan tidak berubah perilakunya
(stiker karakter tetap di layout non-manga). Tema karakter dan
foto custom latar tetap bekerja lewat lapisan latar + scrim.
Signer sama v1-v1.9.1, versionCode 12, izin sama seperti v1.9.1
(7, termasuk INTERNET opt-in lirik online default mati).
Sisa jalan ke 2.0: gapless sebagai fitur penutup (satu fitur,
saklar default mati, matriks tes regresi), repo GitHub hanya
setelah Dapih bilang cukup sempurna.

# TokiPlay 1.9.1

Changelog 1.9.1 (18 Des 2026): terapkan mockup r2 yang disetujui
Dapih ("Gas") + perbaiki bug scroll Setelan v1.9.
1) Font lebih kecil dan empat suara tipografi font sistem Android,
tanpa unduhan: serif elegan (judul halaman 17sp, wordmark TokiPlay
18sp bold italic, judul lagu Now Playing 16.5sp bold italic, mini
player 12.5sp), sans bersih (judul baris menu 13sp, judul lagu
Library 13.5sp; deskripsi/artis italic 11sp), mono (label seksi
10.5sp huruf besar renggang, chip format 9.5sp, waktu 10.5sp,
frekuensi EQ 10sp, persen volume), sans-condensed (chip/tab/
tombol 11.5sp, label Alat 11sp, navigasi bawah 10.5sp).
2) Menu compact dan lega: margin layar 20dp, baris setelan min
48dp tanpa kartu dijejalkan, kelompok Tampilan/Putaran/Library/
Lirik/Data/Tentang jadi label seksi mono + garis pemisah, Setelan
tetap halaman penuh biasa (bukan sidebar drawer). Tap target min
48dp, font kecil tidak mengecilkan target. Tombol utama Now
Playing Lirik/Full Screen/Antrean 52dp sama rata, kartu Alat
A-B/Bookmark/Kecepatan berstatus aktif, Library lega dengan
tombol Setelan berlabel dan chip format mono di bawah artis.
3) Bug scroll Setelan diperbaiki di akar. Akar v1.9: restore
scroll memakai view.post { scrollTo } yang jalan sebelum
ScrollView baru selesai layout sehingga ter-clamp ke 0, plus
kontrol di-tempat ikut membangun ulang seluruh Setelan.
Perbaikan: restore scroll sesudah layout pertama
(OnGlobalLayoutListener); slider EQ, chip preset EQ, chip
equal-width (reverb, durasi minimum), dan saklar lirik online
diperbarui di tempat tanpa rebuild; aksi yang hanya mengubah
library di belakang memakai renderContent(refreshSettings=false)
sehingga Setelan tidak disentuh; posisi scroll disimpan sebelum
rebuildShell mengganti overlay.
ATURAN PERMANEN: menyetel equalizer, toggle, chip, atau kontrol
apa pun di Setelan TIDAK BOLEH menggeser scroll; posisi diam
persis. Jangan restore scroll dengan view.post sebelum layout,
dan jangan membangun ulang Setelan untuk kontrol yang cukup
diperbarui di tempat.
Signer sama v1-v1.9, versionCode 11, izin sama seperti v1.9
(7, termasuk INTERNET opt-in lirik online default mati).
Sisa jalan ke 2.0: gapless sebagai fitur penutup (satu fitur,
saklar default mati, matriks tes regresi), repo GitHub hanya
setelah Dapih bilang cukup sempurna.

# TokiPlay 1.9

Changelog 1.9 (18 Des 2026): rapikan Setelan + tombol, arah ke 2.0.
1) Sidebar drawer v1.8 dibatalkan atas keputusan Dapih ("sidebar
drawer nya gak jadi"). Setelan kembali halaman penuh yang rapi,
dibuka dari tombol "⚙ Setelan" yang jelas di header Library/
Playlist/Favorit, ditutup tombol ‹ atau Back. Gesture geser tepi
dan scrim drawer dihapus. Posisi scroll Setelan diingat saat aksi
chip/saklar membangun ulang halaman.
2) Setelan dikelompokkan enam kartu berlapis: Tampilan (tema,
aksen, mode gelap/terang/otomatis, latar cover/karakter, tema
custom foto, layout/bentuk cover/kepadatan), Putaran (equalizer,
sleep timer, suara lanjutan kecepatan/pitch/balance/virtualizer/
reverb, Mode Full Screen), Library (library bersih, folder
dikecualikan, durasi minimum, grid), Lirik (cari lirik online
opt-in), Data (backup/restore, .m3u, Laporan Bug), Tentang.
Semua isi v1.8 tetap berfungsi; deteksi bahasa tetap dihapus.
3) Tombol Now Playing dioptimalkan: Lirik dan Full Screen jadi
tombol utama besar, Antrean tetap terlihat sejajar, A-B/Bookmark/
Kecepatan masuk kartu "Alat" dengan ikon+label satu keluarga dan
status aktif yang kelihatan (A-B aktif/titik A, posisi bookmark
tersimpan, nilai kecepatan bila bukan 100%). Tidak ada fungsi
yang hilang; baris chip geser lama dibuang.
Signer sama v1-v1.8, versionCode 10, izin sama seperti v1.8
(7, termasuk INTERNET opt-in lirik online default mati).

Arah ke 2.0 (disetujui Dapih 18 Des 2026): v1.9 Setelan rapi +
tombol optimal; 2.0 gapless sebagai fitur penutup (satu fitur,
saklar default mati, matriks tes regresi bug Next/autoplay/freeze);
repo GitHub hanya setelah Dapih bilang cukup sempurna. Gapless
sengaja TIDAK dibangun di v1.9.

# TokiPlay 1.8

Changelog 1.8 (18 Des 2026): lima usulan Dapih.
1) Setelan jadi drawer/sidebar geser: tidak lagi tab tetap di navigasi
bawah (sekarang Lagu/Playlist/Favorit). Drawer tersembunyi, muncul
dengan geser dari tepi kiri layar atau tombol ☰ di header
Library/Playlist/Favorit, ditutup dengan geser balik, ketuk area
gelap, ✕, atau Back. Semua isi Setelan v1.7 tetap ada. Geser-tutup
tidak mengganggu slider EQ dan baris chip yang bisa digeser di dalam
drawer; geser cover Now Playing dan scroll library tidak berubah.
2) Deteksi bahasa dihapus: pilihan Otomatis/Indonesia/English dan
logikanya dibuang, antarmuka kembali Bahasa Indonesia saja. Backup
lama yang membawa kunci "lang" tetap bisa di-restore, kuncinya
diabaikan.
3) Tema custom foto sendiri: pilih foto lewat picker sistem (tanpa
izin galeri luas), foto disalin ke penyimpanan internal aplikasi
(maks 1440px, orientasi EXIF dihormati), tampil sebagai background
Library dan Now Playing dengan scrim pengaman kontras yang sama,
bisa diganti dan dihapus kembali ke karakter tema. Foto tidak
diunggah ke mana pun dan tidak ikut backup JSON.
4) Lirik bisa search online, opt-in eksplisit: saklar "Cari lirik
online" di Setelan, default mati. Izin INTERNET ditambahkan hanya
untuk fitur ini (izin kini 7); saat saklar mati aplikasi tidak
membuat koneksi apa pun. Pencarian hanya jalan bila pengguna
mengetuk "Cari lirik online" pada lagu tanpa lirik; yang dikirim
hanya judul dan artis ke LRCLIB (lrclib.net, gratis, tanpa akun/API
key, User-Agent TokiPlay/1.8). Hasil (sinkron/polos) dipilih sendiri
oleh pengguna lalu disimpan ke cache lokal
filesDir/lyrics-cache/<id>.lrc dan dibaca sesudah .lrc pendamping.
Batas jujur: basis data LRCLIB sumbangan komunitas, lagu
lokal/baru sering belum ada; tanpa koneksi atau kena rate limit
(429) muncul pesan jelas, bukan crash.
5) Volume control: slider volume media + persen + mute/unmute di
Now Playing dan Full Screen, terhubung ke STREAM_MUSIC sistem,
volume dering tidak disentuh. Mute mengingat volume terakhir.
Signer sama v1-v1.7, versionCode 9.

# TokiPlay 1.7

Changelog 1.7 (18 Des 2026): permintaan Dapih dini hari.
1) Support any song format: query MediaStore tidak lagi menyaring
IS_MUSIC (opus/ogg/midi/wav unduhan ikut tampil; rekaman tetap
disaring detektor), label format terdeteksi tampil di baris lagu,
Now Playing, Full Screen, dan Detail lagu (menu ⋮: format, MIME,
durasi, ukuran, folder, path). Format yang codec-nya tidak ada di
HP (mis. WMA/APE/DSD di kebanyakan HP) memberi pesan jelas
"HP ini tidak bisa memutar format X", bukan crash; tanpa decoder
eksternal format itu memang tidak bisa diputar. Opus/amr berlirik
metadata lagu tidak lagi disembunyikan detektor.
2) Auto scroll lyrics + include lyrics: dialog Lirik menyorot baris
aktif dan bergeser otomatis ke tengah; scroll manual menahan
auto-scroll 5 detik, tombol "Ikuti lirik" kembali mengikuti, ketuk
baris untuk lompat. Sumber lirik diperluas: .lrc (termasuk cap
waktu ganda), tertanam MP3 ID3 USLT/SYLT, FLAC/OGG/Opus LYRICS,
M4A ©lyr, .txt, plus lirik bawaan verbatim Mikumiteru untuk
"Ku Tau Yang Kau Mau" dan "Masih Bernyawa" dari file .ass lyrics
video (timing sama). Lagu lain tanpa lirik: keadaan kosong jelas,
lirik tidak dikarang.
3) Laporan Bug di Setelan: laporan lokal (versi, model HP, Android,
tema/mode/bahasa aktif, format lagu aktif, deskripsi pengguna),
bisa disalin atau dibagikan lewat share sheet. Tanpa server,
tanpa internet, tanpa data pribadi otomatis.
4) Mode Warung diganti Mode Full Screen: imersif (status/nav bar
sembunyi), cover besar, auto lyrics sebelum/aktif/sesudah, progress
gradien, kontrol minimal, ketuk layar tampil/sembunyi kontrol,
✕ atau Back untuk keluar.
5) Deteksi bahasa otomatis: Otomatis mengikuti bahasa sistem,
manual Indonesia/English di Setelan; string utama menu, tab,
tombol, dan label diterjemahkan. Judul lagu tidak diubah.
Sebagian teks penjelasan panjang masih Indonesia.
6) Aesthetic icon/bar/menu: chip gradien aksen-mustard + elevasi +
ripple, baris setelan jadi kartu berlapis, judul seksi bertanda
aksen, progress bar gradien, seekbar tanpa split-track, ikon
navigasi satu keluarga glyph. Helper chip equal-width bersama:
chip Durasi minimum "≥1 mnt" diperbaiki, audit layout/bentuk/
kepadatan/reverb/sleep-lagu/bahasa memakai pola yang sama.
Baris chip Now Playing tetap bisa di-slide (bukan bug).
Signer sama v1-v1.6, versionCode 8, izin tetap 6 tanpa INTERNET.

# TokiPlay 1.6

Changelog 1.6 (17 Des 2026): tiga nitpick tes HP Dapih dari
screenshot v1.5.
1) Karakter latar hilang di mode Terang/Otomatis-terang. Akar
bug: alpha karakter mode terang hanya 0,16-0,30 lalu ditutup
scrim 220-245, hasil akhirnya praktis polos. Sekarang karakter
dipastelkan ke arah warna latar (58% gambar + 42% latar) dan
ditampilkan alpha 0,68 (Library) / 0,78 (Now Playing) dengan
scrim gradien yang tetap kuat di sisi teks; teks redup mode
terang juga digelapkan supaya tetap AA. Mode Otomatis kini
membangun ulang tampilan saat gelap/terang sistem berubah.
2) Cover inti tidak berubah saat ganti tema. Cover cadangan
(lagu tanpa cover album asli), stiker Now Playing, thumbnail
header, dan empty state sekarang mengikuti karakter tema aktif;
cover album asli lagu tetap cover lagunya.
3) Chip sleep timer 60m terpotong di tepi kanan. Lima chip
Mati/15m/30m/45m/60m sekarang berbagi lebar layar sama rata.
Baris chip Now Playing sengaja tidak diubah: bisa di-slide,
itu perilaku yang benar menurut Dapih.
Signer sama v1-v1.5, izin tetap 6 tanpa INTERNET.

# TokiPlay 1.5

Changelog 1.5 (17 Des 2026): tema berkarakter. Tiap tema punya
karakter latar orisinal sendiri di Library dan Now Playing:
Anime Mikumiteru = maskot hoodie teal, Anime Sakura = Gadis
Sakura, Neon Tokyo = Gadis Neon Tokyo, Teal Warung = Bang Warno
siluet sarung hijau, Senja Koplo = Penyanyi Koplo, Bambu Malam
= Pendekar Bambu. Semua karakter buatan sendiri, bukan karakter
anime terkenal. Karakter di belakang konten dengan scrim
pengaman kontras adaptif (kuat di sisi teks, tipis di sisi
karakter; mode terang wash sangat tipis karena teks redup sudah
mepet AA di latar polos). Saklar Setelan "Karakter latar tema"
default menyala, mati = polos. Thumbnail karakter tampil di
header Library dan pratinjau tema Setelan. Ganti tema mengganti
karakter seketika. Aset terkompresi 640x800, APK 1,2 MB.
Gapless/crossfade/ReplayGain/tag editor tetap v2.

# TokiPlay 1.4

Changelog 1.4 (17 Des 2026): perbaiki freeze/not responding saat
membuka Setelan (regresi 1.3, laporan tes HP Dapih). Akar bug:
settingRow memasang OnCheckedChangeListener dulu, lalu pemanggil
meng-set isChecked dari luar. Saklar "Sembunyikan rekaman & voice
note" default menyala, jadi set programatik itu memicu onChange
saat layar dibangun, onChange memanggil renderContent(), Setelan
dibangun lagi, saklar baru di-set lagi: rekursi tak berujung di
main thread. Perbaikan: nilai awal Switch dipasang di dalam
settingRow sebelum listener (semua 7 saklar), renderContent punya
pengaman anti-rekursi dan layar yang gagal dibangun menampilkan
pesan alih-alih membekukan aplikasi, dan filter library/Setelan
membaca prefs sekali per daftar, bukan per lagu.
Aturan permanen: jangan pernah meng-set isChecked Switch yang
listener-nya sudah terpasang; pasang nilai awal sebelum listener.

# TokiPlay 1.3

Changelog 1.3 (17 Des 2026): tiga nitpick tes HP Dapih.
1) Autoplay saat reopen diperbaiki. Akar bug: applySpeedPitch()
memanggil setPlaybackParams saat player Prepared/Paused, yang di
sebagian perangkat menghidupkan putaran sendiri, jadi restore yang
dijanjikan pause malah bunyi. Sekarang speed/pitch pending sampai
lagu benar-benar start. Restore cold start default pause, opsi
"Lanjut putar otomatis saat dibuka" default mati; sisa niat sesi
lama dibersihkan; onPlay MediaSession sesaat setelah restore
diabaikan; notifikasi/widget hanya play dari ketukan eksplisit.
Aturan permanen: jangan setPlaybackParams saat pause/prepared.
2) Variasi tema nyata: 2 tema baru (Senja Koplo, Bambu Malam,
total 6), layout Now Playing Cincin Jam / Panel Manga /
Visualizer Dominan, bentuk cover membulat/lingkaran/persegi,
kepadatan library ringkas/nyaman/lega.
3) Auto-detect lagu: saklar "Sembunyikan rekaman & voice note"
default menyala. Detektor konservatif (folder WhatsApp Voice
Notes/rekaman, opus/amr, nama PTT/AUD/REC/timestamp, audio
<15 detik, audio <90 detik tanpa artis/album). Indikator jumlah
tersembunyi + daftar "Lihat" dengan alasan, override per folder
lewat menu lagu, gabung rapi dengan kecualikan folder + filter
durasi v1.2. Bonus: posisi scroll library diingat.
Gapless/crossfade/ReplayGain/tag editor tetap v2.

# TokiPlay 1.2

Changelog 1.2 (17 Des 2026): paket rekomendasi bedah player.
Kontinuitas: resume antrean/lagu/posisi/shuffle/repeat setelah
aplikasi ditutup (pause, tidak autoplay; lagu terhapus dilewati),
pause saat headset dicabut + opsi lanjut saat Bluetooth tersambung,
sleep timer akhir lagu / setelah N lagu. Library bersih: kecualikan
folder, filter durasi minimum, sortir 6 mode, tab Baru & Sering
(data lokal), grid/list. Musik & lirik: lirik tertanam ID3 USLT/SYLT
+ FLAC LYRICS selain .lrc, kecepatan & pitch, A-B repeat, bookmark
posisi, balance, virtualizer, reverb. Data: backup/restore JSON
(playlist, favorit, tema, aksen, EQ, dll) + ekspor-impor .m3u lewat
file pilihan pengguna. Tetap offline, tanpa INTERNET, izin sama
seperti 1.1. Gapless/crossfade/ReplayGain/tag editor tetap v2.

# TokiPlay 1.1

Changelog 1.1 (17 Des 2026): perbaiki bug Next diam. Penyebabnya
AudioFocusRequest dibuat baru di tiap lagu; Android mengirim
AUDIOFOCUS_LOSS ke listener lama yang lalu mem-pause lagu baru.
Sekarang satu request dipakai ulang, ada state preparing/
playWhenReady (tombol play saat lagu disiapkan tidak lagi
IllegalState), listener player lama diabaikan, fokus tertunda
dan transient loss melanjutkan putaran, MediaSession onPlay
tidak lagi toggle. Aturan permanen: jangan pernah membuat
AudioFocusRequest baru per lagu; pakai ulang satu request.

# TokiPlay 1.0

Pemutar musik Android offline buatan Toki untuk Dapih / Mikumiteru.
Tanpa iklan, tanpa akun, tanpa izin INTERNET. Lagu dibaca dari
penyimpanan HP lewat MediaStore; favorit, playlist, tema, dan
equalizer tersimpan lokal di HP.

Fitur: library Lagu/Album/Artis/Folder + pencarian, Acak Semua,
Now Playing cincin jam + visualizer (kendang/gelombang/cincin) +
lirik karaoke dari file .lrc pendamping, mini player morph,
gesture geser/ketuk dua kali, playlist, favorit, antrean,
equalizer 5 band preset Koplo + bass boost, sleep timer fade out,
4 tema + 6 aksen + mode gelap/terang/otomatis, latar mengikuti
cover, background playback + notifikasi, widget, Mode Warung.

Catatan jujur: visualizer adalah pola animasi mengikuti waktu
putar, bukan analisis gelombang asli, karena API visualizer
Android meminta izin mikrofon dan aplikasi ini sengaja tidak
memintanya. Equalizer bergantung dukungan perangkat.

Build manual (sandbox): ./build-manual.sh
Build standar: ./gradlew assembleDebug
