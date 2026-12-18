package com.dapih.tokiplay

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.View
import android.widget.ImageView
import java.io.File
import java.io.RandomAccessFile
import java.nio.charset.Charset
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * ImageView crop cerdas untuk Panel Manga (v1.9.3): gambar MENGISI
 * panel (cover, bukan FIT_CENTER yang mengecilkan karakter portrait
 * sampai terasa kecil di v1.9.2), tapi titik fokusnya digeser ke
 * wajah/karakter, bukan tengah gambar. Karakter tema kita berdiri
 * di kanan-atas bingkai, jadi gambar portrait fokusnya (0,60; 0,30);
 * cover album persegi/landscape fokus tengah-atas (0,50; 0,38)
 * supaya wajah di cover tidak kepotong. Matriks dihitung ulang tiap
 * bitmap atau ukuran berubah, termasuk cover yang datang async.
 */
class FocalCropImageView(ctx: Context) : ImageView(ctx) {
    init { scaleType = ScaleType.MATRIX }

    override fun setImageBitmap(bm: Bitmap?) {
        super.setImageBitmap(bm)
        applyFocalMatrix()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        applyFocalMatrix()
    }

    private fun applyFocalMatrix() {
        val d = drawable ?: return
        val iw = d.intrinsicWidth
        val ih = d.intrinsicHeight
        val vw = width - paddingLeft - paddingRight
        val vh = height - paddingTop - paddingBottom
        if (iw <= 0 || ih <= 0 || vw <= 0 || vh <= 0) return
        val portrait = ih > iw * 1.05f
        val fx = if (portrait) 0.60f else 0.50f
        val fy = if (portrait) 0.30f else 0.38f
        val scale = maxOf(vw.toFloat() / iw, vh.toFloat() / ih)
        val tx = (vw / 2f - fx * iw * scale)
            .coerceIn(vw - iw * scale, 0f) + paddingLeft
        val ty = (vh / 2f - fy * ih * scale)
            .coerceIn(vh - ih * scale, 0f) + paddingTop
        imageMatrix = android.graphics.Matrix().apply {
            setScale(scale, scale)
            postTranslate(tx, ty)
        }
    }
}

/** Muat cover album di background, cache sederhana di memori. */
object CoverLoader {
    private val pool = Executors.newFixedThreadPool(3)
    private val cache = HashMap<Long, Bitmap?>()

    fun load(ctx: Context, song: Song, target: ImageView, fallback: Bitmap?) {
        // Lagu tanpa album (albumId <= 0) tidak boleh berbagi kunci
        // cache: cover satu lagu bisa nyangkut ke lagu lain.
        val key = if (song.albumId > 0) song.albumId else -song.id
        // Tag SELALU dipasang, termasuk jalur cache (audit v1.9.3):
        // tanpa ini, cover async lagu sebelumnya bisa menimpa cover
        // lagu sekarang yang datang dari cache saat Next cepat.
        target.tag = key
        synchronized(cache) {
            if (cache.containsKey(key)) {
                val bmp = cache[key]
                if (bmp != null) target.setImageBitmap(bmp) else target.setImageBitmap(fallback)
                return
            }
        }
        target.setImageBitmap(fallback)
        pool.execute {
            var bmp: Bitmap? = null
            try {
                ctx.contentResolver.openInputStream(song.artUri)?.use { input ->
                    bmp = BitmapFactory.decodeStream(input)
                }
            } catch (e: Exception) { bmp = null }
            synchronized(cache) {
                if (cache.size > 120) cache.clear()
                cache[key] = bmp
            }
            target.post {
                if (target.tag == key && bmp != null) target.setImageBitmap(bmp)
            }
        }
    }

    fun cached(albumId: Long): Bitmap? = synchronized(cache) { cache[albumId] }
}

/** Warna rata-rata tepi cover, digelapkan, untuk latar Now Playing. */
fun coverTint(bmp: Bitmap, dark: Boolean): Int {
    val small = Bitmap.createScaledBitmap(bmp, 12, 12, true)
    var r = 0L; var g = 0L; var b = 0L; var n = 0
    for (x in 0 until 12) for (y in 0 until 12) {
        if (x in 3..8 && y in 3..8) continue
        val p = small.getPixel(x, y)
        r += Color.red(p); g += Color.green(p); b += Color.blue(p); n++
    }
    if (n == 0) return Color.TRANSPARENT
    val f = if (dark) 0.32f else 0.88f
    return Color.rgb(
        ((r / n) * f + if (dark) 4 else 30).toInt().coerceIn(0, 255),
        ((g / n) * f + if (dark) 10 else 30).toInt().coerceIn(0, 255),
        ((b / n) * f + if (dark) 12 else 30).toInt().coerceIn(0, 255)
    )
}

