package com.dapih.tokiplay

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Matrix
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.content.res.ColorStateList
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.net.Uri
import android.os.Looper
import android.media.AudioManager
import android.media.ExifInterface
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * TokiPlay: pemutar musik offline, tanpa iklan, tanpa akun. Internet
 * hanya untuk opt-in cari lirik online (v1.8, saklar default mati).
 * Tema bawaan sejak v2.1 Polos Logo: logo jam+play digambar kode,
 * tanpa gambar karakter (tema maskot dibuang atas keputusan Dapih
 * setelah feedback pengguna; tema karakter lain tetap opsional).
 * Indeks tema 0 tetap, jadi pengguna lama tema maskot otomatis
 * pindah ke Polos Logo, tema lain tidak berubah. Strip sarung tepi kiri dibuang di v2.0.1 (laporan
 * Dapih: border garis-garis mengganggu). UI programatik, tanpa AndroidX, APK tetap kecil.
 */
class MainActivity : Activity() {

    private var songs: List<Song> = emptyList()
    private var tab = 0            // 0 Lagu, 1 Playlist, 2 Favorit (Setelan = halaman penuh, v1.9)
    private var libTab = 0         // 0 Lagu, 1 Album, 2 Artis, 3 Folder
    private var query = ""
    private var groupTitle: String? = null
    private var groupSongs: List<Song> = emptyList()
    private var openPlaylist: String? = null
    private var pendingM3uName: String? = null
    /** Sedang melihat daftar rekaman/voice note yang disembunyikan otomatis. */
    private var showHidden = false
    private var libScrollY = 0
    /** Pengaman anti-rekursi render (freeze Setelan v1.3). */
    private var rendering = false

    private lateinit var root: FrameLayout
    private lateinit var content: FrameLayout
    private lateinit var miniPlayer: LinearLayout
    private lateinit var bottomNav: LinearLayout
    private lateinit var npOverlay: FrameLayout
    private lateinit var warungOverlay: FrameLayout
    // Setelan halaman penuh (v1.9): drawer geser v1.8 dibatalkan Dapih.
    private lateinit var settingsOverlay: FrameLayout
    private var settingsOpen = false
    private var settingsScrollY = 0

    // Mini player
    private lateinit var miniCover: ImageView
    private lateinit var miniTitle: TextView
    private lateinit var miniArtist: TextView
    private lateinit var miniPlay: TextView
    private lateinit var miniProgress: View

    // Now Playing
    private lateinit var npBg: FrameLayout
    private lateinit var npCover: ImageView
    private lateinit var npRing: ClockRingView
    private lateinit var npTitle: TextView
    private lateinit var npArtist: TextView
    private lateinit var npLyric: TextView
    private lateinit var npViz: VisualizerView
    private lateinit var npSeek: SeekBar
    private lateinit var npPos: TextView
    private lateinit var npDur: TextView
    private lateinit var npPlay: TextView
    private lateinit var npShuffle: TextView
    private lateinit var npRepeat: TextView
    private lateinit var npFav: TextView
    private lateinit var npToolAb: TextView
    private lateinit var npToolBookmark: TextView
    private lateinit var npToolSpeed: TextView
    private lateinit var npGapless: TextView
    private lateinit var npVolSeek: SeekBar
    private lateinit var npVolLabel: TextView
    private lateinit var npVolIcon: TextView
    private var seeking = false
    private var volSeeking = false
    private var lastVolume = 0
    private var lyrics: List<LyricLine> = emptyList()
    private var lyricsForId: Long = -1
    /** Lirik lagu ini sedang dimuat async (audit v1.9.3). */
    private var lyricsLoadingId: Long = -1

    // Mode Full Screen (pengganti Mode Warung, v1.7)
    private lateinit var warungClock: TextView
    private lateinit var warungTitle: TextView
    private lateinit var warungArtist: TextView
    private lateinit var fsCover: ImageView
    private lateinit var fsLyricPrev: TextView
    private lateinit var fsLyricCur: TextView
    private lateinit var fsLyricNext: TextView
    private lateinit var fsPlay: TextView
    private lateinit var fsProgress: View
    private lateinit var fsControls: LinearLayout
    private lateinit var fsVolumeRow: LinearLayout
    private lateinit var fsVolSeek: SeekBar
    private lateinit var fsVolLabel: TextView
    private lateinit var fsVolIcon: TextView
    private lateinit var fsTopBar: LinearLayout
    private var fsControlsShown = true

    private var libListBox: LinearLayout? = null
    private var mascotBmp: Bitmap? = null
    private var charBmpCache: Pair<Int, Bitmap?>? = null
    private var customBmpCache: Pair<Long, Bitmap?>? = null
    private var fallbackCover: Bitmap? = null
    private val handler = Handler(Looper.getMainLooper())
    private var lastSongId: Long = -1

    private val engineListener: () -> Unit = { runOnUiThread { refreshPlayerUi() } }

    private val ticker = object : Runnable {
        override fun run() {
            tick()
            handler.postDelayed(this, 250)
        }
    }

    /**
     * Versi aplikasi dari package manager (audit v1.9.3): string versi
     * yang ditulis tangan di Tentang/laporan bug/User-Agent basi di
     * v1.9.2 (masih 1.9.1), jadi jangan ditulis tangan lagi.
     */
    private fun appVersion(): String = runCatching {
        packageManager.getPackageInfo(packageName, 0).versionName
    }.getOrNull() ?: "?"

    // ---------- tema ----------
    private fun isDark(): Boolean = when (Prefs.mode(this)) {
        1 -> false
        2 -> (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        else -> true
    }
    private fun pal(): Palette = Themes.palette(Prefs.theme(this), isDark())
    private fun accent(): Int = Prefs.accent(this)

    // Antarmuka satu bahasa: Bahasa Indonesia. Deteksi bahasa v1.7
    // dihapus di v1.8 atas usulan Dapih; judul lagu tidak pernah diubah.
    private fun dispArtist(song: Song): String = song.artist
    private fun dispAlbum(song: Song): String = song.album

    // ---------- tema custom foto sendiri (v1.8) ----------
    private fun customBgFile(): File = File(filesDir, "custom-theme-bg.jpg")

    /** Foto custom pengguna, di-decode hemat (maks ~1080px) dan di-cache. */
    private fun customBitmap(): Bitmap? {
        if (!Prefs.useCustomBg(this)) return null
        val f = customBgFile()
        if (!f.exists()) return null
        val stamp = f.lastModified()
        customBmpCache?.let { if (it.first == stamp) return it.second }
        val bmp = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, bounds)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1080) sample *= 2
            BitmapFactory.decodeFile(f.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
        customBmpCache = stamp to bmp
        return bmp
    }

    /** Drawable karakter orisinal tiap tema karakter (v1.5). Tema 0
     *  Polos Logo tidak punya gambar karakter: logonya digambar kode. */
    private fun charRes(theme: Int): Int = when (theme) {
        1 -> R.drawable.char_sakura
        2 -> R.drawable.char_neon
        3 -> R.drawable.char_warung
        4 -> R.drawable.char_senja
        5 -> R.drawable.char_bambu
        else -> 0
    }

    private var logoBmp: Bitmap? = null