/** Cincin penanda jam di sekeliling cover: sidik jari Toki. */
class ClockRingView(ctx: Context) : View(ctx) {
    var accent: Int = Themes.signature[0]
    var playing: Boolean = false
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f; val cy = height / 2f
        val radius = minOf(width, height) / 2f - dp(6)
        val now = System.currentTimeMillis()
        val sweep = if (playing) (now % 60000) / 60000f else 0f
        for (i in 0 until 60) {
            val angle = (i / 60f * 2 * PI - PI / 2).toFloat()
            val major = i % 5 == 0
            val len = if (major) dp(11) else dp(6)
            val active = i / 60f <= sweep
            paint.color = when {
                active && playing -> Themes.MUSTARD
                major -> accent
                else -> (accent and 0x00FFFFFF) or 0x66000000
            }
            paint.strokeWidth = if (major) dp(3) else dp(2)
            canvas.drawLine(
                cx + cos(angle) * (radius - len), cy + sin(angle) * (radius - len),
                cx + cos(angle) * radius, cy + sin(angle) * radius, paint
            )
        }
        // Kilau bintang kecil di kanan atas, aksen anime yang hemat.
        paint.color = Themes.MUSTARD
        paint.style = Paint.Style.FILL
        val sx = cx + radius * 0.78f; val sy = cy - radius * 0.82f; val s = dp(7)
        val path = android.graphics.Path().apply {
            moveTo(sx, sy - s); lineTo(sx + s * 0.28f, sy - s * 0.28f)
            lineTo(sx + s, sy); lineTo(sx + s * 0.28f, sy + s * 0.28f)
            lineTo(sx, sy + s); lineTo(sx - s * 0.28f, sy + s * 0.28f)
            lineTo(sx - s, sy); lineTo(sx - s * 0.28f, sy - s * 0.28f)
            close()
        }
        canvas.drawPath(path, paint)
        paint.style = Paint.Style.STROKE
    }

    private fun dp(v: Int) = v * resources.displayMetrics.density
}

/**
 * Visualizer dekoratif mengikuti waktu putar.
 * Catatan jujur: ini pola animasi, bukan analisis gelombang audio asli,
 * karena API visualizer Android meminta izin mikrofon dan TokiPlay
 * sengaja tidak meminta izin itu.
 */
class VisualizerView(ctx: Context) : View(ctx) {
    var accent: Int = Themes.signature[0]
    var mode: Int = 0 // 0 kendang, 1 gelombang, 2 cincin
    var playing: Boolean = false
    var seed: Long = 1
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }

    override fun onDraw(canvas: Canvas) {
        val t = System.currentTimeMillis() / 1000.0
        val energy = if (playing) 1.0 else 0.18
        when (mode) {
            1 -> drawWave(canvas, t, energy)
            2 -> drawRing(canvas, t, energy)
            else -> drawBars(canvas, t, energy)
        }
    }

    private fun level(i: Int, t: Double, energy: Double): Double {
        val s = seed % 97
        val v = abs(sin(t * 3.1 + i * 0.55 + s)) * 0.55 +
            abs(sin(t * 7.3 + i * 1.31)) * 0.30 +
            abs(sin(t * 1.7 + i * 0.23)) * 0.35
        return (0.12 + v * energy).coerceIn(0.08, 1.0)
    }

    private fun drawBars(canvas: Canvas, t: Double, energy: Double) {
        val bars = 28
        val gap = width / bars.toFloat()
        paint.strokeWidth = gap * 0.52f
        for (i in 0 until bars) {
            val h = (level(i, t, energy) * height * 0.92).toFloat()
            // Dua pukulan kendang berat berwarna mustard.
            paint.color = if (i == 7 || i == 19) Themes.MUSTARD else accent
            val x = gap * i + gap / 2
            canvas.drawLine(x, height - h, x, height.toFloat(), paint)
        }
    }

    private fun drawWave(canvas: Canvas, t: Double, energy: Double) {
        paint.color = accent
        paint.strokeWidth = dp(3)
        paint.style = Paint.Style.STROKE
        val path = android.graphics.Path()
        val steps = 90
        for (i in 0..steps) {
            val x = width * i / steps.toFloat()
            val env = sin(i / steps.toDouble() * PI)
            val y = height / 2f + (sin(t * 5 + i * 0.42 + seed % 13) * height * 0.34 * env * energy).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        canvas.drawPath(path, paint)
        paint.style = Paint.Style.FILL
    }

    private fun drawRing(canvas: Canvas, t: Double, energy: Double) {
        val cx = width / 2f; val cy = height / 2f
        val base = minOf(width, height) / 2f * 0.55f
        paint.strokeWidth = dp(3)
        val spokes = 36
        for (i in 0 until spokes) {
            val angle = (i / spokes.toFloat() * 2 * PI).toFloat()
            val len = base + (level(i, t, energy) * height * 0.30).toFloat()
            paint.color = if (i % 9 == 0) Themes.MUSTARD else accent
            canvas.drawLine(
                cx + cos(angle) * base, cy + sin(angle) * base,
                cx + cos(angle) * len, cy + sin(angle) * len, paint
            )
        }
    }

    private fun dp(v: Int) = v * resources.displayMetrics.density
}

/** Garis kecepatan + kilau halus khas anime, digambar tipis di latar. */
class AnimeBgView(ctx: Context) : View(ctx) {
    var accent: Int = Themes.signature[0]
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    override fun onDraw(canvas: Canvas) {
        paint.color = accent
        paint.alpha = 36
        paint.strokeWidth = dp(2)
        val w = width.toFloat(); val h = height.toFloat()
        // Panel miring ala manga di kanan atas.
        val path = android.graphics.Path().apply {
            moveTo(w * 0.62f, 0f); lineTo(w, 0f); lineTo(w, h * 0.30f); lineTo(w * 0.80f, h * 0.30f); close()
        }
        paint.style = Paint.Style.FILL
        canvas.drawPath(path, paint)
        paint.style = Paint.Style.STROKE
        paint.alpha = 60
        for (i in 0..4) {
            val y = h * (0.08f + i * 0.07f)
            canvas.drawLine(w * (0.70f + i * 0.03f), y, w * 0.98f, y - dp(14), paint)
        }
        paint.alpha = 255
    }
    private fun dp(v: Int) = v * resources.displayMetrics.density
}

data class LyricLine(val timeMs: Long, val text: String)

/**
 * Lirik: file pendamping .lrc dulu, lalu cache hasil cari online
 * (v1.8, hanya ada bila pengguna pernah memilihnya), lalu lirik
 * tertanam di file (ID3 USLT/SYLT untuk MP3, komentar LYRICS untuk
 * FLAC), terakhir .txt. Membaca selalu lokal; pencarian online
 * sendiri ada di MainActivity dan hanya jalan atas ketukan pengguna
 * dengan saklar opt-in menyala.
 */
object Lyrics {
    /** File cache lirik hasil pencarian online pilihan pengguna. */
    fun cacheFile(ctx: Context, song: Song): File =
        File(File(ctx.filesDir, "lyrics-cache"), "${song.id}.lrc")

    /** Simpan lirik pilihan pengguna ke cache lokal aplikasi. */
    fun saveCache(ctx: Context, song: Song, lrcText: String) {
        val f = cacheFile(ctx, song)
        f.parentFile?.mkdirs()
        f.writeText(lrcText, Charsets.UTF_8)
    }

    /** Teks lirik (sinkron .lrc atau polos) jadi baris siap tampil. */
    fun parseText(text: String): List<LyricLine> = textToLines(text)

    fun load(ctx: Context, song: Song): List<LyricLine> {
        if (song.path.isEmpty()) {
            readSidecar(cacheFile(ctx, song))?.let { if (it.isNotEmpty()) return it }
            return bundled(song)
        }
        val base = song.path.substringBeforeLast('.')
        // 1) .lrc pendamping (sinkron, paling akurat)
        readSidecar(File(base + ".lrc"))?.let { if (it.isNotEmpty()) return it }
        // 2) cache lirik online yang pernah dipilih pengguna
        readSidecar(cacheFile(ctx, song))?.let { if (it.isNotEmpty()) return it }
        // 3) tertanam di file
        runCatching { embedded(File(song.path)) }.getOrNull()
            ?.let { if (it.isNotEmpty()) return it }
        // 4) .txt pendamping
        readSidecar(File(base + ".txt"))?.let { if (it.isNotEmpty()) return it }
        // 5) lirik bawaan Mikumiteru untuk lagu kita sendiri
        return bundled(song)
    }