    /**
     * Logo TokiPlay v2.1 digambar kode: cincin jam gradasi teal-emas,
     * tick jam, jarum halus, segitiga play emas di tengah. Geometris,
     * tanpa gambar AI/karakter, sama seperti mockup yang disetujui.
     */
    private fun logoBitmap(): Bitmap {
        logoBmp?.let { return it }
        val size = 720
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        val cx = size / 2f; val cy = size / 2f
        // Latar gradasi gelap teal, senada palet tema Polos.
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(),
                0xFF0E2429.toInt(), 0xFF07181B.toInt(), Shader.TileMode.CLAMP)
        }
        cv.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)
        val r = size * 0.34f
        // Cincin jam gradasi teal -> emas.
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = size * 0.045f
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(cx - r, cy - r, cx + r, cy + r,
                0xFF2EE6C8.toInt(), 0xFFE8B54D.toInt(), Shader.TileMode.CLAMP)
        }
        cv.drawCircle(cx, cy, r, ring)
        // Tick jam 12/3/6/9 emas.
        val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE8B54D.toInt(); strokeWidth = size * 0.022f
            strokeCap = Paint.Cap.ROUND
        }
        val t1 = r + size * 0.055f; val t2 = r + size * 0.105f
        cv.drawLine(cx, cy - t2, cx, cy - t1, tick)
        cv.drawLine(cx, cy + t1, cx, cy + t2, tick)
        cv.drawLine(cx - t2, cy, cx - t1, cy, tick)
        cv.drawLine(cx + t1, cy, cx + t2, cy, tick)
        // Jarum jam halus teal (arah ~10:10, klasik jam dinding).
        val hand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF2EE6C8.toInt(); strokeWidth = size * 0.020f
            strokeCap = Paint.Cap.ROUND
        }
        cv.drawLine(cx, cy, cx - r * 0.52f, cy - r * 0.40f, hand)
        cv.drawLine(cx, cy, cx + r * 0.40f, cy - r * 0.62f, hand)
        // Segitiga play emas di tengah.
        val play = Path().apply {
            moveTo(cx - r * 0.30f, cy - r * 0.42f)
            lineTo(cx + r * 0.48f, cy)
            lineTo(cx - r * 0.30f, cy + r * 0.42f)
            close()
        }
        cv.drawPath(play, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE8B54D.toInt(); style = Paint.Style.FILL
        })
        logoBmp = bmp
        return bmp
    }

    private fun charBitmap(theme: Int): Bitmap? {
        if (theme == 0) return logoBitmap()
        charBmpCache?.let { if (it.first == theme) return it.second }
        val bmp = runCatching {
            BitmapFactory.decodeResource(resources, charRes(theme))
        }.getOrNull()
        charBmpCache = theme to bmp
        return bmp
    }

    /** Karakter tema aktif untuk stiker/thumbnail inti (v1.6). */
    private fun themeCharBitmap(): Bitmap? = charBitmap(Prefs.theme(this)) ?: mascotBmp

    /**
     * Cover cadangan mengikuti karakter tema aktif (v1.6). Cover album
     * asli lagu tetap dipakai CoverLoader; bitmap ini hanya muncul bila
     * lagu tidak punya cover sendiri.
     */
    private fun themeFallbackCover(): Bitmap? = charBitmap(Prefs.theme(this)) ?: fallbackCover

    /**
     * Lapisan karakter latar tema + scrim pengaman kontras.
     * Karakter selalu di belakang konten; scrim sewarna latar tema
     * (kuat di kiri/bawah tempat teks, lebih tipis di kanan tempat
     * karakter) menjaga teks tetap lolos AA di semua tema, mode
     * gelap maupun terang. Saklar mati = tidak ada lapisan sama sekali.
     */
    private fun charLayer(nowPlaying: Boolean): View? {
        if (!Prefs.charBg(this)) return null
        val p = pal()
        // Foto custom pengguna menggantikan karakter tema sebagai latar.
        // Tema Polos Logo (0) bersih tanpa lapisan gambar: logo hanya
        // muncul sebagai stiker/cover cadangan, bukan latar penuh.
        val bmp = customBitmap()
            ?: if (Prefs.theme(this) == 0) return null
               else charBitmap(Prefs.theme(this)) ?: return null
        val frame = FrameLayout(this)
        frame.addView(ImageView(this).apply {
            setImageBitmap(bmp)
            scaleType = ImageView.ScaleType.CENTER_CROP
            alpha = when { nowPlaying && p.dark -> 0.60f; nowPlaying -> 0.78f; p.dark -> 0.38f; else -> 0.68f }
            if (!p.dark) {
                // Mode terang v1.5: alpha 0,16-0,30 ditambah scrim
                // 220-245 membuat karakter praktis hilang. Karakter
                // kini dipastelkan ke arah warna latar (58% gambar +
                // 42% latar) lalu ditampilkan lebih kuat: bentuk dan
                // warnanya kelihatan, piksel tergelapnya tidak lagi
                // cukup gelap untuk menjatuhkan kontras teks.
                val keep = 0.58f
                val wash = 1f - keep
                colorFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
                    keep, 0f, 0f, 0f, Color.red(p.bg) * wash,
                    0f, keep, 0f, 0f, Color.green(p.bg) * wash,
                    0f, 0f, keep, 0f, Color.blue(p.bg) * wash,
                    0f, 0f, 0f, 1f, 0f
                )))
            }
            contentDescription = null
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, FrameLayout.LayoutParams(-1, -1))
        fun scrim(alpha: Int) = (alpha shl 24) or (p.bg and 0x00FFFFFF)
        // Scrim horizontal: kiri pekat untuk teks, kanan lebih tembus.
        frame.addView(View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                when {
                    nowPlaying && p.dark -> intArrayOf(scrim(215), scrim(150), scrim(105))
                    nowPlaying -> intArrayOf(scrim(198), scrim(142), scrim(96))
                    p.dark -> intArrayOf(scrim(228), scrim(205), scrim(178))
                    // Mode terang: kiri tetap kuat untuk teks, kanan
                    // cukup tembus supaya karakter benar-benar terlihat.
                    else -> intArrayOf(scrim(212), scrim(172), scrim(128))
                }
            )
        }, FrameLayout.LayoutParams(-1, -1))
        if (nowPlaying) {
            // Scrim vertikal: judul/lirik/kontrol di bawah paling pekat.
            frame.addView(View(this).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.TOP_BOTTOM,
                    intArrayOf(scrim(if (p.dark) 70 else 48), scrim(if (p.dark) 120 else 92), scrim(if (p.dark) 245 else 196))
                )
            }, FrameLayout.LayoutParams(-1, -1))
        }
        return frame
    }

    /** Latar cover sesuai bentuk pilihan: membulat / lingkaran / persegi. */
    private fun coverBg(color: Int, stroke: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            when (Prefs.coverShape(this@MainActivity)) {
                1 -> shape = GradientDrawable.OVAL
                2 -> { shape = GradientDrawable.RECTANGLE; cornerRadius = dp(4).toFloat() }
                else -> { shape = GradientDrawable.RECTANGLE; cornerRadius = dp(14).toFloat() }
            }
            setColor(color)
            if (stroke != null) setStroke(dp(1), stroke)
        }

    /** Ukuran cover baris library menurut kepadatan: ringkas/nyaman/lega. */
    private fun rowCoverDp(): Int = when (Prefs.density(this)) { 0 -> 42; 2 -> 64; else -> 52 }
    private fun rowMinHeightDp(): Int = when (Prefs.density(this)) { 0 -> 54; 2 -> 78; else -> 64 }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Engine.init(this)
        // v2.1: maskot dibuang; cadangan stiker/cover adalah logo.
        mascotBmp = logoBitmap()
        fallbackCover = logoBitmap()
        buildShell()
        Engine.addListener(engineListener)
        if (hasAudioPermission()) loadLibrary() else renderPermission()
        maybeRequestNotifications()
    }

    override fun onResume() {
        super.onResume()
        handler.removeCallbacks(ticker)
        handler.post(ticker)
        refreshPlayerUi()
    }

    override fun onPause() {
        handler.removeCallbacks(ticker)
        Engine.persist()
        super.onPause()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // Mode Otomatis mengikuti gelap/terang sistem; bangun ulang
        // supaya palet + karakter latar langsung berganti, bukan
        // menunggu aplikasi dibuka lagi.
        if (Prefs.mode(this) == 2 && ::root.isInitialized) rebuildShell()
    }

    override fun onDestroy() {
        Engine.removeListener(engineListener)
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when {
            settingsOpen -> closeSettings()
            warungOverlay.visibility == View.VISIBLE -> closeWarung()
            npOverlay.visibility == View.VISIBLE -> closeNowPlaying()
            groupTitle != null -> { groupTitle = null; renderContent() }
            openPlaylist != null -> { openPlaylist = null; renderContent() }
            else -> super.onBackPressed()
        }
    }

    // ---------- izin ----------
    private fun audioPermission(): String =
        if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
        else Manifest.permission.READ_EXTERNAL_STORAGE

    private fun hasAudioPermission(): Boolean =
        checkSelfPermission(audioPermission()) == PackageManager.PERMISSION_GRANTED

    private fun maybeRequestNotifications() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 42)
        }
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, perms, results)
        if (code == 41) {
            if (hasAudioPermission()) loadLibrary() else renderPermission(denied = true)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(code: Int, result: Int, data: Intent?) {
        super.onActivityResult(code, result, data)
        val uri: Uri = data?.data ?: return
        if (result != RESULT_OK) return
        if (code == 55) { saveCustomPhoto(uri); return }
        Thread {
            var msg = ""
            try {
                when (code) {
                    51 -> {
                        val json = Backup.exportJson(this, songs)
                        contentResolver.openOutputStream(uri, "wt")?.use {
                            it.write(json.toByteArray(Charsets.UTF_8))
                        } ?: throw IllegalStateException("File tidak bisa ditulis")
                        msg = "Backup tersimpan. Simpan file-nya di tempat aman ya."
                    }
                    52 -> {
                        val text = contentResolver.openInputStream(uri)?.use {
                            it.readBytes().toString(Charsets.UTF_8)
                        } ?: throw IllegalStateException("File tidak bisa dibaca")
                        msg = Backup.importJson(this, text, songs)
                    }
                    53 -> {
                        val name = pendingM3uName ?: "Playlist"
                        val ids = if (name == "\u0000FAV") Prefs.favorites(this).toList()
                        else Prefs.playlists(this).firstOrNull { it.first == name }?.second ?: emptyList()
                        val byId = songs.associateBy { it.id }
                        val list = ids.mapNotNull { byId[it] }
                        contentResolver.openOutputStream(uri, "wt")?.use {
                            it.write(Backup.exportM3u(list).toByteArray(Charsets.UTF_8))
                        } ?: throw IllegalStateException("File tidak bisa ditulis")
                        msg = "Playlist diekspor: ${list.size} lagu (.m3u)."
                    }
                    54 -> {
                        val text = contentResolver.openInputStream(uri)?.use {
                            it.readBytes().toString(Charsets.UTF_8)
                        } ?: throw IllegalStateException("File tidak bisa dibaca")
                        val found = Backup.importM3u(text, songs)
                        if (found.isEmpty()) {
                            msg = "Tidak ada lagu di .m3u itu yang ketemu di HP ini."
                        } else {
                            val all = Prefs.playlists(this)
                            var name = "Impor M3U"
                            var n = 2
                            while (all.any { it.first == name }) { name = "Impor M3U ${n++}" }
                            all.add(name to found.map { it.id }.toMutableList())
                            Prefs.savePlaylists(this, all)
                            msg = "Impor beres: ${found.size} lagu masuk playlist \"$name\"."
                        }
                    }
                }
            } catch (e: Exception) {
                msg = "Gagal: ${e.message ?: "file tidak terbaca"}"
            }
            runOnUiThread {
                toast(msg)
                if (code == 52) {
                    Engine.applyEffects(this); Engine.applySpeedPitch(); Engine.applyVolume()
                    rebuildShell()
                } else if (code == 54) renderContent()
            }
        }.start()
    }

    /**
     * Simpan foto pilihan pengguna sebagai background tema custom.
     * Foto disalin ke penyimpanan internal aplikasi (diperkecil maks
     * 1440px, orientasi EXIF dihormati) dan tidak diunggah ke mana pun.
     * Picker sistem dipakai, jadi tidak perlu izin galeri luas.
     */
    private fun saveCustomPhoto(uri: Uri) {
        Thread {
            var ok = false
            try {
                val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("Foto tidak bisa dibaca")
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1440) sample *= 2
                var bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size,
                    BitmapFactory.Options().apply { inSampleSize = sample })
                    ?: throw IllegalStateException("File itu bukan foto yang bisa dibaca")
                val orient = runCatching {
                    ExifInterface(bytes.inputStream())
                        .getAttributeInt(ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL)
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
                val degrees = when (orient) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
                if (degrees != 0f) {
                    val m = Matrix().apply { postRotate(degrees) }
                    bmp = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
                }
                FileOutputStream(customBgFile()).use { out ->
                    bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
                }
                ok = true
            } catch (e: Exception) {
                ok = false
            }
            runOnUiThread {
                if (ok) {
                    Prefs.setUseCustomBg(this, true)
                    Prefs.setCharBg(this, true)
                    customBmpCache = null
                    toast("Foto kamu jadi background tema")
                    rebuildShell()
                } else {
                    toast("Foto gagal disimpan. Coba foto lain ya.")
                }
            }
        }.start()
    }

    private fun loadLibrary() {
        Thread {
            val loaded = Library.load(this)
            runOnUiThread {
                songs = loaded
                // Pulihkan antrean terakhir (pause, tidak autoplay).
                if (Engine.current == null) Engine.restoreQueue(this, loaded)
                renderContent()
                refreshPlayerUi()
            }
        }.start()
    }

    // ---------- kerangka ----------
    private fun buildShell() {
        val p = pal()
        window.statusBarColor = p.bg
        window.navigationBarColor = p.bg
        root = FrameLayout(this).apply { setBackgroundColor(p.bg) }
        charLayer(nowPlaying = false)?.let {
            root.addView(it, FrameLayout.LayoutParams(-1, -1))
        }

        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content = FrameLayout(this)
        col.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        miniPlayer = buildMiniPlayer()
        col.addView(miniPlayer)
        bottomNav = buildBottomNav()
        col.addView(bottomNav)
        root.addView(col, FrameLayout.LayoutParams(-1, -1))

        npOverlay = buildNowPlaying()
        npOverlay.visibility = View.GONE
        root.addView(npOverlay, FrameLayout.LayoutParams(-1, -1))

        warungOverlay = buildWarung()
        warungOverlay.visibility = View.GONE
        root.addView(warungOverlay, FrameLayout.LayoutParams(-1, -1))

        // Setelan halaman penuh (v1.9): panel selebar layar, tanpa
        // scrim/drawer. Latar mengikuti tema; karakter latar tetap
        // dari lapisan root di belakangnya.
        settingsOverlay = FrameLayout(this).apply { setBackgroundColor(p.bg) }
        settingsOverlay.visibility = if (settingsOpen) View.VISIBLE else View.GONE
        root.addView(settingsOverlay, FrameLayout.LayoutParams(-1, -1))
        if (settingsOpen) refreshSettingsPanel()

        setContentView(root)
    }

    private fun rebuildShell() {
        saveSettingsScroll()
        val npOpen = npOverlay.visibility == View.VISIBLE
        val fsOpen = warungOverlay.visibility == View.VISIBLE
        buildShell()
        renderContent()
        refreshPlayerUi()
        if (npOpen) {
            npOverlay.visibility = View.VISIBLE
            refreshNowPlaying()
        }
        if (fsOpen) {
            warungOverlay.visibility = View.VISIBLE
            refreshWarung()
        }
    }

    // ---------- Setelan halaman penuh (v1.9) ----------
    /**
     * Isi ulang halaman Setelan dengan keadaan terbaru.
     *
     * ATURAN PERMANEN (bug scroll v1.9): menyetel equalizer, toggle,
     * chip, atau kontrol apa pun di Setelan TIDAK BOLEH menggeser
     * scroll; posisi diam persis. Akar bug v1.9 ada dua:
     * 1) restore memakai view.post { scrollTo } yang jalan sebelum
     *    ScrollView baru selesai layout, jadi scrollTo ter-clamp ke 0
     *    (anak belum terukur) dan pengguna terlempar ke atas.
     * 2) kontrol yang sebenarnya cukup diperbarui di tempat (slider
     *    EQ, chip equal-width, saklar) ikut membangun ulang seluruh
     *    halaman Setelan lewat renderContent().
     * Perbaikan: (a) restore scroll SESUDAH layout pertama selesai
     * (OnGlobalLayoutListener), bukan post; (b) kontrol di-tempat
     * tidak lagi memicu rebuild Setelan (lihat equalChipRow, slider
     * EQ, saklar lirik online, dan renderContent(refreshSettings=
     * false) untuk aksi yang hanya mengubah library di belakang).
     */
    private fun refreshSettingsPanel() {
        if (!::settingsOverlay.isInitialized) return
        saveSettingsScroll()
        val targetY = settingsScrollY
        settingsOverlay.removeAllViews()
        val view = runCatching { settingsScreen() }.getOrElse {
            text("Setelan gagal dibuka. Tutup lalu coba lagi.",
                13f, pal().dim).apply {
                gravity = Gravity.CENTER
                setPadding(dp(24), dp(24), dp(24), dp(24))
            }
        }
        settingsOverlay.addView(view, FrameLayout.LayoutParams(-1, -1))
        (view as? ScrollView)?.let { sv ->
            // Fokus sentuh tidak boleh menarik scroll ke kontrol pertama.
            sv.isFocusable = false
            sv.isFocusableInTouchMode = false
            if (targetY > 0) {
                sv.viewTreeObserver.addOnGlobalLayoutListener(
                    object : android.view.ViewTreeObserver.OnGlobalLayoutListener {
                        override fun onGlobalLayout() {
                            sv.viewTreeObserver.removeOnGlobalLayoutListener(this)
                            sv.scrollTo(0, targetY)
                        }
                    })
            }
        }
    }

    /** Simpan posisi scroll Setelan saat ini sebelum overlay diganti. */
    private fun saveSettingsScroll() {
        if (!::settingsOverlay.isInitialized) return
        (settingsOverlay.getChildAt(0) as? ScrollView)?.let {
            settingsScrollY = it.scrollY
        }
    }

    private fun openSettings() {
        if (settingsOpen) return
        settingsOpen = true
        settingsScrollY = 0
        refreshSettingsPanel()
        settingsOverlay.visibility = View.VISIBLE
        settingsOverlay.alpha = 0f
        settingsOverlay.translationY = dp(48).toFloat()
        settingsOverlay.animate().alpha(1f).translationY(0f)
            .setDuration(240).setInterpolator(DecelerateInterpolator(1.6f)).start()
    }

    private fun closeSettings() {
        if (!settingsOpen) return
        settingsOpen = false
        settingsOverlay.animate().alpha(0f).translationY(dp(48).toFloat())
            .setDuration(200).setInterpolator(DecelerateInterpolator(1.6f))
            .withEndAction {
                if (!settingsOpen) settingsOverlay.visibility = View.GONE
                settingsOverlay.alpha = 1f
                settingsOverlay.translationY = 0f
            }
            .start()
    }

    /** Tombol Setelan yang jelas di header: ikon gerigi + label. */
    private fun settingsButton(): TextView = chipButton("⚙ Setelan", filled = false) {
        openSettings()
    }.apply {
        contentDescription = "Buka Setelan"
        minimumHeight = dp(48)
        setPadding(dp(12), dp(8), dp(12), dp(8))
    }

    private fun buildBottomNav(): LinearLayout {
        val p = pal()
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(p.surface, 0, p.hairline)
            elevation = dp(10).toFloat()
            setPadding(dp(8), dp(6), dp(8), dp(10))
        }
        // Setelan bukan tab bawah: halaman penuh dari tombol header (v1.9).
        val items = listOf("♪" to "Lagu", "▤" to "Playlist", "♥" to "Favorit")
        items.forEachIndexed { i, (icon, label) ->
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                minimumHeight = dp(52)
                isClickable = true
                background = ripple(Color.TRANSPARENT)
                setOnClickListener {
                    tab = i; groupTitle = null; openPlaylist = null
                    renderContent(); refreshNav()
                }
            }
            val active = tab == i
            cell.addView(text(icon, 17f, if (active) accent() else p.dim, bold = active).apply {
                gravity = Gravity.CENTER
            })
            cell.addView(text(label, 10.5f, if (active) accent() else p.dim, bold = active, condensed = true).apply {
                gravity = Gravity.CENTER
            })
            if (active) {
                cell.addView(View(this).apply {
                    setBackgroundColor(Themes.MUSTARD)
                }, LinearLayout.LayoutParams(dp(26), dp(3)).apply { topMargin = dp(3) })
            }
            nav.addView(cell, LinearLayout.LayoutParams(0, -2, 1f))
        }
        return nav
    }

    private fun refreshNav() {
        val parent = bottomNav.parent as? LinearLayout ?: return
        val idx = parent.indexOfChild(bottomNav)
        parent.removeView(bottomNav)
        bottomNav = buildBottomNav()
        parent.addView(bottomNav, idx)
    }

    private fun buildMiniPlayer(): LinearLayout {
        val p = pal()
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(p.bg)
            setPadding(dp(12), dp(6), dp(12), dp(4))
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(p.surfaceUp, 18, p.hairline)
            elevation = dp(6).toFloat()
            setPadding(dp(10), dp(8), dp(6), dp(8))
            minimumHeight = dp(64)
            isClickable = true
            setOnClickListener { if (Engine.current != null) openNowPlaying() }
        }
        miniCover = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageBitmap(themeFallbackCover())
            background = coverBg(p.surface, p.hairline)
            clipToOutline = true
        }
        card.addView(miniCover, LinearLayout.LayoutParams(dp(48), dp(48)))
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(4), 0)
        }
        miniTitle = text("Belum ada lagu", 12.5f, p.text, bold = true, serif = true, italic = true).apply {
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
        }
        miniArtist = text("Pilih lagu dari library", 11f, p.dim, italic = true).apply {
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
        }
        texts.addView(miniTitle); texts.addView(miniArtist)
        card.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
        miniPlay = iconButton("▶", 24f, p.text) { Engine.toggle() }
        card.addView(miniPlay)
        card.addView(iconButton("⏭", 22f, p.text) { Engine.next() })
        wrap.addView(card)
        // Garis progress tipis di bawah kartu, menyatu dengan Now Playing.
        val track = FrameLayout(this).apply {
            setBackgroundColor(p.hairline)
        }
        miniProgress = View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(accent(), Themes.MUSTARD)).apply { cornerRadius = dp(2).toFloat() }
        }
        track.addView(miniProgress, FrameLayout.LayoutParams(0, dp(4)))
        wrap.addView(track, LinearLayout.LayoutParams(-1, dp(4)).apply {
            leftMargin = dp(14); rightMargin = dp(14)
        })
        wrap.visibility = View.GONE
        return wrap
    }

    // ---------- konten ----------
    private fun renderPermission(denied: Boolean = false) {
        val p = pal()
        content.removeAllViews()
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(28), dp(28), dp(28))
        }
        themeCharBitmap()?.let {
            col.addView(ImageView(this).apply {
                setImageBitmap(it); scaleType = ImageView.ScaleType.CENTER_CROP
                background = rounded(p.surface, 20, p.hairline); clipToOutline = true
            }, LinearLayout.LayoutParams(dp(150), dp(210)))
        }
        col.addView(text("TokiPlay butuh izin lagu", 17f, p.text, bold = true, serif = true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(20), 0, dp(8))
        })
        col.addView(text(
            "Izin ini hanya untuk membaca file musik di HP kamu. " +
                "Tanpa akun, dan tidak ada yang dikirim ke mana pun. " +
                "Internet hanya dipakai bila kamu menyalakan Cari lirik online di Setelan.",
            15f, p.dim
        ).apply { gravity = Gravity.CENTER })
        if (denied) {
            col.addView(text(
                "Izin ditolak. Kamu bisa memberikannya lewat Pengaturan > Aplikasi > TokiPlay > Izin.",
                14f, Themes.MUSTARD
            ).apply { gravity = Gravity.CENTER; setPadding(0, dp(12), 0, 0) })
        }
        col.addView(primaryButton("Izinkan akses lagu") {
            requestPermissions(arrayOf(audioPermission()), 41)
        }.apply {
            (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(24)
        })
        content.addView(col, FrameLayout.LayoutParams(-1, -1))
    }

    private fun renderContent(refreshSettings: Boolean = true) {
        // Listener yang terpicu saat layar dibangun tidak boleh me-render
        // ulang di tengah pembangunan: itu rekursi freeze v1.3. Render
        // bersarang diabaikan; render berikutnya dari ketukan pengguna
        // tetap jalan normal.
        if (rendering) return
        rendering = true
        try {
            if (!hasAudioPermission()) { renderPermission(); return }
            content.removeAllViews()
            // Satu layar yang gagal dibangun tidak boleh membekukan atau
            // menutup aplikasi: tampilkan pesan, tab lain tetap bisa dibuka.
            val view = runCatching {
                when {
                    groupTitle != null -> songListScreen(groupTitle!!, groupSongs, back = true)
                    openPlaylist != null -> playlistDetailScreen(openPlaylist!!)
                    tab == 1 -> playlistScreen()
                    tab == 2 -> favoritesScreen()
                    else -> libraryScreen()
                }
            }.getOrElse {
                val pal = pal()
                text("Layar ini gagal dibuka. Coba tab lain, atau tutup dan buka lagi TokiPlay.",
                    15f, pal.dim).apply {
                    gravity = Gravity.CENTER
                    setPadding(dp(28), dp(28), dp(28), dp(28))
                }
            }
            content.addView(view, FrameLayout.LayoutParams(-1, -1))
            // Aksi di dalam Setelan yang mengubah tampilan Setelan sendiri
            // membangun ulang halamannya (scroll dipulihkan sesudah layout).
            // Aksi yang cukup diperbarui di tempat memakai
            // refreshSettings=false: Setelan tidak disentuh sama sekali,
            // scroll diam persis (aturan permanen bug scroll v1.9).
            if (settingsOpen && refreshSettings) refreshSettingsPanel()
        } finally {
            rendering = false
        }
    }

    private fun libraryScreen(): View {
        val p = pal()
        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(20))
        }
        col.addView(headerCard())
        // Pencarian
        val search = EditText(this).apply {
            hint = "Cari lagu, album, artis"
            setText(query)
            setTextColor(p.text); setHintTextColor(p.faint)
            textSize = 13f
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            background = rounded(p.surface, 24, p.hairline)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            minimumHeight = dp(48)
            setSingleLine()
            addTextChangedListener(object : android.text.TextWatcher {
                override fun afterTextChanged(s: android.text.Editable?) {
                    val q = s?.toString() ?: ""
                    if (q != query) { query = q; renderLibraryList() }
                }
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
            if (query.isNotEmpty()) setSelection(query.length)
        }
        col.addView(search, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })
        // Tab library (bisa digeser: Lagu/Album/Artis/Folder/Baru/Sering)
        val tabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(14), 0, dp(6))
        }
        listOf("Lagu", "Album", "Artis", "Folder", "Baru", "Sering").forEachIndexed { i, label ->
            val active = libTab == i
            val cell = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                minimumHeight = dp(48)
                minimumWidth = dp(56)
                isClickable = true
                background = ripple(Color.TRANSPARENT)
                setOnClickListener { libTab = i; renderContent() }
            }
            cell.addView(text(label, 11.5f, if (active) p.text else p.dim, bold = active, condensed = true))
            if (active) cell.addView(View(this).apply { setBackgroundColor(Themes.MUSTARD) },
                LinearLayout.LayoutParams(dp(30), dp(3)).apply { topMargin = dp(4) })
            tabs.addView(cell)
        }
        col.addView(android.widget.HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(tabs)
        })

        // Indikator rekaman/voice note yang disembunyikan otomatis.
        val hiddenCount = hiddenSongs().size
        if (hiddenCount > 0 || showHidden) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = rounded(p.surface, 14, p.hairline)
                setPadding(dp(14), dp(10), dp(10), dp(10))
                minimumHeight = dp(52)
            }
            row.addView(text(
                if (showHidden) "Menampilkan yang tersembunyi"
                else "$hiddenCount rekaman/voice note disembunyikan",
                14f, p.text, bold = true
            ), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(chipButton(if (showHidden) "Kembali" else "Lihat", filled = false) {
                showHidden = !showHidden
                renderContent()
            })
            col.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        libListBox = box
        col.addView(box)
        fillLibraryList(box)
        scroll.addView(col)
        // Ingat posisi scroll library antar render.
        scroll.setOnScrollChangeListener { _, _, y, _, _ -> libScrollY = y }
        if (libScrollY > 0 && query.isEmpty()) {
            scroll.post { scroll.scrollTo(0, libScrollY) }
        }
        return scroll
    }


    private fun renderLibraryList() {
        val box = libListBox ?: return
        box.removeAllViews()
        fillLibraryList(box)
    }

    private val sortLabels: List<String> get() = listOf(
        "Judul A-Z", "Artis A-Z",
        "Album A-Z", "Terbaru ditambah",
        "Durasi terpanjang", "Durasi terpendek"
    )

    private fun sortSongs(list: List<Song>): List<Song> = when (Prefs.sortMode(this)) {
        1 -> list.sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
        2 -> list.sortedWith(compareBy({ it.album.lowercase() }, { it.title.lowercase() }))
        3 -> list.sortedByDescending { it.dateAdded }
        4 -> list.sortedByDescending { it.durationMs }
        5 -> list.sortedBy { it.durationMs }
        else -> list.sortedBy { it.title.lowercase() }
    }

    private fun fillLibraryList(box: LinearLayout) {
        val p = pal()
        if (showHidden) {
            val hidden = sortSongs(hiddenSongs().filter {
                query.isBlank() || it.title.lowercase().contains(query.lowercase())
            })
            box.addView(text(
                "Ini rekaman/voice note yang disembunyikan otomatis. " +
                    "Kalau ada lagu aslimu di sini, buka menu ⋮ lalu pilih " +
                    "\"Selalu tampilkan folder ini\".",
                14f, p.dim
            ).apply { setPadding(0, dp(12), 0, dp(8)) })
            if (hidden.isEmpty()) box.addView(emptyState("Tidak ada yang tersembunyi. Library bersih."))
            hidden.take(600).forEach { song ->
                val wrap = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                wrap.addView(songRow(song, hidden))
                hiddenReason(song)?.let { reason ->
                    wrap.addView(text("Tersembunyi: $reason · ${song.folder}", 12f, Themes.MUSTARD)
                        .apply { setPadding(dp(70), 0, 0, dp(6)) })
                }
                box.addView(wrap)
            }
            return
        }
        val filtered = filteredSongs()
        when (libTab) {
            0, 4, 5 -> {
                val stats = Prefs.playStats(this)
                val list = when (libTab) {
                    4 -> filtered.filter { (stats[it.id]?.second ?: 0L) > 0 }
                        .sortedByDescending { stats[it.id]?.second ?: 0L }
                    5 -> filtered.filter { (stats[it.id]?.first ?: 0) > 0 }
                        .sortedWith(compareByDescending<Song> { stats[it.id]?.first ?: 0 }
                            .thenByDescending { stats[it.id]?.second ?: 0L })
                    else -> filtered
                }
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                row.addView(chipButton("⤨  Acak Semua", filled = true) {
                    if (list.isNotEmpty()) {
                        Engine.shuffle = true
                        Engine.playQueue(this, list.shuffled(), 0)
                    }
                })
                row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
                row.addView(text("${list.size} lagu", 13f, p.dim))
                box.addView(row, LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = dp(8); bottomMargin = dp(4)
                })
                val row2 = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                }
                if (libTab == 0) {
                    row2.addView(chipButton("Urut: " + sortLabels[Prefs.sortMode(this)], filled = false) {
                        AlertDialog.Builder(this@MainActivity)
                            .setTitle("Urutkan lagu")
                            .setSingleChoiceItems(sortLabels.toTypedArray(), Prefs.sortMode(this@MainActivity)) { d, which ->
                                Prefs.setSortMode(this@MainActivity, which)
                                d.dismiss(); renderLibraryList()
                            }
                            .setNegativeButton("Batal", null)
                            .show()
                    }.apply { (layoutParams as? LinearLayout.LayoutParams)?.rightMargin = dp(8) })
                } else {
                    row2.addView(text(
                        if (libTab == 4) "Terakhir kamu putar, data lokal saja."
                        else "Paling sering kamu putar, data lokal saja.",
                        13f, p.dim))
                    row2.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
                }
                row2.addView(chipButton(if (Prefs.gridMode(this)) "☰ List" else "▦ Grid", filled = false) {
                    Prefs.setGridMode(this@MainActivity, !Prefs.gridMode(this@MainActivity))
                    renderLibraryList()
                })
                box.addView(row2, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
                val emptyMsg = when {
                    list.isNotEmpty() -> null
                    query.isNotEmpty() -> "Tidak ketemu untuk \"$query\"."
                    libTab == 4 -> "Belum ada riwayat putar.\nPutar satu lagu, nanti muncul di sini."
                    libTab == 5 -> "Belum ada lagu yang sering diputar."
                    songs.isEmpty() -> "Belum ada lagu di HP ini.\nSimpan file musik lalu buka lagi TokiPlay."
                    else -> "Semua lagu tersembunyi oleh filter folder/durasi/rekaman.\nLonggarkan di Setelan > Library bersih."
                }
                if (emptyMsg != null) box.addView(emptyState(emptyMsg))
                else renderSongCollection(box, list, showCounts = libTab == 5)
            }
            else -> {
                val grouped = when (libTab) {
                    1 -> filtered.groupBy { it.album }
                    2 -> filtered.groupBy { it.artist }
                    else -> filtered.groupBy { it.folder }
                }
                val groups = when (Prefs.sortMode(this)) {
                    3 -> grouped.entries.sortedByDescending { e -> e.value.maxOf { it.dateAdded } }
                    4 -> grouped.entries.sortedByDescending { e -> e.value.sumOf { it.durationMs } }
                    5 -> grouped.entries.sortedBy { e -> e.value.sumOf { it.durationMs } }
                    else -> grouped.entries.sortedBy { it.key.lowercase() }
                }
                if (groups.isEmpty()) box.addView(emptyState("Belum ada isinya."))
                groups.forEach { (name, list) -> box.addView(groupRow(name, sortSongs(list))) }
            }
        }
    }

    private fun renderSongCollection(box: LinearLayout, list: List<Song>, showCounts: Boolean = false) {
        val p = pal()
        val shown = list.take(600)
        if (Prefs.gridMode(this)) {
            var i = 0
            while (i < shown.size) {
                val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                for (c in 0..1) {
                    val song = shown.getOrNull(i + c)
                    if (song == null) {
                        row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f).apply {
                            if (c == 0) rightMargin = dp(10)
                        })
                    } else {
                        row.addView(gridCard(song, list), LinearLayout.LayoutParams(0, -2, 1f).apply {
                            if (c == 0) rightMargin = dp(10)
                            bottomMargin = dp(10)
                        })
                    }
                }
                box.addView(row)
                i += 2
            }
        } else {
            val stats = if (showCounts) Prefs.playStats(this) else emptyMap()
            shown.forEach { song ->
                if (showCounts) {
                    val wrap = LinearLayout(this).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                    }
                    wrap.addView(songRow(song, list), LinearLayout.LayoutParams(0, -2, 1f))
                    wrap.addView(text("${stats[song.id]?.first ?: 0}×", 13f, Themes.MUSTARD, bold = true))
                    box.addView(wrap)
                } else box.addView(songRow(song, list))
            }
        }
        if (list.size > 600) box.addView(text(
            "Menampilkan 600 pertama. Pakai pencarian untuk sisanya.", 13f, p.dim
        ).apply { setPadding(0, dp(10), 0, 0) })
    }

    private fun gridCard(song: Song, queueList: List<Song>): View {
        val p = pal()
        val playing = Engine.current?.id == song.id
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(p.surface, 16, if (playing) accent() else p.hairline)
            setPadding(dp(10), dp(10), dp(10), dp(10))
            isClickable = true
            setOnClickListener {
                Engine.playQueue(this@MainActivity, queueList,
                    queueList.indexOf(song).coerceAtLeast(0))
            }
            setOnLongClickListener { songMenu(song); true }
        }
        val cover = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = coverBg(p.surfaceUp, p.hairline)
            clipToOutline = true
        }
        CoverLoader.load(this, song, cover, themeFallbackCover())
        card.addView(cover, LinearLayout.LayoutParams(-1, dp(when (Prefs.density(this)) { 0 -> 96; 2 -> 148; else -> 120 })))
        card.addView(text(song.title, 13f, if (playing) accent() else p.text, bold = true).apply {
            maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(0, dp(8), 0, 0)
        })
        card.addView(text("${dispArtist(song)} · ${song.formatLabel}", 11f, p.dim, italic = true).apply {
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
        })
        return card
    }

    private fun headerCard(): View {
        val p = pal()
        val frame = FrameLayout(this).apply {
            background = rounded(p.surface, 22, p.hairline)
            elevation = dp(4).toFloat()
            clipToOutline = true
        }
        frame.addView(AnimeBgView(this).apply { accent = accent() },
            FrameLayout.LayoutParams(-1, -1))
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(14), dp(12), dp(12), dp(12))
        }
        row.addView(settingsButton().apply {
            layoutParams = LinearLayout.LayoutParams(-2, -2).apply {
                rightMargin = dp(10)
            }
        })
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        titleRow.addView(text("◉ ", 16f, accent(), bold = true))
        titleRow.addView(text("Toki", 18f, p.text, bold = true, serif = true, italic = true))
        titleRow.addView(text("Play", 18f, accent(), bold = true, serif = true, italic = true))
        titleRow.addView(text("  ✦", 12f, Themes.MUSTARD))
        texts.addView(titleRow)
        texts.addView(text(
            "Tema: ${Themes.names[Prefs.theme(this)]} · " +
                listOf("Cincin Jam", "Panel Manga", "Visualizer")[Prefs.npLayout(this)], 11.5f,
            if (p.dark) Color.parseColor("#F2A7C3") else Color.parseColor("#C24E78"), serif = true, italic = true)
            .apply { setPadding(0, dp(6), 0, 0) })
        texts.addView(text("Lagu dari penyimpanan HP\nTanpa iklan · tanpa akun", 11f, p.dim, italic = true)
            .apply { setPadding(0, dp(4), 0, 0) })
        row.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
        (customBitmap() ?: themeCharBitmap())?.let {
            row.addView(ImageView(this).apply {
                setImageBitmap(it); scaleType = ImageView.ScaleType.CENTER_CROP
                background = rounded(p.surfaceUp, 14, p.hairline); clipToOutline = true
                contentDescription = if (customBitmap() != null) "Foto custom kamu"
                    else Themes.charNames[Prefs.theme(this@MainActivity)]
            }, LinearLayout.LayoutParams(dp(72), dp(92)))
        }
        frame.addView(row)
        return frame
    }

    /** Alasan lagu disembunyikan otomatis, atau null bila tampil. */
    private fun hiddenReason(song: Song): String? =
        hiddenReason(song, Prefs.hideRecordings(this), Prefs.keepFolders(this))

    private fun hiddenReason(song: Song, hide: Boolean, keep: Set<String>): String? {
        if (!hide) return null
        if (song.folderKey in keep) return null
        return SongDetector.recordingReason(song)
    }

    // Prefs dibaca sekali untuk seluruh daftar, bukan sekali per lagu:
    // library besar tidak boleh membuat Setelan/library tersendat.
    private fun hiddenSongs(): List<Song> {
        val hide = Prefs.hideRecordings(this)
        if (!hide) return emptyList()
        val keep = Prefs.keepFolders(this)
        return songs.filter { hiddenReason(it, hide, keep) != null }
    }

    /**
     * Lagu yang tampil di library: mode folder + durasi minimum +
     * auto-detect rekaman. Mode 0 (lama): semua kecuali folder
     * terkecuali. Mode 1 (v2.2, include-only): hanya folder yang
     * dipilih; pilihan eksplisit itu juga mengalahkan deteksi
     * rekaman otomatis (pengguna sendiri yang memilih foldernya),
     * durasi minimum tetap berlaku. Mode 1 tapi belum ada folder
     * dipilih = tampil semua (jangan sampai library kosong
     * membingungkan sebelum pengguna sempat memilih).
     */
    private fun visibleSongs(): List<Song> {
        val includeMode = Prefs.folderMode(this) == 1
        val included = if (includeMode) Prefs.includedFolders(this) else emptySet()
        val excluded = if (includeMode) emptySet() else Prefs.excludedFolders(this)
        val hide = Prefs.hideRecordings(this)
        val keep = if (hide) Prefs.keepFolders(this) else emptySet()
        val minMs = Prefs.minDurSec(this) * 1000L
        return songs.filter {
            val folderOk = if (includeMode && included.isNotEmpty())
                it.folderKey in included else it.folderKey !in excluded
            val chosen = includeMode && it.folderKey in included
            folderOk && it.durationMs >= minMs &&
                (chosen || hiddenReason(it, hide, keep) == null)
        }
    }

    private fun filteredSongs(): List<Song> {
        val base = visibleSongs()
        val found = if (query.isBlank()) base else {
            val q = query.lowercase()
            base.filter {
                it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) ||
                    it.album.lowercase().contains(q)
            }
        }
        return sortSongs(found)
    }

    private fun songRow(song: Song, queueList: List<Song>): View {
        val p = pal()
        val playing = Engine.current?.id == song.id
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(rowMinHeightDp())
            setPadding(dp(6), dp(6), dp(2), dp(6))
            background = if (playing) rounded(p.surfaceUp, 14, p.hairline) else ripple(Color.TRANSPARENT)
            isClickable = true
            setOnClickListener {
                Engine.playQueue(this@MainActivity, queueList, queueList.indexOf(song).coerceAtLeast(0))
            }
            setOnLongClickListener { songMenu(song); true }
        }
        if (playing) row.addView(View(this).apply { setBackgroundColor(accent()) },
            LinearLayout.LayoutParams(dp(3), dp(44)).apply { rightMargin = dp(6) })
        val cover = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = coverBg(p.surface, p.hairline)
            clipToOutline = true
        }
        CoverLoader.load(this, song, cover, themeFallbackCover())
        row.addView(cover, LinearLayout.LayoutParams(dp(rowCoverDp()), dp(rowCoverDp())))
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), 0, dp(4), 0)
        }
        texts.addView(text(song.title, 13.5f, if (playing) accent() else p.text, bold = true).apply {
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
        })
        texts.addView(text(dispArtist(song), 11f, p.dim, italic = true).apply {
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(0, dp(1), 0, 0)
        })
        texts.addView(text(song.formatLabel, 9.5f, Themes.MUSTARD, bold = true, mono = true).apply {
            maxLines = 1
            setPadding(0, dp(2), 0, 0)
        })
        row.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
        if (playing) row.addView(text(if (Engine.isPlaying) "▮▮▮" else "▮", 13f, Themes.MUSTARD, bold = true))
        row.addView(text(fmtTime(song.durationMs), 10.5f, p.dim, mono = true).apply {
            setPadding(dp(8), 0, dp(2), 0)
        })
        row.addView(iconButton("⋮", 20f, p.dim) { songMenu(song) })
        return row
    }

    private fun groupRow(name: String, list: List<Song>): View {
        val p = pal()
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(rowMinHeightDp())
            setPadding(dp(6), dp(6), dp(8), dp(6))
            background = ripple(Color.TRANSPARENT)
            isClickable = true
            setOnClickListener {
                groupTitle = name; groupSongs = list; renderContent()
            }
        }
        val cover = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = coverBg(p.surface, p.hairline); clipToOutline = true
        }
        list.firstOrNull()?.let { CoverLoader.load(this, it, cover, themeFallbackCover()) }
        row.addView(cover, LinearLayout.LayoutParams(dp(rowCoverDp()), dp(rowCoverDp())))
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0)
        }
        texts.addView(text(name, 13.5f, p.text, bold = true).apply {
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
        })
        texts.addView(text("${list.size} lagu", 11f, p.dim, italic = true))
        row.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(text("›", 22f, p.faint))
        return row
    }

    private fun songListScreen(title: String, list: List<Song>, back: Boolean): View {
        val p = pal()
        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(20))
        }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        if (back) head.addView(iconButton("‹", 28f, p.text) { groupTitle = null; renderContent() })
        head.addView(text(title, 17f, p.text, bold = true, serif = true).apply {
            maxLines = 2
        }, LinearLayout.LayoutParams(0, -2, 1f))
        col.addView(head)
        col.addView(chipButton("▶  Putar semua", filled = true) {
            if (list.isNotEmpty()) Engine.playQueue(this, list, 0)
        }.apply {
            (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(12)
        })
        if (list.isEmpty()) col.addView(emptyState("Belum ada lagu di sini."))
        list.take(600).forEach { col.addView(songRow(it, list)) }
        scroll.addView(col)
        return scroll
    }

    private fun songMenu(song: Song) {
        val fav = Prefs.favorites(this).contains(song.id)
        val hidden = hiddenReason(song) != null
        val kept = song.folderKey in Prefs.keepFolders(this)
        val items = arrayOf(
            "Putar berikutnya", "Tambah ke antrean",
            if (fav) "Hapus dari Favorit" else "Tambah ke Favorit",
            "Tambah ke playlist",
            "Detail lagu",
            when {
                hidden -> "Selalu tampilkan folder ini"
                kept -> "Ikuti deteksi otomatis lagi"
                else -> "Sembunyikan folder ini"
            }
        )
        AlertDialog.Builder(this)
            .setTitle(song.title)
            .setItems(items) { _, which ->
                when (which) {
                    0 -> { Engine.init(this); Engine.playNextInQueue(song); toast("Diputar berikutnya") }
                    1 -> { Engine.init(this); Engine.addToQueue(song); toast("Masuk antrean") }
                    2 -> {
                        val now = Prefs.toggleFavorite(this, song.id)
                        toast(if (now) "Masuk Favorit ♥" else "Keluar dari Favorit")
                        if (tab == 2) renderContent()
                        refreshNowPlaying()
                    }
                    3 -> addToPlaylistDialog(song)
                    4 -> songDetailDialog(song)
                    5 -> {
                        val keep = Prefs.keepFolders(this)
                        val excl = Prefs.excludedFolders(this)
                        when {
                            hidden -> {
                                keep.add(song.folderKey); excl.remove(song.folderKey)
                                toast("Folder ${song.folder} selalu ditampilkan")
                            }
                            kept -> {
                                keep.remove(song.folderKey)
                                toast("Folder ${song.folder} ikut deteksi otomatis lagi")
                            }
                            else -> {
                                excl.add(song.folderKey); keep.remove(song.folderKey)
                                // Mode hanya-folder-ini: sembunyi =
                                // keluarkan dari daftar terpilih.
                                if (Prefs.folderMode(this) == 1) {
                                    val inc = Prefs.includedFolders(this)
                                    inc.remove(song.folderKey)
                                    Prefs.setIncludedFolders(this, inc)
                                }
                                toast("Folder ${song.folder} disembunyikan dari library")
                            }
                        }
                        Prefs.setKeepFolders(this, keep)
                        Prefs.setExcludedFolders(this, excl)
                        renderContent()
                    }
                }
            }
            .show()
    }

    private fun addToPlaylistDialog(song: Song) {
        val lists = Prefs.playlists(this)
        val names = (lists.map { it.first } + "+ Playlist baru").toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Tambah ke playlist")
            .setItems(names) { _, which ->
                if (which == lists.size) {
                    createPlaylistDialog { name ->
                        val all = Prefs.playlists(this)
                        all.add(name to mutableListOf(song.id))
                        Prefs.savePlaylists(this, all)
                        toast("Masuk playlist $name")
                    }
                } else {
                    val all = Prefs.playlists(this)
                    if (!all[which].second.contains(song.id)) all[which].second.add(song.id)
                    Prefs.savePlaylists(this, all)
                    toast("Masuk playlist ${all[which].first}")
                }
            }
            .show()
    }

    private fun createPlaylistDialog(onCreated: (String) -> Unit) {
        val input = EditText(this).apply { hint = "Nama playlist, mis. Koplo Malam Ini" }
        AlertDialog.Builder(this)
            .setTitle("Playlist baru")
            .setView(input)
            .setPositiveButton("Buat") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) onCreated(name)
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun playlistScreen(): View {
        val p = pal()
        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(20))
        }
        val plHead = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        plHead.addView(text("Playlist", 26f, p.text, bold = true, serif = true),
            LinearLayout.LayoutParams(0, -2, 1f))
        plHead.addView(settingsButton())
        col.addView(plHead)
        col.addView(text("Buatanmu sendiri, tersimpan di HP ini saja.", 14f, p.dim)
            .apply { setPadding(0, dp(4), 0, dp(14)) })
        col.addView(primaryButton("+ Playlist baru") {
            createPlaylistDialog { name ->
                val all = Prefs.playlists(this)
                if (all.none { it.first == name }) {
                    all.add(name to mutableListOf())
                    Prefs.savePlaylists(this, all)
                }
                renderContent()
            }
        })
        val lists = Prefs.playlists(this)
        if (lists.isEmpty()) col.addView(emptyState(
            "Belum ada playlist.\nBuat satu, lalu tambahkan lagu lewat menu ⋮."
        ))
        lists.forEach { (name, ids) ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(68)
                background = rounded(p.surface, 18, p.hairline)
                elevation = dp(3).toFloat()
                setPadding(dp(14), dp(10), dp(8), dp(10))
                isClickable = true
                setOnClickListener { openPlaylist = name; renderContent() }
                setOnLongClickListener {
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle(name)
                        .setMessage("Hapus playlist ini? Lagunya tetap ada di library.")
                        .setPositiveButton("Hapus") { _, _ ->
                            val all = Prefs.playlists(this@MainActivity)
                            all.removeAll { it.first == name }
                            Prefs.savePlaylists(this@MainActivity, all)
                            renderContent()
                        }
                        .setNegativeButton("Batal", null)
                        .show()
                    true
                }
            }
            row.addView(text("☰", 22f, accent(), bold = true))
            val texts = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(14), 0, 0, 0)
            }
            texts.addView(text(name, 17f, p.text, bold = true))
            texts.addView(text("${ids.size} lagu · ketuk lama untuk hapus", 13f, p.dim))
            row.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(text("›", 22f, p.faint))
            col.addView(row, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        }
        scroll.addView(col)
        return scroll
    }

    private fun playlistDetailScreen(name: String): View {
        val ids = Prefs.playlists(this).firstOrNull { it.first == name }?.second ?: emptyList()
        val byId = songs.associateBy { it.id }
        val list = ids.mapNotNull { byId[it] }
        val p = pal()
        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(20))
        }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(iconButton("‹", 28f, p.text) { openPlaylist = null; renderContent() })
        head.addView(text(name, 22f, p.text, bold = true, serif = true),
            LinearLayout.LayoutParams(0, -2, 1f))
        col.addView(head)
        col.addView(chipButton("▶  Putar semua", filled = true) {
            if (list.isNotEmpty()) Engine.playQueue(this, list, 0)
        }.apply { (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(12) })
        if (list.isEmpty()) col.addView(emptyState(
            "Playlist ini masih kosong.\nTambahkan lagu lewat menu ⋮ di library."
        ))
        list.forEach { song ->
            val rowWrap = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            rowWrap.addView(songRow(song, list), LinearLayout.LayoutParams(0, -2, 1f))
            rowWrap.addView(iconButton("✕", 18f, p.dim) {
                val all = Prefs.playlists(this)
                all.firstOrNull { it.first == name }?.second?.remove(song.id)
                Prefs.savePlaylists(this, all)
                renderContent()
            })
            col.addView(rowWrap)
        }
        scroll.addView(col)
        return scroll
    }

    private fun favoritesScreen(): View {
        val favIds = Prefs.favorites(this)
        val list = songs.filter { favIds.contains(it.id) }
        val p = pal()
        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(20))
        }
        val favHead = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        favHead.addView(text("Favorit ♥", 26f, p.text, bold = true, serif = true),
            LinearLayout.LayoutParams(0, -2, 1f))
        favHead.addView(settingsButton())
        col.addView(favHead)
        col.addView(text("${list.size} lagu kesayanganmu.", 14f, p.dim)
            .apply { setPadding(0, dp(4), 0, dp(12)) })
        if (list.isNotEmpty()) col.addView(chipButton("▶  Putar semua", filled = true) {
            Engine.playQueue(this, list, 0)
        })
        if (list.isEmpty()) col.addView(emptyState(
            "Belum ada favorit.\nKetuk dua kali cover di Now Playing, atau pakai menu ⋮."
        ))
        list.forEach { col.addView(songRow(it, list)) }
        scroll.addView(col)
        return scroll
    }

    // ---------- setelan: tema, equalizer, sleep, warung ----------
    private fun settingsScreen(): View {
        val p = pal()
        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(24))
        }
        val setHead = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        setHead.addView(iconButton("‹", 24f, p.text) { closeSettings() }.apply {
            contentDescription = "Kembali"
        })
        val setTexts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        setTexts.addView(text("Setelan", 17f, p.text, bold = true, serif = true))
        setTexts.addView(text("Tampilan, putaran, library, lirik, dan data. " +
            "Berlaku seketika, tanpa restart.", 11.5f, p.dim, serif = true, italic = true))
        setHead.addView(setTexts, LinearLayout.LayoutParams(0, -2, 1f))
        col.addView(setHead)

        // Kelompok Setelan (v1.9.1, mockup r2): halaman penuh biasa,
        // label seksi mono renggang + garis pemisah, TANPA kartu
        // dijejalkan dan tanpa sidebar drawer. Menu compact dan lega.
        var group: LinearLayout = col
        fun beginGroup(title: String, sub: String) {
            val head = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply {
                    topMargin = dp(20)
                }
            }
            head.addView(text(title.uppercase(), 10.5f, Themes.MUSTARD,
                bold = true, mono = true).apply {
                letterSpacing = 0.18f
            })
            head.addView(View(this).apply { setBackgroundColor(p.hairline) },
                LinearLayout.LayoutParams(0, dp(1), 1f).apply {
                    leftMargin = dp(10)
                })
            col.addView(head)
            col.addView(text(sub, 11f, p.dim, italic = true).apply {
                setPadding(0, dp(3), 0, dp(2))
            })
            group = col
        }
        fun subTitle(t: String) {
            group.addView(text(t, 13f, p.text, bold = true).apply {
                setPadding(0, dp(14), 0, dp(6))
            })
        }

        beginGroup("Tampilan", "Tema, aksen, mode, dan bentuk Now Playing.")
        subTitle("Tema")
        group.addView(text("Berlaku seketika, tanpa restart, tanpa akun.", 11f, p.dim, italic = true))
        val themeGrid = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        for (r in 0..2) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            for (cIdx in 0..1) {
                val i = r * 2 + cIdx
                row.addView(themeCard(i), LinearLayout.LayoutParams(0, -2, 1f).apply {
                    if (cIdx == 0) rightMargin = dp(10)
                    topMargin = dp(12)
                })
            }
            themeGrid.addView(row)
        }
        group.addView(themeGrid)

        subTitle("Warna aksen")
        val dots = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        Themes.accents.forEach { color ->
            val selected = accent() == color
            val dot = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(color)
                    if (selected) setStroke(dp(3), p.text)
                }
                isClickable = true
                contentDescription = "Aksen"
                setOnClickListener {
                    Prefs.setAccent(this@MainActivity, color)
                    rebuildShell()
                }
            }
            // Area sentuh 48dp walau titik visualnya lebih kecil.
            val holder = FrameLayout(this).apply {
                isClickable = true
                setOnClickListener {
                    Prefs.setAccent(this@MainActivity, color)
                    rebuildShell()
                }
                addView(dot, FrameLayout.LayoutParams(dp(34), dp(34), Gravity.CENTER))
            }
            dots.addView(holder, LinearLayout.LayoutParams(dp(48), dp(48)))
        }
        group.addView(dots)

        subTitle("Mode")
        val modes = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(p.surface, 24, p.hairline)
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }
        listOf("Gelap", "Terang", "Otomatis").forEachIndexed { i, label ->
            val active = Prefs.mode(this) == i
            val cell = text(label, 11.5f, if (active) onAccent() else p.dim, bold = active, condensed = true).apply {
                gravity = Gravity.CENTER
                minimumHeight = dp(44)
                background = if (active) rounded(accent(), 20) else ripple(Color.TRANSPARENT)
                isClickable = true
                setOnClickListener {
                    Prefs.setMode(this@MainActivity, i)
                    rebuildShell()
                }
            }
            modes.addView(cell, LinearLayout.LayoutParams(0, -2, 1f))
        }
        group.addView(modes)

        val coverRow = settingRow("Warna latar ikuti cover",
            "Latar Now Playing menyesuaikan cover lagu.", Prefs.coverBg(this)) { checked ->
            Prefs.setCoverBg(this, checked)
            refreshNowPlaying()
        }
        group.addView(coverRow)
        val charRow = settingRow("Karakter latar tema",
            "Tiap tema punya karakter latarnya sendiri di Library dan Now Playing. " +
                "Mati = latar polos. Teks tetap dijaga kontrasnya.",
            Prefs.charBg(this)) { checked ->
            Prefs.setCharBg(this, checked)
            rebuildShell()
        }
        group.addView(charRow)

        subTitle("Tema custom foto sendiri")
        group.addView(text(
            "Pakai foto kamu sendiri sebagai background Library dan Now Playing, " +
                "menggantikan karakter tema. Foto disalin ke dalam aplikasi saja, " +
                "tidak diunggah ke mana pun, dan teks tetap dijaga kontrasnya.",
            11f, p.dim, italic = true))
        customBitmap()?.let { bmp ->
            group.addView(ImageView(this).apply {
                setImageBitmap(bmp); scaleType = ImageView.ScaleType.CENTER_CROP
                background = rounded(p.surface, 16, accent()); clipToOutline = true
                contentDescription = "Pratinjau foto custom kamu"
            }, LinearLayout.LayoutParams(-1, dp(150)).apply { topMargin = dp(12) })
            group.addView(text(
                if (Prefs.charBg(this)) "Foto custom sedang dipakai sebagai background."
                else "Foto custom tersimpan, tapi saklar Karakter latar tema sedang mati.",
                11f, accent(), bold = true).apply { setPadding(0, dp(8), 0, 0) })
        }
        group.addView(primaryButton(
            if (customBitmap() != null) "🖼  Ganti foto background" else "🖼  Pilih foto background"
        ) {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "image/*"
            }
            runCatching { startActivityForResult(intent, 55) }
                .onFailure { toast("Tidak ada aplikasi galeri/file untuk memilih foto") }
        }.apply { (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(12) })
        if (customBgFile().exists()) {
            group.addView(chipButton("Hapus foto custom, kembali ke karakter tema",
                filled = false) {
                runCatching { customBgFile().delete() }
                Prefs.setUseCustomBg(this@MainActivity, false)
                customBmpCache = null
                toast("Foto custom dihapus, karakter tema kembali")
                rebuildShell()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) }
            })
        }

        subTitle("Now Playing & library")
        group.addView(text("Layout", 13f, p.text, bold = true).apply {
            setPadding(0, dp(6), 0, dp(8))
        })
        group.addView(equalChipRow(
            listOf("Cincin Jam", "Panel Manga", "Visualizer"),
            Prefs.npLayout(this)
        ) { i -> Prefs.setNpLayout(this@MainActivity, i); rebuildShell() })
        group.addView(text(
            when (Prefs.npLayout(this)) {
                1 -> "Panel Manga: satu panel utuh berbingkai tinta, gambar besar mengisi panel dengan crop cerdas menjaga wajah, judul menyatu di strip caption panel."
                2 -> "Visualizer Dominan: cover mengecil, visualizer jadi panggung utama."
                else -> "Cincin Jam: cover besar dikelilingi penanda jam, sidik jari Toki."
            }, 11f, p.dim, italic = true
        ).apply { setPadding(0, dp(8), 0, 0) })
        group.addView(text("Bentuk cover", 13f, p.text, bold = true).apply {
            setPadding(0, dp(16), 0, dp(8))
        })
        group.addView(equalChipRow(
            listOf("Membulat", "Lingkaran", "Persegi"),
            Prefs.coverShape(this)
        ) { i -> Prefs.setCoverShape(this@MainActivity, i); rebuildShell() })
        group.addView(text("Kepadatan library", 13f, p.text, bold = true).apply {
            setPadding(0, dp(16), 0, dp(8))
        })
        group.addView(equalChipRow(
            listOf("Ringkas", "Nyaman", "Lega"),
            Prefs.density(this)
        ) { i -> Prefs.setDensity(this@MainActivity, i); rebuildShell() })

        beginGroup("Putaran", "Equalizer, sleep timer, kecepatan, dan suara lanjutan.")
        subTitle("Equalizer")
        val eqRow = settingRow("Equalizer aktif",
            "Matikan bila suara terasa aneh di perangkatmu.", Prefs.eqEnabled(this)) { checked ->
            Prefs.setEqEnabled(this, checked)
            Engine.applyEffects(this)
        }
        group.addView(eqRow)
        val presets = linkedMapOf(
            "Koplo" to intArrayOf(70, 45, 10, 35, 55),
            "Datar" to intArrayOf(0, 0, 0, 0, 0),
            "Vokal" to intArrayOf(-20, 10, 65, 55, 20),
            "Bass" to intArrayOf(90, 65, 0, -10, 10),
            "Galau" to intArrayOf(25, 15, 40, 30, 45)
        )
        val presetRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val presetScroll = android.widget.HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            addView(presetRow)
        }
        // Chip preset + slider band diperbarui di tempat (v1.9.1):
        // menyetel equalizer tidak membangun ulang Setelan, scroll diam.
        val presetChips = mutableListOf<Pair<String, TextView>>()
        val bandSeeks = mutableListOf<SeekBar>()
        presets.forEach { (name, bands) ->
            val chip = chipButton(name, filled = Prefs.eqPreset(this) == name) {
                Prefs.setEqBands(this, bands)
                Prefs.setEqPreset(this, name)
                Prefs.setEqEnabled(this, true)
                Engine.applyEffects(this)
                presetChips.forEach { (n, c) -> styleChip(c, n == name) }
                bandSeeks.forEachIndexed { idx, seek -> seek.progress = bands[idx] + 100 }
            }.apply {
                (layoutParams as? LinearLayout.LayoutParams)?.rightMargin = dp(8)
            }
            presetChips.add(name to chip)
            presetRow.addView(chip)
        }
        group.addView(presetScroll, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        val bandLabels = listOf("60Hz", "230Hz", "910Hz", "3.6k", "14k")
        val bands = Prefs.eqBands(this)
        bandLabels.forEachIndexed { i, label ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(48)
            }
            row.addView(text(label, 10f, p.dim, mono = true).apply { width = dp(52) })
            val seek = SeekBar(this).apply {
                max = 200
                progress = bands[i] + 100
                progressTintList = ColorStateList.valueOf(accent())
                progressBackgroundTintList = ColorStateList.valueOf(p.hairline)
                splitTrack = false
                thumbTintList = ColorStateList.valueOf(Themes.MUSTARD)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: SeekBar?, v: Int, fromUser: Boolean) {
                        if (!fromUser) return
                        val cur = Prefs.eqBands(this@MainActivity)
                        cur[i] = v - 100
                        Prefs.setEqBands(this@MainActivity, cur)
                        Prefs.setEqPreset(this@MainActivity, "Kustom")
                        Engine.applyEffects(this@MainActivity)
                        // Preset tidak lagi murni: chip preset dimatikan
                        // di tempat, tanpa rebuild, scroll tidak bergerak.
                        presetChips.forEach { (_, c) -> styleChip(c, false) }
                    }
                    override fun onStartTrackingTouch(sb: SeekBar?) {}
                    override fun onStopTrackingTouch(sb: SeekBar?) {}
                })
            }
            bandSeeks.add(seek)
            row.addView(seek, LinearLayout.LayoutParams(0, -2, 1f))
            group.addView(row)
        }
        val bassRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(48)
        }
        bassRow.addView(text("Bass", 10f, p.dim, mono = true).apply { width = dp(52) })
        bassRow.addView(SeekBar(this).apply {
            max = 100
            progress = Prefs.bass(this@MainActivity)
            progressTintList = ColorStateList.valueOf(accent())
            progressBackgroundTintList = ColorStateList.valueOf(pal().hairline)
            splitTrack = false
            thumbTintList = ColorStateList.valueOf(Themes.MUSTARD)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, v: Int, fromUser: Boolean) {
                    if (fromUser) { Prefs.setBass(this@MainActivity, v); Engine.applyEffects(this@MainActivity) }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }, LinearLayout.LayoutParams(0, -2, 1f))
        group.addView(bassRow)
        group.addView(text("Preset Koplo: kendang lebih nendang, vokal tetap jelas.", 11f, p.dim, italic = true))

        subTitle("Sleep timer")
        val sleepRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(0, 15, 30, 45, 60).forEach { min ->
            val active = min > 0 && Engine.sleepAtMs > System.currentTimeMillis() &&
                abs((Engine.sleepAtMs - System.currentTimeMillis()) / 60000 - min) <= 1
            sleepRow.addView(chipButton(if (min == 0) "Mati" else "${min}m", filled = active) {
                Engine.setSleepTimer(min)
                toast(if (min == 0) "Sleep timer mati" else "Berhenti pelan-pelan dalam $min menit")
                renderContent()
            }.apply {
                // Lima chip berbagi lebar layar sama rata (v1.6):
                // chip 60m tidak lagi terpotong di tepi kanan.
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply {
                    if (min != 60) rightMargin = dp(8)
                }
                setPadding(dp(6), dp(10), dp(6), dp(10))
                maxLines = 1
            })
        }
        group.addView(sleepRow, LinearLayout.LayoutParams(-1, -2))
        if (Engine.sleepAtMs > System.currentTimeMillis()) {
            val remain = (Engine.sleepAtMs - System.currentTimeMillis()) / 60000
            group.addView(text("Sleep timer jalan, sisa sekitar $remain menit.", 11f, p.dim, italic = true)
                .apply { setPadding(0, dp(8), 0, 0) })
        }
        val sleepNs = listOf(1, 2, 3, 5)
        group.addView(equalChipRow(
            listOf("Akhir lagu", "2 lagu", "3 lagu", "5 lagu"),
            sleepNs.indexOf(Engine.sleepSongsLeft)
        ) { i ->
            val n = sleepNs[i]
            Engine.setSleepSongs(n)
            toast(if (n == 1) "Berhenti di akhir lagu ini"
                  else "Berhenti setelah $n lagu selesai")
            renderContent()
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        if (Engine.sleepSongsLeft > 0) {
            group.addView(text("Sleep timer lagu jalan, sisa ${Engine.sleepSongsLeft} lagu.", 11f, p.dim, italic = true)
                .apply { setPadding(0, dp(8), 0, 0) })
        }

        subTitle("Suara lanjutan")
        // Gapless v2.0: saklar default mati, nilai awal sebelum
        // listener (settingRow), mengubahnya tidak me-render ulang
        // Setelan jadi scroll tetap diam.
        val gaplessRow = settingRow("Gapless",
            "Menyala: lagu berikutnya disiapkan lebih awal supaya transisi " +
                "antar lagu tanpa jeda, album live paling terasa. Shuffle tetap " +
                "acak; repeat satu lagu, A-B, dan sleep timer akhir lagu ini " +
                "memakai transisi biasa. Indikator ⚡ GAPLESS di Now " +
                "Playing menyala bila sudah terpasang. Mati: perilaku " +
                "seperti sebelumnya.",
            Prefs.gapless(this)) { checked ->
            Prefs.setGapless(this, checked)
            Engine.refreshGapless()
        }
        group.addView(gaplessRow)
        val autoRow = settingRow("Lanjut putar otomatis saat dibuka",
            "Mati: antrean terakhir pulih dalam keadaan pause, kamu yang menekan play. " +
                "Menyala: lagu langsung bunyi saat aplikasi dibuka lagi.",
            Prefs.autoResumePlay(this)) { checked ->
            Prefs.setAutoResumePlay(this, checked)
        }
        group.addView(autoRow)
        val headsetRow = settingRow("Pause saat headset dicabut",
            "Supaya lagu tidak tiba-tiba bunyi dari speaker.", Prefs.headsetPause(this)) { checked ->
            Prefs.setHeadsetPause(this, checked)
        }
        group.addView(headsetRow)
        val btRow = settingRow("Lanjut saat Bluetooth tersambung",
            "Hanya bila tadi pause karena headset dicabut.", Prefs.btResume(this)) { checked ->
            Prefs.setBtResume(this, checked)
        }
        group.addView(btRow)
        group.addView(sliderRow("Kecepatan", "${Prefs.speedPct(this)}%", 150,
            Prefs.speedPct(this) - 50) { v ->
            Prefs.setSpeedPct(this, v + 50); Engine.applySpeedPitch()
            "${v + 50}%"
        })
        group.addView(sliderRow("Pitch", "${Prefs.pitchPct(this)}%", 150,
            Prefs.pitchPct(this) - 50) { v ->
            Prefs.setPitchPct(this, v + 50); Engine.applySpeedPitch()
            "${v + 50}%"
        })
        group.addView(chipButton("Reset kecepatan & pitch", filled = false) {
            Prefs.setSpeedPct(this@MainActivity, 100)
            Prefs.setPitchPct(this@MainActivity, 100)
            Engine.applySpeedPitch(); renderContent()
        }.apply { (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(6) })
        group.addView(sliderRow("Balance", balanceLabel(Prefs.balance(this)), 200,
            Prefs.balance(this) + 100) { v ->
            Prefs.setBalance(this, v - 100); Engine.applyVolume()
            balanceLabel(v - 100)
        })
        group.addView(sliderRow("Virtualizer", "${Prefs.virtualizer(this)}%", 100,
            Prefs.virtualizer(this)) { v ->
            Prefs.setVirtualizer(this, v); Engine.applyEffects(this)
            "$v%"
        })
        group.addView(text("Reverb", 13f, p.text, bold = true).apply {
            setPadding(0, dp(14), 0, dp(8))
        })
        group.addView(equalChipRow(
            listOf("Mati", "Kecil", "Sedang", "Besar", "Aula"),
            Prefs.reverb(this)
        ) { i -> Prefs.setReverb(this@MainActivity, i); Engine.applyEffects(this@MainActivity) })
        group.addView(text("Virtualizer, reverb, dan pitch bergantung dukungan perangkat; bila ditolak, musik tetap jalan.", 11f, p.dim, italic = true)
            .apply { setPadding(0, dp(8), 0, 0) })

        subTitle("Mode Full Screen")
        group.addView(text("Layar penuh imersif: cover besar, lirik berjalan otomatis, kontrol minimal. Ketuk layar untuk menampilkan atau menyembunyikan kontrol.", 11f, p.dim, italic = true))
        group.addView(primaryButton("⛶  Buka Mode Full Screen") { openWarung() }.apply {
            (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(12)
        })

        beginGroup("Library", "Folder, durasi, dan deteksi rekaman otomatis.")
        subTitle("Library bersih")
        group.addView(text("Sembunyikan voice note, ringtone, dan folder sampah dari library. Lagunya tidak dihapus.", 11f, p.dim, italic = true))
        val hideRow = settingRow("Sembunyikan rekaman & voice note",
            "Deteksi otomatis: folder WhatsApp Voice Notes/rekaman, format opus/amr, " +
                "nama pola PTT/AUD/REC, audio sangat pendek, dan audio pendek tanpa artis/album.",
            Prefs.hideRecordings(this)) { checked ->
            Prefs.setHideRecordings(this, checked)
            renderContent()
        }
        group.addView(hideRow)
        val hiddenNow = hiddenSongs().size
        if (Prefs.hideRecordings(this)) {
            group.addView(text(
                if (hiddenNow > 0) "$hiddenNow rekaman/voice note sedang disembunyikan. " +
                    "Lagu asli yang ikut tersembunyi bisa dikembalikan lewat menu ⋮ > " +
                    "\"Selalu tampilkan folder ini\"."
                else "Tidak ada rekaman/voice note yang terdeteksi. Library bersih.",
                11f, p.dim, italic = true
            ).apply { setPadding(0, dp(4), 0, 0) })
            if (hiddenNow > 0) group.addView(chipButton("Lihat yang tersembunyi", filled = false) {
                showHidden = true; tab = 0; groupTitle = null; openPlaylist = null
                closeSettings()
                renderContent(); refreshNav()
            }.apply { (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(10) })
        }
        val keepCount = Prefs.keepFolders(this).size
        if (keepCount > 0) group.addView(text(
            "$keepCount folder selalu ditampilkan (override deteksi otomatis).", 11f, p.dim, italic = true
        ).apply { setPadding(0, dp(8), 0, 0) })
        // Mode folder (v2.2): kecualikan (lama) atau hanya folder
        // terpilih (include-only). Ganti mode memperbarui tombol +
        // keterangan di tempat; Setelan tidak dibangun ulang,
        // scroll tidak bergerak (aturan v1.9.1).
        group.addView(text("Mode folder", 13f, p.text, bold = true).apply {
            setPadding(0, dp(16), 0, dp(8))
        })
        val folderBtn = primaryButton("") { folderPickDialog(Prefs.folderMode(this) == 1) }
        val folderInfo = text("", 11f, p.dim, italic = true).apply {
            setPadding(0, dp(8), 0, 0)
        }
        fun refreshFolderUi() {
            if (Prefs.folderMode(this) == 1) {
                val n = Prefs.includedFolders(this).size
                folderBtn.text = "Pilih folder yang ditampilkan"
                folderInfo.text = if (n > 0)
                    "Hanya $n folder terpilih yang tampil di library."
                else "Belum ada folder dipilih: semua folder tampil. " +
                    "Pilih folder untuk membatasi library ke folder itu saja."
            } else {
                val n = Prefs.excludedFolders(this).size
                folderBtn.text = "Pilih folder yang dikecualikan"
                folderInfo.text = if (n > 0) "$n folder sedang dikecualikan."
                    else "Semua folder tampil kecuali yang kamu kecualikan."
            }
        }
        group.addView(equalChipRow(
            listOf("Kecualikan folder", "Hanya folder ini"),
            Prefs.folderMode(this)
        ) { i ->
            Prefs.setFolderMode(this@MainActivity, i)
            refreshFolderUi()
            renderContent(refreshSettings = false)
        })
        refreshFolderUi()
        group.addView(folderBtn.apply {
            (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(12)
        })
        group.addView(folderInfo)
        group.addView(text("Durasi minimum", 13f, p.text, bold = true).apply {
            setPadding(0, dp(16), 0, dp(8))
        })
        // Chip Durasi minimum: equal-width (pola sleep timer v1.6),
        // chip "≥1 mnt" tidak lagi terpotong vertikal.
        val durSecs = listOf(0, 15, 30, 60)
        group.addView(equalChipRow(
            listOf("Semua", "≥15 dtk", "≥30 dtk", "≥1 mnt"),
            durSecs.indexOf(Prefs.minDurSec(this)).coerceAtLeast(0)
        ) { i -> Prefs.setMinDurSec(this@MainActivity, durSecs[i]); renderContent(refreshSettings = false) })
        val gridRow = settingRow("Tampilan grid",
            "Cover besar dua kolom. Mati = daftar list biasa.", Prefs.gridMode(this)) { checked ->
            Prefs.setGridMode(this, checked)
            // Library di belakang langsung ikut berubah; Setelan tidak
            // disentuh, scroll diam (audit v1.9.3).
            renderContent(refreshSettings = false)
        }
        group.addView(gridRow)

        beginGroup("Lirik", "Lirik lokal selalu jalan; online hanya bila kamu izinkan.")
        subTitle("Cari lirik online")
        group.addView(text(
            "Fitur opt-in. Izin INTERNET ada sejak v1.8 untuk ini " +
                "(dan tombol Cek pembaruan di Tentang). " +
                "Saklar mati (bawaan) = aplikasi tidak membuat koneksi apa pun. " +
                "Saklar menyala pun pencarian hanya jalan bila kamu mengetuk " +
                "\"Cari lirik online\" pada lagu tanpa lirik; yang dikirim hanya " +
                "judul dan artis lagu ke LRCLIB (gratis, tanpa akun/API key), " +
                "hasilnya kamu pilih sendiri lalu tersimpan lokal di HP.",
            11f, p.dim, italic = true))
        val onlineRow = settingRow("Cari lirik online",
            "Izinkan tombol Cari lirik online pada lagu tanpa lirik. " +
                "Matikan kapan saja untuk kembali full offline.",
            Prefs.onlineLyrics(this)) { checked ->
            Prefs.setOnlineLyrics(this, checked)
            toast(if (checked) "Cari lirik online menyala (opt-in)"
                  else "Cari lirik online mati, full offline lagi")
        }
        group.addView(onlineRow)

        beginGroup("Data", "Backup, playlist file, dan laporan bug lokal.")
        subTitle("Backup & restore")
        group.addView(text("Backup playlist, favorit, tema, aksen, dan EQ ke file pilihanmu. Restore membacanya kembali, lagu dicocokkan lewat path.", 11f, p.dim, italic = true))
        group.addView(primaryButton("Backup ke file") {
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "application/json"
                putExtra(Intent.EXTRA_TITLE, "tokiplay-backup.json")
            }
            runCatching { startActivityForResult(intent, 51) }
                .onFailure { toast("Tidak ada aplikasi file untuk menyimpan") }
        }.apply { (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(12) })
        group.addView(primaryButton("Restore dari file backup") {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
            runCatching { startActivityForResult(intent, 52) }
                .onFailure { toast("Tidak ada aplikasi file untuk membuka") }
        }.apply { (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(10) })
        val m3uRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        m3uRow.addView(chipButton("Ekspor .m3u", filled = false) {
            exportM3uDialog()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(8) }
        })
        m3uRow.addView(chipButton("Impor .m3u", filled = false) {
            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
            runCatching { startActivityForResult(intent, 54) }
                .onFailure { toast("Tidak ada aplikasi file untuk membuka") }
        }.apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) })
        group.addView(m3uRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })

        subTitle("Laporan Bug")
        group.addView(text("Buat laporan lokal berisi versi aplikasi, model HP, Android, tema dan mode aktif, plus ceritamu. Bisa disalin atau dibagikan. Tanpa server, tanpa data pribadi otomatis.", 11f, p.dim, italic = true))
        group.addView(primaryButton("✎  Buat Laporan Bug") { bugReportDialog() }.apply {
            (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(12)
        })

        beginGroup("Tentang", "TokiPlay untuk Mikumiteru.")
        group.addView(text(
            "TokiPlay ${appVersion()} · pemutar musik Mikumiteru.\n" +
                "Tanpa iklan, tanpa akun. Offline secara bawaan; internet hanya " +
                "dipakai saat kamu sendiri mengetuk Cari lirik online " +
                "(bila saklarnya menyala) atau tombol Cek pembaruan di bawah. " +
                "Tidak ada cek otomatis di latar belakang. " +
                "Lagu, favorit, playlist, dan foto custom tidak pernah meninggalkan HP ini.",
            11f, p.dim, italic = true
        ))
        val updateStatus = text("", 11f, p.dim, italic = true).apply {
            setPadding(0, dp(8), 0, 0)
            visibility = View.GONE
        }
        val updateBtn = primaryButton("Cek pembaruan") { }
        updateBtn.setOnClickListener { checkForUpdate(updateBtn, updateStatus) }
        group.addView(updateBtn.apply {
            (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(12)
        })
        group.addView(updateStatus)
        scroll.addView(col)
        return scroll
    }

    /**
     * Cek pembaruan (v2.2): HANYA berjalan saat tombol di Tentang
     * diketuk. Memeriksa rilis terbaru bangdapih/TokiPlay di
     * GitHub, membandingkan dengan versi terpasang, dan menawarkan
     * membuka halaman Release bila ada yang lebih baru. Tidak ada
     * cek otomatis/latar belakang, tanpa akun, tanpa tracking;
     * yang dikirim hanya permintaan HTTPS biasa ke api.github.com.
     * Offline/gagal = pesan ramah, tidak crash.
     */
    private fun checkForUpdate(btn: TextView, status: TextView) {
        if (!btn.isEnabled) return
        btn.isEnabled = false
        btn.text = "Mengecek…"
        status.visibility = View.VISIBLE
        status.text = "Menghubungi GitHub…"
        val installed = appVersion()
        Thread {
            var error: String? = null
            var latest: String? = null
            var releaseUrl: String? = null
            try {
                val conn = URL(
                    "https://api.github.com/repos/bangdapih/TokiPlay/releases/latest"
                ).openConnection() as HttpURLConnection
                conn.connectTimeout = 10000
                conn.readTimeout = 10000
                conn.setRequestProperty("User-Agent",
                    "TokiPlay/$installed (cek pembaruan manual)")
                conn.setRequestProperty("Accept", "application/vnd.github+json")
                when (val code = conn.responseCode) {
                    200 -> {
                        val body = conn.inputStream.bufferedReader(Charsets.UTF_8)
                            .use { it.readText() }
                        val o = org.json.JSONObject(body)
                        latest = o.optString("tag_name", "").trim()
                            .removePrefix("v").removePrefix("V")
                        releaseUrl = o.optString("html_url", "").trim()
                            .ifEmpty { null }
                        if (latest.isNullOrEmpty())
                            error = "GitHub menjawab, tapi versi rilisnya tidak terbaca. Coba lagi nanti ya."
                    }
                    404 -> error = "Belum ada rilis publik yang ditemukan di GitHub."
                    403, 429 -> error = "GitHub lagi membatasi permintaan. Tunggu sebentar, coba lagi ya."
                    else -> error = "GitHub menjawab HTTP $code. Pembaruan belum bisa dicek sekarang."
                }
                conn.disconnect()
            } catch (e: Exception) {
                error = "Tidak bisa menghubungi GitHub. Cek koneksi internet HP, lalu coba lagi."
            }
            runOnUiThread {
                btn.isEnabled = true
                btn.text = "Cek pembaruan"
                if (error != null) {
                    status.text = error
                    AlertDialog.Builder(this)
                        .setTitle("Cek pembaruan")
                        .setMessage(error)
                        .setPositiveButton("Mengerti", null)
                        .show()
                    return@runOnUiThread
                }
                val newest = latest ?: return@runOnUiThread
                fun parts(v: String) = v.split(".")
                    .map { it.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: 0 }
                val a = parts(newest); val b = parts(installed)
                var cmp = 0
                for (i in 0 until maxOf(a.size, b.size)) {
                    val d = (a.getOrElse(i) { 0 }) - (b.getOrElse(i) { 0 })
                    if (d != 0) { cmp = d; break }
                }
                if (cmp > 0) {
                    status.text = "Ada versi baru: $newest (terpasang $installed)."
                    val builder = AlertDialog.Builder(this)
                        .setTitle("Ada pembaruan")
                        .setMessage("Versi terpasang: $installed\n" +
                            "Versi terbaru: $newest\n\n" +
                            "Unduh APK-nya dari halaman Release GitHub, " +
                            "lalu pasang menimpa versi ini. Lagu dan " +
                            "pengaturanmu tetap aman.")
                        .setNegativeButton("Nanti saja", null)
                    if (releaseUrl != null) builder.setPositiveButton("Buka halaman Release") { _, _ ->
                        runCatching {
                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(releaseUrl)))
                        }.onFailure { toast("Tidak ada browser untuk membuka halaman itu") }
                    }
                    builder.show()
                } else {
                    status.text = "Sudah versi terbaru ($installed)."
                    AlertDialog.Builder(this)
                        .setTitle("Cek pembaruan")
                        .setMessage("Kamu sudah memakai versi terbaru.\n" +
                            "Versi terpasang: $installed\n" +
                            "Versi terbaru di GitHub: $newest")
                        .setPositiveButton("Mengerti", null)
                        .show()
                }
            }
        }.start()
    }

    private fun balanceLabel(v: Int): String = when {
        v == 0 -> "Tengah"
        v < 0 -> "Kiri ${-v}%"
        else -> "Kanan $v%"
    }

    private fun sliderRow(label: String, value: String, max: Int, progress: Int,
                          onChange: (Int) -> String): View {
        val p = pal()
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(text(label, 13f, p.text, bold = true), LinearLayout.LayoutParams(0, -2, 1f))
        val valueText = text(value, 11f, accent(), bold = true, mono = true)
        head.addView(valueText)
        col.addView(head, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        col.addView(SeekBar(this).apply {
            this.max = max
            this.progress = progress.coerceIn(0, max)
            progressTintList = ColorStateList.valueOf(accent())
            progressBackgroundTintList = ColorStateList.valueOf(pal().hairline)
            splitTrack = false
            thumbTintList = ColorStateList.valueOf(Themes.MUSTARD)
            minimumHeight = dp(48)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, v: Int, fromUser: Boolean) {
                    if (fromUser) valueText.text = onChange(v)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        })
        return col
    }

    /** Pilih folder: include=true mode hanya-folder-ini, false mode kecualikan. */
    private fun folderPickDialog(include: Boolean) {
        val folders = songs.groupBy { it.folderKey }.entries
            .sortedBy { it.key.lowercase() }
        if (folders.isEmpty()) { toast("Library masih kosong"); return }
        val labels = folders.map { (key, list) ->
            "${list.first().folder} (${list.size})" +
                if (key.contains('/')) "\n$key" else ""
        }.toTypedArray()
        val current = if (include) Prefs.includedFolders(this)
                      else Prefs.excludedFolders(this)
        val checked = folders.map { current.contains(it.key) }.toBooleanArray()
        AlertDialog.Builder(this)
            .setTitle(if (include) "Folder yang ditampilkan"
                      else "Folder yang dikecualikan")
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                checked[which] = isChecked
            }
            .setPositiveButton("Simpan") { _, _ ->
                val chosen = folders.filterIndexed { i, _ -> checked[i] }.map { it.key }.toSet()
                if (include) {
                    Prefs.setIncludedFolders(this, chosen)
                    toast(if (chosen.isEmpty())
                        "Belum ada folder dipilih, semua folder tampil"
                    else "Library dibatasi ke ${chosen.size} folder")
                } else {
                    Prefs.setExcludedFolders(this, chosen)
                    toast(if (chosen.isEmpty()) "Tidak ada folder dikecualikan"
                          else "${chosen.size} folder dikecualikan dari library")
                }
                renderContent()
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun exportM3uDialog() {
        val lists = Prefs.playlists(this)
        val names = (lists.map { it.first } + "Favorit ♥").toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Ekspor playlist mana?")
            .setItems(names) { _, which ->
                pendingM3uName = if (which == lists.size) "\u0000FAV" else lists[which].first
                val fileName = (if (which == lists.size) "favorit" else lists[which].first)
                    .replace(Regex("[^A-Za-z0-9 _-]"), "").trim().ifEmpty { "playlist" }
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "audio/x-mpegurl"
                    putExtra(Intent.EXTRA_TITLE, "$fileName.m3u")
                }
                runCatching { startActivityForResult(intent, 53) }
                    .onFailure { toast("Tidak ada aplikasi file untuk menyimpan") }
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun themeCard(i: Int): View {
        val p = pal()
        val tp = Themes.palette(i, if (i == 1) false else true)
        val selected = Prefs.theme(this) == i
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(tp.surface, 18, if (selected) Themes.MUSTARD else p.hairline)
            elevation = dp(if (selected) 6 else 3).toFloat()
            if (selected) (background as GradientDrawable).setStroke(dp(2), Themes.MUSTARD)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            minimumHeight = dp(104)
            isClickable = true
            setOnClickListener {
                Prefs.setTheme(this@MainActivity, i)
                Prefs.setAccent(this@MainActivity, Themes.signature[i])
                rebuildShell()
            }
        }
        // Pratinjau mini: cover + baris + visualizer.
        val preview = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = rounded(tp.bg, 10)
            setPadding(dp(8), dp(8), dp(8), dp(8))
        }
        preview.addView(View(this).apply {
            background = GradientDrawable().apply {
                // Bentuk pratinjau beda per tema: membulat/lingkaran/persegi.
                when (i % 3) {
                    1 -> shape = GradientDrawable.OVAL
                    2 -> { shape = GradientDrawable.RECTANGLE; cornerRadius = dp(3).toFloat() }
                    else -> { shape = GradientDrawable.RECTANGLE; cornerRadius = dp(9).toFloat() }
                }
                setColor(Themes.signature[i])
            }
        }, LinearLayout.LayoutParams(dp(30), dp(30)))
        val bars = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(8), 0, 0, 0)
        }
        bars.addView(View(this).apply { background = rounded(Themes.signature[i], 3) },
            LinearLayout.LayoutParams(dp(56), dp(7)))
        bars.addView(View(this).apply { background = rounded(tp.dim, 3) },
            LinearLayout.LayoutParams(dp(40), dp(7)).apply { topMargin = dp(5) })
        preview.addView(bars, LinearLayout.LayoutParams(0, -2, 1f))
        charBitmap(i)?.let { bmp ->
            preview.addView(ImageView(this).apply {
                setImageBitmap(bmp); scaleType = ImageView.ScaleType.CENTER_CROP
                background = rounded(tp.surface, 8, tp.hairline); clipToOutline = true
                contentDescription = Themes.charNames[i]
            }, LinearLayout.LayoutParams(dp(34), dp(44)))
        }
        card.addView(preview)
        card.addView(text(Themes.names[i], 13f, tp.text, bold = true).apply {
            setPadding(0, dp(10), 0, 0)
        })
        card.addView(text(
            (if (selected) "${Themes.subs[i]}  ✓" else Themes.subs[i]) +
                " · " + Themes.charNames[i],
            11f, if (selected) Themes.MUSTARD else tp.dim, italic = true
        ))
        return card
    }

    /**
     * Baris setelan dengan Switch. ATURAN PERMANEN (bug freeze v1.3):
     * isChecked awal WAJIB dipasang sebelum listener. Memasang listener
     * dulu lalu meng-set isChecked dari luar memicu onChange saat layar
     * dibangun; bila onChange me-render ulang (mis. saklar rekaman),
     * render -> set isChecked -> onChange -> render ... rekursi tak
     * berujung di main thread = freeze/not responding.
     */
    private fun settingRow(title: String, sub: String, initial: Boolean,
                           onChange: (Boolean) -> Unit): View {
        val p = pal()
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(48)
            setPadding(dp(2), dp(8), dp(2), dp(8))
        }
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        texts.addView(text(title, 13f, p.text, bold = true))
        texts.addView(text(sub, 11f, p.dim, italic = true).apply {
            setPadding(0, dp(2), dp(8), 0)
        })
        row.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(Switch(this).apply {
            isChecked = initial
            setOnCheckedChangeListener { _, checked -> onChange(checked) }
        })
        wrap.addView(row)
        wrap.addView(View(this).apply { setBackgroundColor(p.hairline) },
            LinearLayout.LayoutParams(-1, dp(1)))
        return wrap
    }

    /**
     * Baris chip equal-width bersama (v1.7): semua chip berbagi lebar
     * layar sama rata, teks satu baris ellipsize, tidak ada yang
     * terpotong vertikal seperti chip Durasi minimum lama.
     * Baris chip Now Playing yang bisa di-slide sengaja tidak memakai ini.
     */
    private fun equalChipRow(labels: List<String>, selected: Int,
                             onPick: (Int) -> Unit): LinearLayout {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val chips = mutableListOf<TextView>()
        labels.forEachIndexed { i, label ->
            val chip = chipButton(label, filled = i == selected) {
                // Keadaan terpilih diperbarui di tempat: memilih chip
                // tidak membangun ulang Setelan, scroll tidak bergerak.
                chips.forEachIndexed { j, c -> styleChip(c, j == i) }
                onPick(i)
            }
            chips.add(chip)
            row.addView(chip.apply {
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply {
                    if (i != labels.lastIndex) rightMargin = dp(8)
                }
                // v2.2: padding samping ramping + font sedikit
                // lebih kecil + tanpa font-padding ekstra, supaya
                // label seperti "≥15 dtk" muat utuh di chip sempit
                // dan tidak terpotong atas/bawah/samping.
                setPadding(dp(4), dp(10), dp(4), dp(10))
                textSize = 11f
                includeFontPadding = false
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            })
        }
        return row
    }

    // ---------- Now Playing ----------
    private fun buildNowPlaying(): FrameLayout {
        val p = pal()
        npBg = FrameLayout(this).apply { setBackgroundColor(p.bg) }
        charLayer(nowPlaying = true)?.let {
            npBg.addView(it, FrameLayout.LayoutParams(-1, -1))
        }
        npBg.addView(AnimeBgView(this).apply { accent = accent() },
            FrameLayout.LayoutParams(-1, -1))
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(14))
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(iconButton("⌄", 30f, p.text) { closeNowPlaying() })
        val topTexts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
        }
        topTexts.addView(text("SEKARANG DIPUTAR", 10.5f, p.dim, bold = true, mono = true).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.18f
        })
        topTexts.addView(text("TokiPlay", 11.5f, p.faint, serif = true, italic = true).apply {
            gravity = Gravity.CENTER
        })
        // Indikator gapless v2.0.1: pill kecil di bawah wordmark,
        // hanya tampil bila saklar Gapless menyala; terisi aksen
        // bila player berikutnya benar-benar sudah terpasang.
        // Dapih tidak bisa memastikan saklarnya jalan di v2.0.
        npGapless = text("⚡ GAPLESS", 9.5f, p.dim, bold = true, mono = true).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.14f
            setPadding(dp(10), dp(3), dp(10), dp(3))
            visibility = View.GONE
        }
        topTexts.addView(npGapless, LinearLayout.LayoutParams(-2, -2).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = dp(5)
        })
        top.addView(topTexts, LinearLayout.LayoutParams(0, -2, 1f))
        // Antrean cukup tombol "☰ Antrean" di baris utama (v1.9);
        // ikon hamburger kanan atas lama mendobelinya (laporan
        // Dapih v2.0.1), jadi diganti spacer selebar tombol kiri
        // supaya judul tetap di tengah. Ikon itu hanya membuka
        // antrean, tidak ada menu lain yang hilang.
        top.addView(View(this), LinearLayout.LayoutParams(dp(52), dp(52)))
        col.addView(top)

        // Cover + cincin jam + stiker maskot. Tiga layout:
        // 0 Cincin Jam (default), 1 Panel Manga, 2 Visualizer Dominan.
        // v1.9.2: Panel Manga jadi SATU panel utuh. Di v1.9.1 cover
        // cuma strip pendek berbingkai, judul kotak kedua di bawahnya,
        // dan stiker karakter dobel menimpa cover cadangan yang isinya
        // karakter yang sama, jadi karakter kepotong di tengah.
        // v1.9.3: FIT_CENTER v1.9.2 mengecilkan karakter portrait
        // sampai terasa kecil (laporan Dapih), jadi gambar sekarang
        // MENGISI panel dengan crop cerdas FocalCropImageView: fokus
        // digeser ke wajah/karakter, panel juga lebih tinggi karena
        // jarak tetap di kolom dipangkas khusus layout manga.
        val layout = Prefs.npLayout(this)
        val manga = layout == 1
        // Panel Manga lebih tinggi (v1.9.3): padding kolom dipangkas,
        // sisanya dari visualizer/jarak tombol di bawah.
        if (manga) col.setPadding(dp(20), dp(10), dp(20), dp(10))
        val coverFrame = FrameLayout(this)
        if (manga) {
            // Latar area gambar: gradien permukaan tema, jadi sisi
            // kosong gambar portrait/square tetap terasa panel manga,
            // bukan lubang polos. Bentuk cover pilihan pengguna tetap
            // diterapkan ke latar ImageView di bawah.
            coverFrame.background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(p.surfaceUp, p.surface)
            )
        }
        npRing = ClockRingView(this).apply {
            accent = accent()
            visibility = if (layout == 0) View.VISIBLE else View.GONE
        }
        coverFrame.addView(npRing, FrameLayout.LayoutParams(-1, -1))
        npCover = (if (manga) FocalCropImageView(this) else ImageView(this)).apply {
            // Panel Manga: crop cerdas mengisi panel, fokus ke wajah.
            // Layout lain tetap CENTER_CROP seperti sebelumnya.
            if (!manga) scaleType = ImageView.ScaleType.CENTER_CROP
            background = coverBg(if (manga) Color.TRANSPARENT else p.surface, if (manga) null else p.hairline)
            clipToOutline = true
            setImageBitmap(themeFallbackCover())
            contentDescription = "Cover lagu. Ketuk untuk ganti visualizer, geser untuk lagu lain, ketuk dua kali untuk favorit."
        }
        coverFrame.addView(npCover, FrameLayout.LayoutParams(-1, -1).apply {
            // Manga full-bleed di dalam panel; bentuk cover membulat/
            // lingkaran/persegi tetap dari coverBg di atas.
            val m = dp(when (layout) { 0 -> 26; 1 -> 0; else -> 34 })
            leftMargin = m; rightMargin = m; topMargin = m; bottomMargin = m
        })
        if (manga) {
            // Stiker label manga menyatu di panel yang sama.
            coverFrame.addView(text("♪ TOKIPLAY", 12.5f, onAccent(), bold = true, condensed = true).apply {
                background = rounded(accent(), 4)
                setPadding(dp(10), dp(5), dp(10), dp(5))
                rotation = -4f
            }, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START).apply {
                leftMargin = dp(12); topMargin = dp(12)
            })
        } else {
            // Stiker karakter tema hanya di layout non-manga. Di Panel
            // Manga cover cadangan sudah karakter tema itu sendiri,
            // stiker kedua cuma mendobel dan memotong gambar.
            themeCharBitmap()?.let {
                coverFrame.addView(ImageView(this).apply {
                    setImageBitmap(it); scaleType = ImageView.ScaleType.CENTER_CROP
                    background = rounded(p.surface, 14, accent()); clipToOutline = true
                    contentDescription = Themes.charNames[Prefs.theme(this@MainActivity)]
                }, FrameLayout.LayoutParams(dp(64), dp(82), Gravity.BOTTOM or Gravity.END).apply {
                    rightMargin = dp(8); bottomMargin = dp(8)
                })
            }
        }
        attachCoverGestures(coverFrame)

        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        val titleTexts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        npTitle = text("-", 16.5f, p.text, bold = true, serif = true, italic = true).apply {
            maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
        }
        npArtist = text("-", 11f, accent(), italic = true).apply {
            maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END
        }
        titleTexts.addView(npTitle); titleTexts.addView(npArtist)
        titleRow.addView(titleTexts, LinearLayout.LayoutParams(0, -2, 1f))
        npFav = iconButton("♡", 30f, p.dim) { toggleFavCurrent() }
        titleRow.addView(npFav)

        if (manga) {
            // Satu panel: area gambar (weight) + garis tinta + strip
            // caption judul. Tidak ada kotak kedua yang bertumpuk.
            val panel = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(6).toFloat()
                    setColor(p.surface)
                    setStroke(dp(3), p.text)
                }
                clipToOutline = true
                elevation = dp(3).toFloat()
            }
            panel.addView(coverFrame, LinearLayout.LayoutParams(-1, 0, 1f))
            panel.addView(View(this).apply { setBackgroundColor(p.text) },
                LinearLayout.LayoutParams(-1, dp(2)))
            titleRow.setPadding(dp(14), dp(6), dp(6), dp(6))
            panel.addView(titleRow, LinearLayout.LayoutParams(-1, -2))
            // Panel mengambil jatah cover lama + judul lama, jadi
            // area gambar lebih tinggi dari strip v1.9.1.
            col.addView(panel, LinearLayout.LayoutParams(-1, 0, 1.55f).apply {
                topMargin = dp(8)
            })
        } else {
            col.addView(coverFrame, LinearLayout.LayoutParams(
                -1, 0, when (layout) { 2 -> 0.62f; else -> 1.15f }
            ).apply { topMargin = dp(8) })
            col.addView(titleRow, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        }

        npLyric = text("", 12f, p.dim, italic = true).apply {
            maxLines = 2; setPadding(0, dp(6), 0, 0)
        }
        col.addView(npLyric)

        npViz = VisualizerView(this).apply {
            accent = accent(); mode = Prefs.vizMode(this@MainActivity)
        }
        col.addView(npViz, LinearLayout.LayoutParams(
            -1, dp(when (layout) { 2 -> 132; 1 -> 26; else -> 56 })
        ).apply { topMargin = dp(if (manga) 4 else 6) })

        npSeek = SeekBar(this).apply {
            max = 1000
            progressTintList = ColorStateList.valueOf(Themes.MUSTARD)
            progressBackgroundTintList = ColorStateList.valueOf(p.hairline)
            splitTrack = false
            thumbTintList = ColorStateList.valueOf(p.text)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, v: Int, fromUser: Boolean) {
                    if (fromUser) npPos.text = fmtTime(Engine.durationMs * v / 1000)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) { seeking = true }
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    seeking = false
                    Engine.seekTo(Engine.durationMs * (sb?.progress ?: 0) / 1000)
                }
            })
        }
        col.addView(npSeek)
        val times = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        npPos = text("0:00", 10.5f, p.dim, mono = true)
        npDur = text("0:00", 10.5f, p.dim, mono = true).apply { gravity = Gravity.END }
        times.addView(npPos, LinearLayout.LayoutParams(0, -2, 1f))
        times.addView(npDur, LinearLayout.LayoutParams(0, -2, 1f))
        col.addView(times)

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
        }
        npShuffle = iconButton("⤨", 24f, p.dim) {
            Engine.shuffle = !Engine.shuffle
            // Rencana lagu berikutnya gapless direncanakan ulang.
            Engine.refreshGapless(force = true)
            Engine.persist()
            toast(if (Engine.shuffle) "Acak menyala" else "Acak mati")
            refreshNowPlaying()
        }
        controls.addView(npShuffle)
        controls.addView(iconButton("⏮", 32f, p.text) { Engine.prev() })
        npPlay = TextView(this).apply {
            text = "▶"; textSize = 30f; gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#1A1408"))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(Themes.MUSTARD)
            }
            isClickable = true
            contentDescription = "Putar atau jeda"
            setOnClickListener { Engine.toggle() }
        }
        controls.addView(npPlay, LinearLayout.LayoutParams(dp(72), dp(72)).apply {
            leftMargin = dp(10); rightMargin = dp(10)
        })
        controls.addView(iconButton("⏭", 32f, p.text) { Engine.next() })
        npRepeat = iconButton("↻", 24f, p.dim) {
            Engine.repeat = (Engine.repeat + 1) % 3
            Engine.refreshGapless(force = true)
            Engine.persist()
            toast(when (Engine.repeat) { 1 -> "Ulang semua"; 2 -> "Ulang satu lagu"; else -> "Ulang mati" })
            refreshNowPlaying()
        }
        controls.addView(npRepeat)
        col.addView(controls, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })

        // Volume media (v1.8): slider terhubung volume sistem STREAM_MUSIC.
        val npVol = volumeRow { seek, label, icon ->
            npVolSeek = seek; npVolLabel = label; npVolIcon = icon
        }
        col.addView(npVol, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(4) })

        // Tombol utama (v1.9): Lirik + Full Screen besar, Antrean tetap
        // terlihat. A-B/Bookmark/Kecepatan masuk kartu Alat di bawahnya
        // dengan status aktif yang kelihatan, bukan chip berdesakan.
        val mainRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        mainRow.addView(chipButton("♪ Lirik", filled = true) { lyricsDialog() }.apply {
            minimumHeight = dp(52)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1.15f).apply {
                rightMargin = dp(8)
            }
        })
        mainRow.addView(chipButton("⛶ Full Screen", filled = false) { openWarung() }.apply {
            minimumHeight = dp(52)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1.15f).apply {
                rightMargin = dp(8)
            }
        })
        mainRow.addView(chipButton("☰ Antrean", filled = false) { queueDialog() }.apply {
            minimumHeight = dp(52)
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
        })
        col.addView(mainRow, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(if (manga) 8 else 12)
        })

        val toolCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(p.surface, 18, p.hairline)
            elevation = dp(2).toFloat()
            setPadding(dp(12), dp(8), dp(12), dp(12))
        }
        toolCard.addView(text("ALAT", 10.5f, p.dim, bold = true, mono = true).apply {
            letterSpacing = 0.18f
            setPadding(dp(4), 0, 0, dp(6))
        })
        val toolRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        npToolAb = chipButton("↻ A-B", filled = false) { abDialog() }.apply {
            layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(8) }
            setPadding(dp(6), dp(8), dp(6), dp(8)); maxLines = 1; textSize = 11f
        }
        npToolBookmark = chipButton("⚑ Bookmark", filled = false) { bookmarkDialog() }.apply {
            layoutParams = LinearLayout.LayoutParams(0, -2, 1.25f).apply { rightMargin = dp(8) }
            setPadding(dp(6), dp(8), dp(6), dp(8)); maxLines = 1; textSize = 11f
        }
        npToolSpeed = chipButton("◷ Kecepatan", filled = false) { speedPitchDialog() }.apply {
            layoutParams = LinearLayout.LayoutParams(0, -2, 1.25f)
            setPadding(dp(6), dp(8), dp(6), dp(8)); maxLines = 1; textSize = 11f
        }
        toolRow.addView(npToolAb); toolRow.addView(npToolBookmark); toolRow.addView(npToolSpeed)
        toolCard.addView(toolRow)
        col.addView(toolCard, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = dp(if (manga) 8 else 10)
        })

        npBg.addView(col, FrameLayout.LayoutParams(-1, -1))
        // Navigasi bawah tetap sama seperti layar lain.
        val shell = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        shell.addView(npBg, LinearLayout.LayoutParams(-1, 0, 1f))
        val nav = buildBottomNav()
        // Di Now Playing, ketuk tab menutup overlay lalu pindah tab.
        for (i in 0 until nav.childCount) {
            val idx = i
            nav.getChildAt(i).setOnClickListener {
                closeNowPlaying()
                tab = idx; groupTitle = null; openPlaylist = null
                renderContent(); refreshNav()
            }
        }
        shell.addView(nav)
        val frame = FrameLayout(this)
        frame.addView(shell, FrameLayout.LayoutParams(-1, -1))
        return frame
    }

    // ---------- volume media (v1.8) ----------
    private fun audioManager(): AudioManager =
        getSystemService(Context.AUDIO_SERVICE) as AudioManager

    /**
     * Baris volume: tombol mute/unmute + slider + persen. Mengatur
     * STREAM_MUSIC saja, volume dering tidak disentuh.
     */
    private fun volumeRow(register: (SeekBar, TextView, TextView) -> Unit): LinearLayout {
        val p = pal()
        val am = audioManager()
        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(52)
        }
        val label = text("", 11f, p.dim, bold = true, mono = true).apply {
            gravity = Gravity.END; width = dp(52)
        }
        val seek = SeekBar(this).apply {
            max = maxVol
            progress = am.getStreamVolume(AudioManager.STREAM_MUSIC)
            progressTintList = ColorStateList.valueOf(accent())
            progressBackgroundTintList = ColorStateList.valueOf(p.hairline)
            splitTrack = false
            thumbTintList = ColorStateList.valueOf(Themes.MUSTARD)
            contentDescription = "Volume media"
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, v: Int, fromUser: Boolean) {
                    if (fromUser) {
                        audioManager().setStreamVolume(
                            AudioManager.STREAM_MUSIC, v, 0)
                        if (v > 0) lastVolume = v
                        syncVolumeUi()
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) { volSeeking = true }
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    volSeeking = false; syncVolumeUi()
                }
            })
        }
        val icon = iconButton("🔊", 22f, p.text) { toggleMute() }.apply {
            contentDescription = "Mute atau unmute volume media"
        }
        row.addView(icon)
        row.addView(seek, LinearLayout.LayoutParams(0, -2, 1f))
        row.addView(label)
        register(seek, label, icon)
        return row
    }

    private fun toggleMute() {
        val am = audioManager()
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        if (cur > 0) {
            lastVolume = cur
            am.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
            toast("Volume media mute")
        } else {
            val restore = lastVolume.takeIf { it > 0 } ?: (maxVol * 3 / 10).coerceAtLeast(1)
            am.setStreamVolume(AudioManager.STREAM_MUSIC, restore, 0)
            toast("Volume media ${restore * 100 / maxVol}%")
        }
        syncVolumeUi()
    }

    /** Samakan slider/persen/ikon NP + Full Screen dengan volume sistem. */
    private fun syncVolumeUi() {
        val am = audioManager()
        val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        val pct = cur * 100 / maxVol
        val glyph = if (cur == 0) "🔇" else "🔊"
        if (::npVolSeek.isInitialized) {
            if (!volSeeking) npVolSeek.progress = cur
            npVolLabel.text = "$pct%"
            npVolIcon.text = glyph
        }
        if (::fsVolSeek.isInitialized) {
            if (!volSeeking) fsVolSeek.progress = cur
            fsVolLabel.text = "$pct%"
            fsVolIcon.text = glyph
        }
    }

    private fun attachCoverGestures(view: View) {
        val detector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                val next = (Prefs.vizMode(this@MainActivity) + 1) % 3
                Prefs.setVizMode(this@MainActivity, next)
                npViz.mode = next
                toast(when (next) { 1 -> "Visualizer gelombang"; 2 -> "Visualizer cincin"; else -> "Visualizer kendang" })
                return true
            }
            override fun onDoubleTap(e: MotionEvent): Boolean {
                toggleFavCurrent(); return true
            }
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
                if (e1 == null) return false
                val dx = e2.x - e1.x; val dy = e2.y - e1.y
                when {
                    abs(dx) > abs(dy) && abs(dx) > dp(60) -> {
                        if (dx < 0) Engine.next() else Engine.prev(); return true
                    }
                    dy > dp(80) && abs(dy) > abs(dx) -> { closeNowPlaying(); return true }
                }
                return false
            }
        })
        view.setOnTouchListener { v, event ->
            detector.onTouchEvent(event)
            if (event.action == MotionEvent.ACTION_UP) v.performClick()
            true
        }
    }

    private fun toggleFavCurrent() {
        val song = Engine.current ?: return
        val now = Prefs.toggleFavorite(this, song.id)
        toast(if (now) "Masuk Favorit ♥" else "Keluar dari Favorit")
        refreshNowPlaying()
        if (tab == 2) renderContent()
    }

    private fun openNowPlaying() {
        refreshNowPlaying()
        npOverlay.visibility = View.VISIBLE
        // Morph dari mini player: naik + membesar 320 ms, bukan layar baru yang melompat.
        npOverlay.alpha = 0f
        npOverlay.translationY = dp(220).toFloat()
        npOverlay.scaleX = 0.94f; npOverlay.scaleY = 0.94f
        npOverlay.animate()
            .alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
            .setDuration(320)
            .setInterpolator(DecelerateInterpolator(1.6f))
            .start()
    }

    private fun closeNowPlaying() {
        npOverlay.animate()
            .alpha(0f).translationY(dp(220).toFloat()).scaleX(0.94f).scaleY(0.94f)
            .setDuration(260)
            .setInterpolator(DecelerateInterpolator(1.6f))
            .withEndAction {
                npOverlay.visibility = View.GONE
                npOverlay.alpha = 1f; npOverlay.translationY = 0f
                npOverlay.scaleX = 1f; npOverlay.scaleY = 1f
            }
            .start()
    }

    private fun refreshNowPlaying() {
        if (!::npTitle.isInitialized) return
        val p = pal()
        val song = Engine.current
        npTitle.text = song?.title ?: "-"
        npArtist.text = song?.let { "${dispArtist(it)} · ${dispAlbum(it)} · ${it.formatLabel}" } ?: "-"
        npPlay.text = if (Engine.showsPauseIcon) "⏸" else "▶"
        npShuffle.setTextColor(if (Engine.shuffle) accent() else p.dim)
        npRepeat.setTextColor(if (Engine.repeat > 0) accent() else p.dim)
        npRepeat.text = if (Engine.repeat == 2) "↻¹" else "↻"
        val fav = song != null && Prefs.favorites(this).contains(song.id)
        npFav.text = if (fav) "♥" else "♡"
        npFav.setTextColor(if (fav) Themes.MUSTARD else p.dim)
        syncVolumeUi()
        refreshToolStatus()
        updateGaplessPill()
        npRing.playing = Engine.isPlaying
        npRing.accent = accent(); npRing.invalidate()
        npViz.playing = Engine.isPlaying
        npViz.accent = accent()
        npViz.seed = song?.id ?: 1
        if (song != null) {
            CoverLoader.load(this, song, npCover, themeFallbackCover())
            // Latar mengikuti cover, crossfade halus.
            val bmp = CoverLoader.cached(song.albumId)
            val target = if (Prefs.coverBg(this) && bmp != null) coverTint(bmp, p.dark) else p.bg
            if (npBg.background !is ColorDrawable || (npBg.background as ColorDrawable).color != target) {
                val from = (npBg.background as? ColorDrawable)?.color ?: p.bg
                android.animation.ValueAnimator.ofArgb(from, target).apply {
                    duration = 450
                    addUpdateListener { npBg.setBackgroundColor(it.animatedValue as Int) }
                    start()
                }
            }
            ensureLyrics(song)
        }
    }


    /**
     * Indikator gapless Now Playing (v2.0.1): tampil hanya bila
     * saklar Gapless menyala. Terisi gradien aksen + "GAPLESS AKTIF"
     * bila player berikutnya sudah terpasang (Engine.gaplessArmed),
     * garis tepi redup + "GAPLESS" bila menyala tapi belum terpasang
     * (lagu terakhir, repeat satu, A-B, atau masih menyiapkan).
     */
    private fun updateGaplessPill() {
        if (!::npGapless.isInitialized) return
        if (!Prefs.gapless(this)) {
            if (npGapless.visibility != View.GONE) npGapless.visibility = View.GONE
            return
        }
        val p = pal()
        val armed = Engine.gaplessArmed
        val label = if (armed) "⚡ GAPLESS AKTIF" else "⚡ GAPLESS"
        if (npGapless.text.toString() != label) npGapless.text = label
        npGapless.setTextColor(if (armed) onAccent() else p.dim)
        npGapless.background = if (armed) GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(accent(), Themes.MUSTARD)).apply {
                cornerRadius = dp(12).toFloat()
            }
        else rounded(Color.TRANSPARENT, 12, p.hairline)
        if (npGapless.visibility != View.VISIBLE) npGapless.visibility = View.VISIBLE
    }

    /**
     * Status aktif kartu Alat Now Playing (v1.9): A-B menyala saat
     * aktif/baru titik A, Bookmark menunjukkan posisi tersimpan,
     * Kecepatan menunjukkan nilainya bila bukan 100%.
     */
    private fun refreshToolStatus() {
        if (!::npToolAb.isInitialized) return
        val p = pal()
        fun style(tv: TextView, active: Boolean) {
            tv.setTextColor(if (active) onAccent() else p.text)
            tv.background = if (active) GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(accent(), Themes.MUSTARD)).apply {
                    cornerRadius = dp(24).toFloat()
                }
            else rounded(p.surfaceUp, 24, p.hairline)
        }
        val abActive = Engine.abA >= 0
        npToolAb.text = when {
            Engine.abA >= 0 && Engine.abB > Engine.abA -> "↻ A-B aktif"
            Engine.abA >= 0 -> "↻ A-B · A"
            else -> "↻ A-B"
        }
        style(npToolAb, abActive)
        val saved = Engine.current?.let { Prefs.bookmarks(this)[it.id] }
        npToolBookmark.text = if (saved != null) "⚑ ${fmtTime(saved)}" else "⚑ Bookmark"
        style(npToolBookmark, saved != null)
        val speed = Prefs.speedPct(this)
        npToolSpeed.text = if (speed != 100) "◷ $speed%" else "◷ Kecepatan"
        style(npToolSpeed, speed != 100)
    }

    /** Muat lirik lagu aktif sekali per lagu (.lrc, tertanam, bawaan Mikumiteru). */
    private fun ensureLyrics(song: Song) {
        if (lyricsForId == song.id) return
        lyricsForId = song.id
        lyricsLoadingId = song.id
        lyrics = emptyList()
        if (::npLyric.isInitialized) npLyric.text = ""
        Thread {
            val loaded = Lyrics.load(this@MainActivity, song)
            runOnUiThread {
                if (lyricsLoadingId == song.id) lyricsLoadingId = -1
                if (lyricsForId == song.id) {
                    lyrics = loaded
                    if (loaded.isEmpty() && ::npLyric.isInitialized) npLyric.text =
                        if (Prefs.onlineLyrics(this@MainActivity))
                            "Tidak ada lirik lokal. Ketuk Lirik untuk cari online."
                        else "Tidak ada lirik .lrc atau lirik tertanam untuk lagu ini."
                    if (warungOverlay.visibility == View.VISIBLE) refreshWarung()
                }
            }
        }.start()
    }

    private fun songDetailDialog(song: Song) {
        val size = if (song.sizeBytes > 0) "%.1f MB".format(song.sizeBytes / 1048576.0) else "-"
        val msg = listOf(
            "Format" + ": " + song.formatLabel,
            "MIME: " + song.mimeType.ifEmpty { "-" },
            "Durasi" + ": " + fmtTime(song.durationMs),
            "Ukuran" + ": " + size,
            "Artis" + ": " + dispArtist(song),
            "Album" + ": " + dispAlbum(song),
            "Folder" + ": " + song.folder,
            "Path" + ": " + song.path.ifEmpty { "-" }
        ).joinToString("\n")
        AlertDialog.Builder(this)
            .setTitle(song.title)
            .setMessage(msg)
            .setPositiveButton("Tutup", null)
            .show()
    }

    private fun bugReportDialog() {
        val p = pal()
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(8))
        }
        col.addView(text("Ceritakan bug-nya: di menu apa, ketuk apa, yang terjadi apa. Laporan hanya dibuat di HP ini.",
            14f, p.dim))
        val input = EditText(this).apply {
            hint = "Contoh: buka Setelan, ketuk tema Sakura, lalu..."
            minLines = 4
            gravity = Gravity.TOP
            setTextColor(p.text); setHintTextColor(p.faint)
            background = rounded(p.surface, 14, p.hairline)
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        col.addView(input, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        fun report(): String {
            val modeName = listOf("Gelap", "Terang", "Otomatis")[Prefs.mode(this)]
            return buildString {
                appendLine("TokiPlay Laporan Bug v${appVersion()}")
                appendLine("HP: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
                appendLine("Android: ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})")
                appendLine("Tema: " + Themes.names[Prefs.theme(this@MainActivity)] +
                    " · Mode: " + modeName +
                    " · Foto custom: " + if (customBitmap() != null) "ya" else "tidak" +
                    " · Lirik online: " +
                    if (Prefs.onlineLyrics(this@MainActivity)) "menyala (opt-in)" else "mati")
                Engine.current?.let { appendLine("Format lagu aktif" + ": " + it.formatLabel) }
                appendLine("---")
                append(input.text.toString().trim().ifEmpty {
                    "(belum ada deskripsi)"
                })
            }
        }
        AlertDialog.Builder(this)
            .setTitle("Laporan Bug")
            .setView(col)
            .setPositiveButton("Bagikan") { _, _ ->
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "TokiPlay Laporan Bug v${appVersion()}")
                    putExtra(Intent.EXTRA_TEXT, report())
                }
                runCatching { startActivity(Intent.createChooser(intent, "Bagikan laporan")) }
                    .onFailure { toast("Tidak ada aplikasi untuk membagikan") }
            }
            .setNeutralButton("Salin") { _, _ ->
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("TokiPlay bug report", report()))
                toast("Laporan tersalin")
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun lyricsDialog() {
        val song = Engine.current ?: return
        ensureLyrics(song)
        // Audit v1.9.3: lirik yang masih dimuat async jangan
        // dilaporkan "tidak ada lirik".
        if (lyrics.isEmpty() && lyricsLoadingId == song.id) {
            toast("Lirik lagi dimuat, ketuk lagi sebentar ya")
            return
        }
        if (lyrics.isEmpty()) {
            val online = Prefs.onlineLyrics(this)
            val builder = AlertDialog.Builder(this)
                .setTitle("Lirik")
                .setMessage("Belum ada lirik untuk lagu ini.\n\n" +
                        "TokiPlay membaca file .lrc pendamping dan lirik tertanam " +
                        "(MP3 ID3 USLT/SYLT, FLAC/OGG/Opus LYRICS, M4A ©lyr), plus lirik " +
                        "bawaan untuk lagu Mikumiteru. Simpan file .lrc dengan nama yang " +
                        "sama persis di folder yang sama dengan lagunya, nanti barisnya " +
                        "menyala dan bergeser otomatis mengikuti putaran." +
                        if (online)
                            "\n\nCari lirik online menyala: ketuk tombolnya untuk " +
                                "mencari di LRCLIB. Hanya judul dan artis lagu ini " +
                                "yang dikirim, hasilnya kamu pilih sendiri."
                        else
                            "\n\nMau cari online? Nyalakan dulu saklar " +
                                "\"Cari lirik online\" di Setelan (opt-in, bawaan mati).")
            if (online) {
                builder.setPositiveButton("Cari lirik online") { _, _ ->
                    searchOnlineLyrics(song)
                }
                builder.setNegativeButton("Tutup", null)
            } else {
                builder.setPositiveButton("Buka Setelan") { _, _ -> openSettings() }
                builder.setNegativeButton("Mengerti", null)
            }
            builder.show()
            return
        }
        val p = pal()
        val lines = lyrics
        val scroll = ScrollView(this)
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(16), dp(20), dp(16))
        }
        val views = mutableListOf<TextView>()
        var follow = true
        var manualUntil = 0L
        lines.forEachIndexed { i, line ->
            val tv = text(line.text, 17f, p.dim).apply {
                gravity = Gravity.CENTER
                setPadding(dp(10), dp(7), dp(10), dp(7))
                isClickable = true
                setOnClickListener {
                    Engine.seekTo(line.timeMs)
                    follow = true; manualUntil = 0L
                }
            }
            views.add(tv)
            col.addView(tv)
        }
        scroll.addView(col)
        // Scroll manual pengguna menahan auto-scroll 5 detik.
        scroll.setOnTouchListener { _, ev ->
            if (ev.action == MotionEvent.ACTION_MOVE) manualUntil = System.currentTimeMillis() + 5000
            false
        }
        var lastIdx = -2
        val updater = object : Runnable {
            override fun run() {
                val idx = Lyrics.lineAt(lines, Engine.positionMs)
                if (idx != lastIdx) {
                    lastIdx = idx
                    views.forEachIndexed { i, tv ->
                        val active = i == idx
                        tv.setTextColor(if (active) accent() else p.dim)
                        tv.textSize = if (active) 20f else 17f
                        tv.typeface = Typeface.create("sans-serif-medium",
                            if (active) Typeface.BOLD else Typeface.NORMAL)
                        tv.background = if (active) rounded(p.surfaceUp, 14, p.hairline) else null
                    }
                    if (follow && System.currentTimeMillis() > manualUntil && idx in views.indices) {
                        val target = views[idx]
                        scroll.post {
                            val y = (target.top - scroll.height / 2 + target.height / 2)
                                .coerceAtLeast(0)
                            scroll.smoothScrollTo(0, y)
                        }
                    }
                }
                handler.postDelayed(this, 250)
            }
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle(song.title)
            .setView(scroll)
            .setPositiveButton("Tutup", null)
            .setNeutralButton("Ikuti lirik") { _, _ -> }
            .create()
        dialog.setOnShowListener {
            handler.post(updater)
            // Tombol Ikuti tidak menutup dialog: langsung kembali mengikuti.
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.setOnClickListener {
                follow = true; manualUntil = 0L; lastIdx = -2
            }
        }
        dialog.setOnDismissListener { handler.removeCallbacks(updater) }
        dialog.show()
    }

    /**
     * Cari lirik online di LRCLIB (v1.8, opt-in). Hanya dipanggil dari
     * ketukan pengguna saat saklar menyala. Yang dikirim hanya judul
     * dan artis lagu; tanpa akun, tanpa API key, tanpa data pribadi.
     * Hasil ditampilkan untuk dipilih, lalu disimpan ke cache lokal.
     */
    private fun searchOnlineLyrics(song: Song) {
        if (!Prefs.onlineLyrics(this)) {
            toast("Cari lirik online masih mati di Setelan")
            return
        }
        toast("Mencari lirik di LRCLIB...")
        Thread {
            var error: String? = null
            val results = mutableListOf<org.json.JSONObject>()
            try {
                val q = StringBuilder("https://lrclib.net/api/search?track_name=")
                    .append(URLEncoder.encode(song.title, "UTF-8"))
                if (song.artist != "Artis tidak dikenal") {
                    q.append("&artist_name=")
                        .append(URLEncoder.encode(song.artist, "UTF-8"))
                }
                val conn = URL(q.toString()).openConnection() as HttpURLConnection
                conn.connectTimeout = 10000
                conn.readTimeout = 10000
                conn.setRequestProperty("User-Agent",
                    "TokiPlay/${appVersion()} (pemutar musik Mikumiteru; lirik online opt-in)")
                conn.setRequestProperty("Accept", "application/json")
                val code = conn.responseCode
                if (code == 429) {
                    error = "LRCLIB lagi membatasi permintaan. Tunggu sebentar, coba lagi ya."
                } else if (code != 200) {
                    error = "LRCLIB menjawab HTTP $code. Lirik belum bisa dicari sekarang."
                } else {
                    val body = conn.inputStream.bufferedReader(Charsets.UTF_8)
                        .use { it.readText() }
                    val arr = org.json.JSONArray(body)
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        if (o.optBoolean("instrumental", false)) continue
                        val synced = o.optString("syncedLyrics", "")
                        val plain = o.optString("plainLyrics", "")
                        if (synced.isNotBlank() || plain.isNotBlank()) results.add(o)
                    }
                }
                conn.disconnect()
            } catch (e: Exception) {
                error = "Tidak bisa menghubungi LRCLIB. Cek koneksi internet HP, lalu coba lagi."
            }
            runOnUiThread {
                if (error != null) {
                    AlertDialog.Builder(this)
                        .setTitle("Cari lirik online")
                        .setMessage(error)
                        .setPositiveButton("Mengerti", null)
                        .show()
                    return@runOnUiThread
                }
                if (results.isEmpty()) {
                    AlertDialog.Builder(this)
                        .setTitle("Cari lirik online")
                        .setMessage("Tidak ketemu lirik untuk \"${song.title}\" di LRCLIB. " +
                            "Basis datanya sumbangan komunitas, jadi lagu lokal/baru " +
                            "sering belum ada. File .lrc pendamping tetap bisa dipakai.")
                        .setPositiveButton("Mengerti", null)
                        .show()
                    return@runOnUiThread
                }
                val labels = results.map { o ->
                    val synced = o.optString("syncedLyrics", "").isNotBlank()
                    val dur = o.optInt("duration", 0)
                    o.optString("trackName", song.title) + " — " +
                        o.optString("artistName", song.artist) +
                        (if (dur > 0) " · ${fmtTime(dur * 1000L)}" else "") +
                        " · " + if (synced) "sinkron" else "polos"
                }.toTypedArray()
                AlertDialog.Builder(this)
                    .setTitle("Pilih lirik untuk ${song.title}")
                    .setItems(labels) { _, which ->
                        val o = results[which]
                        val text = o.optString("syncedLyrics", "")
                            .ifBlank { o.optString("plainLyrics", "") }
                        Thread {
                            runCatching { Lyrics.saveCache(this, song, text) }
                            runOnUiThread {
                                lyrics = Lyrics.parseText(text)
                                lyricsForId = song.id
                                toast("Lirik tersimpan lokal untuk lagu ini")
                                refreshNowPlaying()
                                if (warungOverlay.visibility == View.VISIBLE) refreshWarung()
                                lyricsDialog()
                            }
                        }.start()
                    }
                    .setNegativeButton("Batal", null)
                    .show()
            }
        }.start()
    }

    private fun abDialog() {
        val a = Engine.abA; val b = Engine.abB
        val status = when {
            a >= 0 && b > a -> "A-B aktif: ${fmtTime(a)} sampai ${fmtTime(b)}, diulang terus."
            a >= 0 -> "Titik A di ${fmtTime(a)}. Putar sampai titik akhir, lalu set B."
            else -> "Set titik A, putar sampai titik akhir, lalu set B. Bagian itu diulang terus."
        }
        val items = arrayOf(
            "Set A di posisi sekarang (${fmtTime(Engine.positionMs)})",
            "Set B di posisi sekarang (${fmtTime(Engine.positionMs)})",
            "Hapus A-B"
        )
        AlertDialog.Builder(this)
            .setTitle("Ulang A-B")
            .setMessage(status)
            .setItems(items) { _, which ->
                when (which) {
                    0 -> { Engine.setAbA(); toast("Titik A di ${fmtTime(Engine.abA)}") }
                    1 -> {
                        Engine.setAbB()
                        toast(if (Engine.abB > Engine.abA)
                            "A-B aktif ${fmtTime(Engine.abA)}–${fmtTime(Engine.abB)}"
                        else "Titik B harus sesudah A")
                    }
                    2 -> { Engine.clearAb(); toast("A-B dihapus") }
                }
                refreshToolStatus()
            }
            .setPositiveButton("Tutup", null)
            .show()
    }

    private fun bookmarkDialog() {
        val song = Engine.current ?: return
        val saved = Prefs.bookmarks(this)[song.id]
        val items = mutableListOf("Simpan bookmark di ${fmtTime(Engine.positionMs)}")
        if (saved != null) {
            items.add("Lompat ke bookmark (${fmtTime(saved)})")
            items.add("Hapus bookmark")
        }
        AlertDialog.Builder(this)
            .setTitle("Bookmark · ${song.title}")
            .setMessage(if (saved != null) "Bookmark tersimpan di ${fmtTime(saved)}."
                        else "Belum ada bookmark untuk lagu ini.")
            .setItems(items.toTypedArray()) { _, which ->
                when (which) {
                    0 -> {
                        Prefs.setBookmark(this, song.id, Engine.positionMs)
                        toast("Bookmark di ${fmtTime(Engine.positionMs)}")
                    }
                    1 -> saved?.let { Engine.seekTo(it) }
                    2 -> { Prefs.setBookmark(this, song.id, null); toast("Bookmark dihapus") }
                }
                refreshToolStatus()
            }
            .setPositiveButton("Tutup", null)
            .show()
    }

    private fun speedPitchDialog() {
        val p = pal()
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(8))
        }
        col.addView(sliderRow("Kecepatan", "${Prefs.speedPct(this)}%", 150,
            Prefs.speedPct(this) - 50) { v ->
            Prefs.setSpeedPct(this, v + 50); Engine.applySpeedPitch()
            "${v + 50}%"
        })
        col.addView(sliderRow("Pitch", "${Prefs.pitchPct(this)}%", 150,
            Prefs.pitchPct(this) - 50) { v ->
            Prefs.setPitchPct(this, v + 50); Engine.applySpeedPitch()
            "${v + 50}%"
        })
        col.addView(text("100% = normal. Pitch terpisah bergantung perangkat.", 13f, p.dim))
        AlertDialog.Builder(this)
            .setTitle("Kecepatan & pitch")
            .setView(col)
            .setPositiveButton("Selesai") { _, _ -> refreshToolStatus() }
            .setNeutralButton("Reset 100%") { _, _ ->
                Prefs.setSpeedPct(this, 100); Prefs.setPitchPct(this, 100)
                Engine.applySpeedPitch(); refreshToolStatus()
            }
            .show()
    }

    private fun queueDialog() {
        if (Engine.queue.isEmpty()) { toast("Antrean kosong"); return }
        val labels = Engine.queue.mapIndexed { i, s ->
            (if (i == Engine.index) "▶ " else "${i + 1}. ") + s.title
        }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Antrean putar")
            .setItems(labels) { _, which -> Engine.jumpTo(which) }
            .setPositiveButton("Tutup", null)
            .show()
    }


    // ---------- Mode Full Screen (pengganti Mode Warung, v1.7) ----------
    private fun buildWarung(): FrameLayout {
        val p = pal()
        val frame = FrameLayout(this).apply { setBackgroundColor(p.bg) }
        charLayer(nowPlaying = true)?.let { frame.addView(it, FrameLayout.LayoutParams(-1, -1)) }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(18), dp(24), dp(20))
        }
        fsTopBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        }
        warungClock = text("--:--", 16f, p.dim, bold = true)
        fsTopBar.addView(warungClock, LinearLayout.LayoutParams(0, -2, 1f))
        fsTopBar.addView(text("FULL SCREEN · TOKIPLAY", 13f, accent(), bold = true))
        fsTopBar.addView(iconButton("✕", 24f, p.text) { closeWarung() }.apply {
            contentDescription = "Keluar Full Screen"
        })
        col.addView(fsTopBar, LinearLayout.LayoutParams(-1, -2))

        fsCover = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = coverBg(p.surface, p.hairline)
            clipToOutline = true
            elevation = dp(12).toFloat()
            setImageBitmap(themeFallbackCover())
        }
        col.addView(fsCover, LinearLayout.LayoutParams(dp(280), 0, 1f).apply {
            topMargin = dp(14)
        })
        warungTitle = text("-", 28f, p.text, bold = true, serif = true).apply {
            gravity = Gravity.CENTER; maxLines = 2
        }
        col.addView(warungTitle, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) })
        warungArtist = text("-", 16f, accent(), bold = true).apply {
            gravity = Gravity.CENTER; maxLines = 1
        }
        col.addView(warungArtist)

        // Auto lyrics di full screen: baris sebelum / aktif / sesudah.
        fsLyricPrev = text("", 15f, p.faint).apply { gravity = Gravity.CENTER; maxLines = 2 }
        fsLyricCur = text("", 21f, p.text, bold = true).apply {
            gravity = Gravity.CENTER; maxLines = 3
            background = rounded(p.surfaceUp, 16, p.hairline)
            setPadding(dp(16), dp(10), dp(16), dp(10))
        }
        fsLyricNext = text("", 15f, p.faint).apply { gravity = Gravity.CENTER; maxLines = 2 }
        col.addView(fsLyricPrev, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(18) })
        col.addView(fsLyricCur, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })
        col.addView(fsLyricNext, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) })

        // Progress bar gradien aksen -> mustard.
        val track = FrameLayout(this).apply {
            background = rounded(p.hairline, 3)
        }
        fsProgress = View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(accent(), Themes.MUSTARD)).apply { cornerRadius = dp(3).toFloat() }
        }
        track.addView(fsProgress, FrameLayout.LayoutParams(0, dp(6)))
        col.addView(track, LinearLayout.LayoutParams(-1, dp(6)).apply { topMargin = dp(18) })

        fsControls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, 0)
        }
        fsControls.addView(iconButton("⏮", 36f, p.text) { Engine.prev() })
        fsPlay = TextView(this).apply {
            text = "▶"; textSize = 30f; gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#1A1408"))
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL; setColor(Themes.MUSTARD)
            }
            elevation = dp(8).toFloat()
            isClickable = true
            contentDescription = "Putar atau jeda"
            setOnClickListener { Engine.toggle() }
        }
        fsControls.addView(fsPlay, LinearLayout.LayoutParams(dp(72), dp(72)).apply {
            leftMargin = dp(14); rightMargin = dp(14)
        })
        fsControls.addView(iconButton("⏭", 36f, p.text) { Engine.next() })
        col.addView(fsControls)
        fsVolumeRow = volumeRow { seek, label, icon ->
            fsVolSeek = seek; fsVolLabel = label; fsVolIcon = icon
        }
        col.addView(fsVolumeRow, LinearLayout.LayoutParams(-1, -2))
        col.addView(text("Ketuk layar: kontrol tampil/sembunyi · ✕ untuk keluar", 13f, p.dim).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(14), 0, 0)
        })
        frame.addView(col, FrameLayout.LayoutParams(-1, -1))
        frame.isClickable = true
        frame.setOnClickListener {
            fsControlsShown = !fsControlsShown
            val vis = if (fsControlsShown) View.VISIBLE else View.INVISIBLE
            fsControls.visibility = vis
            if (::fsVolumeRow.isInitialized) fsVolumeRow.visibility = vis
            fsTopBar.visibility = vis
        }
        return frame
    }

    private fun applyImmersive(on: Boolean) {
        if (Build.VERSION.SDK_INT >= 30) {
            window.insetsController?.let { c ->
                if (on) {
                    c.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                    c.systemBarsBehavior =
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                } else {
                    c.show(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                }
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = if (on)
                (View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
            else View.SYSTEM_UI_FLAG_VISIBLE
        }
    }

    private fun openWarung() {
        fsControlsShown = true
        if (::fsControls.isInitialized) {
            fsControls.visibility = View.VISIBLE
            if (::fsVolumeRow.isInitialized) fsVolumeRow.visibility = View.VISIBLE
            fsTopBar.visibility = View.VISIBLE
        }
        if (settingsOpen) closeSettings()
        warungOverlay.visibility = View.VISIBLE
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        applyImmersive(true)
        Engine.current?.let { ensureLyrics(it) }
        refreshWarung()
    }

    private fun closeWarung() {
        warungOverlay.visibility = View.GONE
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        applyImmersive(false)
    }

    private fun refreshWarung() {
        if (!::warungClock.isInitialized) return
        warungClock.text = SimpleDateFormat("HH.mm",
            Locale("id", "ID")).format(Date())
        val song = Engine.current
        warungTitle.text = song?.title ?: "Belum ada lagu"
        warungArtist.text = song?.let { "${dispArtist(it)} · ${it.formatLabel}" }
            ?: "Pilih lagu dari library"
        if (song != null && ::fsCover.isInitialized) {
            CoverLoader.load(this, song, fsCover, themeFallbackCover())
        }
        if (::fsPlay.isInitialized) fsPlay.text = if (Engine.showsPauseIcon) "⏸" else "▶"
        syncVolumeUi()
        if (::fsLyricCur.isInitialized) {
            if (song != null && lyricsForId != song.id) ensureLyrics(song)
            if (lyrics.isEmpty()) {
                fsLyricPrev.text = ""
                fsLyricCur.text = "Tidak ada lirik untuk lagu ini."
                fsLyricNext.text = if (Prefs.onlineLyrics(this))
                    "Buka Lirik di Now Playing untuk cari online."
                else "Simpan .lrc pendamping, atau pakai lagu berlirik tertanam."
            } else {
                val idx = Lyrics.lineAt(lyrics, Engine.positionMs)
                fsLyricPrev.text = lyrics.getOrNull(idx - 1)?.text ?: ""
                fsLyricCur.text = lyrics.getOrNull(idx)?.text
                    ?: lyrics.firstOrNull()?.text ?: ""
                fsLyricNext.text = lyrics.getOrNull(idx + 1)?.text ?: ""
            }
        }
        if (::fsProgress.isInitialized && Engine.durationMs > 0) {
            val parentW = (fsProgress.parent as? View)?.width ?: 0
            if (parentW > 0) {
                val w = (parentW * Engine.positionMs / Engine.durationMs).toInt()
                fsProgress.layoutParams = FrameLayout.LayoutParams(w, dp(6))
            }
        }
    }

    // ---------- refresh berkala ----------
    private fun tick() {
        val song = Engine.current
        if (song != null && song.id != lastSongId) {
            lastSongId = song.id
            refreshPlayerUi()
        }
        if (miniPlayer.visibility == View.VISIBLE && Engine.durationMs > 0) {
            val parentW = (miniProgress.parent as View).width
            if (parentW > 0) {
                val w = (parentW * Engine.positionMs / Engine.durationMs).toInt()
                miniProgress.layoutParams = FrameLayout.LayoutParams(w, dp(4))
            }
        }
        // Volume tombol fisik HP ikut tersinkron ke slider (audit v1.9.3).
        if (npOverlay.visibility == View.VISIBLE ||
            warungOverlay.visibility == View.VISIBLE) syncVolumeUi()
        if (npOverlay.visibility == View.VISIBLE) {
            if (!seeking && Engine.durationMs > 0) {
                npSeek.progress = (Engine.positionMs * 1000 / Engine.durationMs).toInt()
            }
            npPos.text = fmtTime(Engine.positionMs)
            npDur.text = fmtTime(Engine.durationMs)
            npViz.playing = Engine.isPlaying
            npViz.invalidate()
            npRing.playing = Engine.isPlaying
            npRing.invalidate()
            updateGaplessPill()
            if (lyrics.isNotEmpty()) {
                val idx = Lyrics.lineAt(lyrics, Engine.positionMs)
                val line = lyrics.getOrNull(idx)?.text ?: ""
                val next = lyrics.getOrNull(idx + 1)?.text ?: ""
                val shown = if (next.isNotEmpty()) "\"$line\"\n$next" else "\"$line\""
                if (npLyric.text.toString() != shown) npLyric.text = shown
            }
        }
        if (warungOverlay.visibility == View.VISIBLE) refreshWarung()
    }

    private fun refreshPlayerUi() {
        val song = Engine.current
        miniPlayer.visibility = if (song == null) View.GONE else View.VISIBLE
        if (song != null) {
            miniTitle.text = song.title
            miniArtist.text = song.artist
            miniPlay.text = if (Engine.showsPauseIcon) "⏸" else "▶"
            CoverLoader.load(this, song, miniCover, themeFallbackCover())
        }
        if (npOverlay.visibility == View.VISIBLE) refreshNowPlaying()
        if (warungOverlay.visibility == View.VISIBLE) refreshWarung()
    }

    // ---------- pembantu UI ----------
    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    /**
     * Empat suara tipografi (mockup r2 v1.9.1), semua font sistem
     * Android tanpa unduhan: serif elegan (judul halaman, wordmark,
     * judul lagu), sans bersih (isi menu), mono (label seksi, chip
     * format, waktu, angka), sans-condensed (chip, tombol, navigasi).
     */
    private fun text(s: String, size: Float, color: Int, bold: Boolean = false,
                     serif: Boolean = false, italic: Boolean = false,
                     mono: Boolean = false, condensed: Boolean = false): TextView =
        TextView(this).apply {
            text = s; textSize = size; setTextColor(color)
            val family = when {
                mono -> "monospace"
                condensed -> "sans-serif-condensed"
                serif -> "serif"
                bold -> "sans-serif-medium"
                else -> "sans-serif"
            }
            val style = (if (bold) Typeface.BOLD else 0) or
                (if (italic) Typeface.ITALIC else 0)
            typeface = Typeface.create(family, style)
        }

    private fun rounded(color: Int, radiusDp: Int, stroke: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(color)
            if (stroke != null) setStroke(dp(1), stroke)
        }

    private fun ripple(color: Int): RippleDrawable =
        RippleDrawable(ColorStateList.valueOf((accent() and 0x00FFFFFF) or 0x33000000),
            if (color == Color.TRANSPARENT) null else ColorDrawable(color), null)

    private fun onAccent(): Int {
        val a = accent()
        val lum = (0.299 * Color.red(a) + 0.587 * Color.green(a) + 0.114 * Color.blue(a)) / 255
        return if (lum > 0.55) Color.parseColor("#10201F") else Color.WHITE
    }

    private fun iconButton(symbol: String, size: Float, color: Int, onClick: () -> Unit): TextView =
        TextView(this).apply {
            text = symbol; textSize = size; setTextColor(color)
            gravity = Gravity.CENTER
            minimumWidth = dp(52); minimumHeight = dp(52)
            background = ripple(Color.TRANSPARENT)
            isClickable = true
            contentDescription = symbol
            setOnClickListener { onClick() }
        }

    private fun chipButton(label: String, filled: Boolean, onClick: () -> Unit): TextView {
        val p = pal()
        return TextView(this).apply {
            text = label; textSize = 11.5f
            setTextColor(if (filled) onAccent() else p.text)
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            gravity = Gravity.CENTER
            minimumHeight = dp(48)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = if (filled) GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(accent(), Themes.MUSTARD)).apply {
                    cornerRadius = dp(24).toFloat()
                }
            else rounded(p.surface, 24, p.hairline)
            elevation = dp(if (filled) 4 else 2).toFloat()
            foreground = ripple(Color.TRANSPARENT)
            isClickable = true
            layoutParams = LinearLayout.LayoutParams(-2, -2)
            setOnClickListener { onClick() }
        }
    }

    /** Ganti gaya chip terpilih/tidak di tempat, tanpa membangun ulang layar. */
    private fun styleChip(tv: TextView, filled: Boolean) {
        val p = pal()
        tv.setTextColor(if (filled) onAccent() else p.text)
        tv.background = if (filled) GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(accent(), Themes.MUSTARD)).apply {
                cornerRadius = dp(24).toFloat()
            }
        else rounded(p.surface, 24, p.hairline)
        tv.elevation = dp(if (filled) 4 else 2).toFloat()
    }

    private fun primaryButton(label: String, onClick: () -> Unit): TextView =
        chipButton(label, filled = true, onClick = onClick).apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2)
        }

    private fun emptyState(message: String): View {
        val p = pal()
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(36), dp(24), dp(36))
        }
        themeCharBitmap()?.let {
            col.addView(ImageView(this).apply {
                setImageBitmap(it); scaleType = ImageView.ScaleType.CENTER_CROP
                background = rounded(p.surface, 18, p.hairline); clipToOutline = true
                alpha = 0.9f
            }, LinearLayout.LayoutParams(dp(110), dp(150)))
        }
        col.addView(text(message, 15f, p.dim).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(16), 0, 0)
        })
        return col
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
}