    private fun readSidecar(f: File): List<LyricLine>? {
        return try {
            if (!f.canRead()) return null
            val lines = f.readLines().take(400)
            val parsed = lines.flatMap { parseAll(it) }
            if (parsed.isNotEmpty()) return parsed.sortedBy { it.timeMs }
            val plain = lines.filter { it.isNotBlank() }
                .mapIndexed { i, text -> LyricLine(i * 4000L, text.trim()) }
            plain.ifEmpty { null }
        } catch (e: Exception) { null }
    }

    /** Teks lirik polos/bercap waktu jadi baris; cap waktu di dalam teks dihormati. */
    private fun textToLines(text: String): List<LyricLine> {
        val lines = text.replace("\r\n", "\n").split("\n").take(400)
        val parsed = lines.flatMap { parseAll(it) }
        if (parsed.isNotEmpty()) return parsed.sortedBy { it.timeMs }
        return lines.filter { it.isNotBlank() }
            .mapIndexed { i, t -> LyricLine(i * 4000L, t.trim()) }
    }

    private fun embedded(f: File): List<LyricLine> {
        if (!f.canRead() || f.length() < 16) return emptyList()
        RandomAccessFile(f, "r").use { raf ->
            val head = ByteArray(10)
            raf.readFully(head)
            val magic = String(head, 0, 4, Charsets.US_ASCII)
            return when {
                magic.startsWith("ID3") -> id3Lyrics(raf, head)
                magic == "fLaC" -> flacLyrics(raf)
                magic.startsWith("OggS") -> oggLyrics(f)
                head.copyOfRange(4, 8).toString(Charsets.US_ASCII) == "ftyp" -> mp4Lyrics(f)
                else -> emptyList()
            }
        }
    }

    private fun syncSafe(b: ByteArray, off: Int): Int =
        ((b[off].toInt() and 0x7F) shl 21) or ((b[off + 1].toInt() and 0x7F) shl 14) or
            ((b[off + 2].toInt() and 0x7F) shl 7) or (b[off + 3].toInt() and 0x7F)

    private fun id3Lyrics(raf: RandomAccessFile, head: ByteArray): List<LyricLine> {
        val major = head[3].toInt()
        val tagSize = syncSafe(head, 6).coerceAtMost(4 * 1024 * 1024)
        val tag = ByteArray(tagSize)
        raf.seek(10)
        raf.readFully(tag)
        var pos = 0
        // Lewati extended header bila ada (flag bit 6).
        if (head[5].toInt() and 0x40 != 0 && tagSize > 4) {
            pos = if (major >= 4) syncSafe(tag, 0) else
                ((tag[0].toInt() and 0xFF) shl 24) or ((tag[1].toInt() and 0xFF) shl 16) or
                    ((tag[2].toInt() and 0xFF) shl 8) or (tag[3].toInt() and 0xFF) + 4
        }
        while (pos + 10 <= tag.size) {
            val id = String(tag, pos, 4, Charsets.US_ASCII)
            if (id.isBlank() || id[0] == '\u0000') break
            val size = if (major >= 4) syncSafe(tag, pos + 4) else
                ((tag[pos + 4].toInt() and 0xFF) shl 24) or
                    ((tag[pos + 5].toInt() and 0xFF) shl 16) or
                    ((tag[pos + 6].toInt() and 0xFF) shl 8) or
                    (tag[pos + 7].toInt() and 0xFF)
            if (size <= 0 || pos + 10 + size > tag.size) break
            val frame = tag.copyOfRange(pos + 10, pos + 10 + size)
            when (id) {
                "USLT" -> parseUslt(frame)?.let { if (it.isNotEmpty()) return it }
                "SYLT" -> parseSylt(frame)?.let { if (it.isNotEmpty()) return it }
            }
            pos += 10 + size
        }
        return emptyList()
    }

    private fun charsetFor(enc: Int): Charset = when (enc) {
        1 -> Charsets.UTF_16
        2 -> Charsets.UTF_16BE
        3 -> Charsets.UTF_8
        else -> Charset.forName("ISO-8859-1")
    }

    /** Lewati string berakhiran nol (1 atau 2 byte sesuai encoding). */
    private fun skipTerminated(b: ByteArray, start: Int, enc: Int): Int {
        var i = start
        if (enc == 1 || enc == 2) {
            while (i + 1 < b.size && !(b[i].toInt() == 0 && b[i + 1].toInt() == 0)) i += 2
            return (i + 2).coerceAtMost(b.size)
        }
        while (i < b.size && b[i].toInt() != 0) i++
        return (i + 1).coerceAtMost(b.size)
    }

    private fun parseUslt(frame: ByteArray): List<LyricLine>? {
        if (frame.size < 5) return null
        val enc = frame[0].toInt()
        // 1 byte encoding + 3 byte bahasa + deskripsi berakhiran nol + teks.
        val textStart = skipTerminated(frame, 4, enc)
        if (textStart >= frame.size) return null
        val text = String(frame, textStart, frame.size - textStart, charsetFor(enc))
            .trim('\u0000', ' ', '\n', '\r')
        if (text.isBlank()) return null
        return textToLines(text)
    }

    private fun parseSylt(frame: ByteArray): List<LyricLine>? {
        if (frame.size < 7) return null
        val enc = frame[0].toInt()
        val timeFormat = frame[4].toInt() // 1 = frame MPEG, 2 = milidetik
        if (timeFormat != 2) return null
        var pos = skipTerminated(frame, 6, enc)
        val out = mutableListOf<LyricLine>()
        while (pos < frame.size && out.size < 400) {
            val end = skipTerminated(frame, pos, enc)
            val termLen = if (enc == 1 || enc == 2) 2 else 1
            val textEnd = (end - termLen).coerceAtLeast(pos)
            val text = String(frame, pos, textEnd - pos, charsetFor(enc)).trim()
            if (end + 4 > frame.size) break
            val ts = ((frame[end].toInt() and 0xFF) shl 24) or
                ((frame[end + 1].toInt() and 0xFF) shl 16) or
                ((frame[end + 2].toInt() and 0xFF) shl 8) or
                (frame[end + 3].toInt() and 0xFF)
            if (text.isNotEmpty()) out.add(LyricLine(ts.toLong(), text))
            pos = end + 4
        }
        return out.sortedBy { it.timeMs }.ifEmpty { null }
    }

    private fun flacLyrics(raf: RandomAccessFile): List<LyricLine> {
        raf.seek(4)
        while (true) {
            val h = raf.read()
            if (h < 0) return emptyList()
            val last = h and 0x80 != 0
            val type = h and 0x7F
            val lenBytes = ByteArray(3); raf.readFully(lenBytes)
            val len = ((lenBytes[0].toInt() and 0xFF) shl 16) or
                ((lenBytes[1].toInt() and 0xFF) shl 8) or (lenBytes[2].toInt() and 0xFF)
            if (type == 4 && len in 1..(4 * 1024 * 1024)) {
                val block = ByteArray(len); raf.readFully(block)
                return vorbisLyrics(block)
            }
            raf.seek(raf.filePointer + len)
            if (last) return emptyList()
        }
    }

    private fun vorbisLyrics(b: ByteArray): List<LyricLine> {
        fun u32le(off: Int): Int {
            if (off + 4 > b.size) return -1
            return (b[off].toInt() and 0xFF) or ((b[off + 1].toInt() and 0xFF) shl 8) or
                ((b[off + 2].toInt() and 0xFF) shl 16) or ((b[off + 3].toInt() and 0xFF) shl 24)
        }
        var pos = 0
        val vendorLen = u32le(pos); if (vendorLen < 0) return emptyList()
        pos += 4 + vendorLen
        val count = u32le(pos); if (count < 0 || count > 10000) return emptyList()
        pos += 4
        repeat(count) {
            val len = u32le(pos); if (len < 0 || pos + 4 + len > b.size) return emptyList()
            val entry = String(b, pos + 4, len, Charsets.UTF_8)
            pos += 4 + len
            val eq = entry.indexOf('=')
            if (eq > 0) {
                val key = entry.substring(0, eq).uppercase()
                if (key == "LYRICS" || key == "UNSYNCEDLYRICS") {
                    return textToLines(entry.substring(eq + 1))
                }
            }
        }
        return emptyList()
    }


    // Lirik bawaan Mikumiteru (v1.7): teks verbatim Dapih dari file
    // .ass lyrics video di workspace, timing dari file yang sama.
    // Hanya dipakai bila lagu tidak punya .lrc/lirik tertanam sendiri.
    private val bundledKuTau = listOf(
        LyricLine(15560L, "Gak usah gengsi,"),
        LyricLine(18200L, "gak usah sembunyi"),
        LyricLine(20400L, "Gerak-gerikmu sudah aku mengerti"),
        LyricLine(23420L, "Tatap matamu bilang ingin dekat"),
        LyricLine(27500L, "Tanya kabar cuma alasan memikat"),
        LyricLine(30000L, "Sok jual mahal tapi kode terus"),
        LyricLine(32119L, "Ku tangkap sinyalmu secara mulus"),
        LyricLine(38480L, "Sedih banget kamu merasa tau"),
        LyricLine(41500L, "Padahal memang iya ku mau kamu"),
        LyricLine(45460L, "Jangan banyak mikir, datang kemari"),
        LyricLine(49000L, "Gak usah tebak-tebak buah manggis lagi"),
        LyricLine(52420L, "Kalau udah peka ya cepat gerak"),
        LyricLine(56000L, "Langkahmu lambat bikin ku agak muak"),
        LyricLine(60200L, "Tatap mataku, gak usah ragu"),
        LyricLine(63500L, "Ku udah tau apa yang kau mau"),
        LyricLine(66820L, "1, 2, 3, hit the place"),
        LyricLine(69020L, "Ku tau yang kau mau"),
        LyricLine(72000L, "Ku tau yang kau cari"),
        LyricLine(75539L, "Gak usah pura-pura"),
        LyricLine(78000L, "Dekatlah kau mari"),
        LyricLine(80000L, "Senyum tipis itu sudah jadi bukti"),
        LyricLine(84220L, "Ku tau yang kau mau"),
        LyricLine(86000L, "Tak usah kau sembunyi"),
        LyricLine(89500L, "Ma-ma-ma-ma-ma-ma-ma"),
        LyricLine(92000L, "Tak usah ada garam"),
        LyricLine(94500L, "Malam ini cerita, jangan dibuat buram"),
        LyricLine(97080L, "Be my Gwen, I'll be your Spiderman"),
        LyricLine(100759L, "Gak usah banyak alibi"),
        LyricLine(103000L, "Let's execute the plan"),
        LyricLine(106880L, "Gak perlu kata-kata manis yang palsu"),
        LyricLine(110000L, "Cukup tatapan mata"),
        LyricLine(112000L, "Ku tau yang kau mau"),
        LyricLine(113600L, "Are you ready? Bring it baby!"),
        LyricLine(116860L, "Ku tau yang kau mau"),
        LyricLine(120000L, "Ku tau yang kau cari"),
        LyricLine(123420L, "Gak usah pura-pura"),
        LyricLine(126000L, "Mendekatlah kemari"),
        LyricLine(128000L, "Senyum tipis itu sudah jadi bukti"),
        LyricLine(132220L, "Ku tau yang kau mau"),
        LyricLine(136000L, "Ku tau yang kau mau"),
        LyricLine(139000L, "Ku tau yang kau mau"),
        LyricLine(142700L, "Ku tau yang kau mau"),
        LyricLine(147000L, "Ku tau yang kau mau"),
        LyricLine(159320L, "Ku tau yang kau mau"),
    )
    private val bundledMasihBernyawa = listOf(
        LyricLine(24620L, "cita-cita lama kini melapuk di sudut kamar"),
        LyricLine(28540L, "menatap kalender yang berganti tanpa kabar"),
        LyricLine(30600L, "semua rencana indah perlahan runtuh dan buyar"),
        LyricLine(34980L, "berlari kencang tapi melangkah pun aku sukar"),
        LyricLine(38580L, "teman seangkatan sudah melangkah terlalu jauh"),
        LyricLine(42260L, "sementara aku masih terjebak dalam peluh"),
        LyricLine(46240L, "cermin memantulkan tatapan yang makin redup"),
        LyricLine(49540L, "mempertanyakan untuk apa sebenarnya hidup"),
        LyricLine(53020L, "gelap di depan tak ada lagi cahaya"),
        LyricLine(56400L, "mimpinya mati sebelum sempat bernyawa"),
        LyricLine(60780L, "bertahan hidup hanya jadi rutinitas"),
        LyricLine(64400L, "tanpa arah tetap tanpa kepastian"),
        LyricLine(67240L, "MENATAP MASA DEPAN YANG MAKIN SURAM"),
        LyricLine(71500L, "BERDIRI DI PERSIMPANGAN YANG KELAM"),
        LyricLine(75400L, "AKU TERTAWA DI ATAS HARAPAN YANG KARAM"),
        LyricLine(78740L, "MENCOBA TERSENYUM MESKI DUNIA MAKIN KEJAM"),
        LyricLine(82060L, "BIARKAN ESOK DATANG MENGHANTAM DADA"),
        LyricLine(85740L, "AKU SUDAH TERBIASA DENGAN RASA HAMPA"),
        LyricLine(89240L, "MASA DEPAN SURAM TAPI AKU MASIH BERNYAWA"),
        LyricLine(92880L, "MENARI DI ATAS GARIS TAKDIR YANG BUTA"),
        LyricLine(99940L, "kutaku di ini tak ada lagi coretan harapan"),
        LyricLine(108740L, "hanya sisa luka dan yang terpendam apa adanya"),
        LyricLine(117140L, "gelap di depan tak ada lagi cahaya"),
        LyricLine(123740L, "mimpinya mati sebelum sempat bernyawa"),
        LyricLine(131420L, "bertahan hidup hanya jadi rutinitas"),
        LyricLine(134880L, "tanpa arah tetap tanpa kepastian"),
        LyricLine(138400L, "MENATAP MASA DEPAN YANG MAKIN SURAM"),
        LyricLine(142560L, "BERDIRI DI PERSIMPANGAN YANG KELAM"),
        LyricLine(146560L, "AKU TERTAWA DI ATAS HARAPAN YANG KARAM"),
        LyricLine(149960L, "MENCOBA TERSENYUM MESKI DUNIA MAKIN KEJAM"),
        LyricLine(152920L, "BIARKAN ESOK DATANG MENGHANTAM DADA"),
        LyricLine(156680L, "AKU SUDAH TERBIASA DENGAN RASA HAMPA"),
        LyricLine(160240L, "MASA DEPAN SURAM TAPI AKU MASIH BERNYAWA"),
        LyricLine(163760L, "MENARI DI ATAS GARIS TAKDIR YANG BUTA"),
        LyricLine(176820L, "MENATAP MASA DEPAN YANG MAKIN SURAM"),
        LyricLine(183780L, "BERDIRI DI PERSIMPANGAN YANG KELAM"),
        LyricLine(201980L, "AKU TERTAWA DI ATAS HARAPAN YANG KARAM"),
        LyricLine(205820L, "MENCOBA TERSENYUM MESKI DUNIA MAKIN KEJAM"),
        LyricLine(209020L, "BIARKAN ESOK DATANG MENGHANTAM DADA"),
        LyricLine(212720L, "AKU SUDAH TERBIASA DENGAN RASA HAMPA"),
        LyricLine(216300L, "MASA DEPAN SURAM TAPI AKU MASIH BERNYAWA"),
        LyricLine(219460L, "MENARI DI ATAS GARIS TAKDIR YANG BUTA"),
        LyricLine(226840L, "AKU SUDAH TERBIASA DENGAN RASA HAMPA"),
        LyricLine(241420L, "MASA DEPAN SURAM TAPI AKU MASIH BERNYAWA"),
    )

    private fun bundled(song: Song): List<LyricLine> {
        val t = song.title.lowercase()
        return when {
            t.contains("ku tau yang kau mau") -> bundledKuTau
            t.contains("masih bernyawa") -> bundledMasihBernyawa
            else -> emptyList()
        }
    }

    /** Lirik tertanam OGG/Opus: komentar Vorbis LYRICS di paket komentar. */
    private fun oggLyrics(f: File): List<LyricLine> {
        val bytes = readHead(f, 1024 * 1024)
        val marker = byteArrayOf(3) + "vorbis".toByteArray(Charsets.US_ASCII)
        var at = indexOf(bytes, marker)
        if (at < 0) {
            // Opus: paket OpusTags, struktur komentar sama sesudah magic.
            val opus = "OpusTags".toByteArray(Charsets.US_ASCII)
            at = indexOf(bytes, opus)
            if (at < 0) return emptyList()
            return vorbisCommentAt(bytes, at + opus.size)
        }
        return vorbisCommentAt(bytes, at + marker.size)
    }

    private fun vorbisCommentAt(b: ByteArray, start: Int): List<LyricLine> {
        fun u32le(off: Int): Int {
            if (off + 4 > b.size) return -1
            return (b[off].toInt() and 0xFF) or ((b[off + 1].toInt() and 0xFF) shl 8) or
                ((b[off + 2].toInt() and 0xFF) shl 16) or ((b[off + 3].toInt() and 0xFF) shl 24)
        }
        var pos = start
        val vendorLen = u32le(pos); if (vendorLen < 0) return emptyList()
        pos += 4 + vendorLen
        val count = u32le(pos); if (count < 0 || count > 10000) return emptyList()
        pos += 4
        repeat(count) {
            val len = u32le(pos); if (len < 0 || pos + 4 + len > b.size) return emptyList()
            val entry = String(b, pos + 4, len, Charsets.UTF_8)
            pos += 4 + len
            val eq = entry.indexOf('=')
            if (eq > 0) {
                val key = entry.substring(0, eq).uppercase()
                if (key == "LYRICS" || key == "UNSYNCEDLYRICS") {
                    return textToLines(entry.substring(eq + 1))
                }
            }
        }
        return emptyList()
    }

    /** Lirik tertanam M4A/MP4: atom (c)lyr > data, teks UTF-8. */
    private fun mp4Lyrics(f: File): List<LyricLine> {
        val bytes = readHead(f, 8 * 1024 * 1024)
        val lyr = byteArrayOf(0xA9.toByte(), 'l'.code.toByte(), 'y'.code.toByte(), 'r'.code.toByte())
        val at = indexOf(bytes, lyr)
        if (at < 4) return emptyList()
        val dataMark = "data".toByteArray(Charsets.US_ASCII)
        val dAt = indexOf(bytes, dataMark, at)
        if (dAt < 4 || dAt > at + 64) return emptyList()
        val size = ((bytes[dAt - 4].toInt() and 0xFF) shl 24) or
            ((bytes[dAt - 3].toInt() and 0xFF) shl 16) or
            ((bytes[dAt - 2].toInt() and 0xFF) shl 8) or (bytes[dAt - 1].toInt() and 0xFF)
        // data atom: 4 ukuran + 4 "data" + 4 tipe + 4 locale + teks.
        val textStart = dAt + 12
        val textEnd = (dAt - 4 + size).coerceAtMost(bytes.size)
        if (size < 16 || textStart >= textEnd) return emptyList()
        val text = String(bytes, textStart, textEnd - textStart, Charsets.UTF_8)
            .trim('\u0000', ' ', '\n', '\r')
        if (text.isBlank()) return emptyList()
        return textToLines(text)
    }

    private fun readHead(f: File, max: Int): ByteArray {
        val len = minOf(f.length(), max.toLong()).toInt()
        val buf = ByteArray(len)
        RandomAccessFile(f, "r").use { it.readFully(buf) }
        return buf
    }

    private fun indexOf(b: ByteArray, needle: ByteArray, from: Int = 0): Int {
        if (needle.isEmpty() || b.size < needle.size) return -1
        outer@ for (i in from..b.size - needle.size) {
            for (j in needle.indices) if (b[i + j] != needle[j]) continue@outer
            return i
        }
        return -1
    }

    private fun parse(line: String): LyricLine? {
        val m = Regex("""\[(\d+):(\d{2})(?:[.:](\d{1,3}))?](.*)""").find(line.trim()) ?: return null
        val min = m.groupValues[1].toLongOrNull() ?: return null
        val sec = m.groupValues[2].toLongOrNull() ?: return null
        val frac = m.groupValues[3].padEnd(3, '0').take(3).toLongOrNull() ?: 0
        val text = m.groupValues[4].trim()
        if (text.isEmpty()) return null
        return LyricLine(min * 60000 + sec * 1000 + frac, text)
    }

    /** Satu baris .lrc bisa membawa beberapa cap waktu [..][..]teks. */
    private fun parseAll(line: String): List<LyricLine> {
        val stamps = Regex("""\[(\d+):(\d{2})(?:[.:](\d{1,3}))?]""").findAll(line).toList()
        if (stamps.isEmpty()) return emptyList()
        val text = line.replace(Regex("""\[\d+:\d{2}(?:[.:]\d{1,3})?]"""), "").trim()
        if (text.isEmpty()) return emptyList()
        return stamps.map { m ->
            val frac = m.groupValues[3].padEnd(3, '0').take(3).toLongOrNull() ?: 0
            LyricLine(m.groupValues[1].toLong() * 60000 + m.groupValues[2].toLong() * 1000 + frac, text)
        }
    }

    fun lineAt(lines: List<LyricLine>, posMs: Long): Int {
        var idx = -1
        for (i in lines.indices) {
            if (lines[i].timeMs <= posMs) idx = i else break
        }
        return idx
    }
}
