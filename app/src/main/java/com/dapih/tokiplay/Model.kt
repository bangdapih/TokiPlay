package com.dapih.tokiplay

import android.content.ContentUris
import android.content.Context
import android.graphics.Color
import android.net.Uri
import android.provider.MediaStore
import org.json.JSONArray
import org.json.JSONObject

data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val path: String,
    val folder: String,
    val folderPath: String = "",
    val dateAdded: Long = 0L,
    val mimeType: String = "",
    val sizeBytes: Long = 0L
) {
    /** Label format terdeteksi dari ekstensi, fallback MIME MediaStore. */
    val formatLabel: String get() {
        val ext = path.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "mp3" -> "MP3"; "m4a", "m4b", "aac" -> "M4A/AAC"
            "ogg", "oga" -> "OGG"; "opus" -> "OPUS"; "flac" -> "FLAC"
            "wav", "wave" -> "WAV"; "amr" -> "AMR"; "mid", "midi" -> "MIDI"
            "wma" -> "WMA"; "aiff", "aif" -> "AIFF"; "ape" -> "APE"
            "alac" -> "ALAC"; "dsf", "dff" -> "DSD"; "mp4" -> "MP4"
            "3gp", "3gpp" -> "3GP"; "awb" -> "AMR-WB"; "spx" -> "SPEEX"
            else -> when {
                mimeType.contains("mpeg") -> "MP3"
                mimeType.contains("mp4") || mimeType.contains("aac") -> "M4A/AAC"
                mimeType.contains("ogg") -> "OGG"
                mimeType.contains("opus") -> "OPUS"
                mimeType.contains("flac") -> "FLAC"
                mimeType.contains("wav") || mimeType.contains("x-wav") -> "WAV"
                mimeType.contains("amr") -> "AMR"
                mimeType.contains("midi") -> "MIDI"
                ext.isNotEmpty() -> ext.uppercase()
                mimeType.isNotEmpty() -> mimeType.substringAfterLast('/').uppercase()
                else -> "AUDIO"
            }
        }
    }
    val folderKey: String get() = folderPath.ifEmpty { folder }
    val uri: Uri get() = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
    val artUri: Uri get() = ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId)
}

data class Palette(
    val bg: Int, val surface: Int, val surfaceUp: Int, val hairline: Int,
    val text: Int, val dim: Int, val faint: Int, val dark: Boolean
)

object Themes {
    val names = listOf(
        "Polos Logo", "Anime Sakura", "Neon Tokyo", "Teal Warung",
        "Senja Koplo", "Bambu Malam"
    )
    val subs = listOf(
        "Bawaan bersih", "Terang lembut", "Malam kota", "Klasik warung",
        "Hangat jingga senja", "Hijau hutan tenang"
    )
    // Karakter latar orisinal tiap tema (v1.5). Tema 0 sejak v2.1:
    // Polos Logo, logo jam digambar kode, tanpa gambar karakter.
    val charNames = listOf(
        "Logo jam TokiPlay", "Gadis Sakura", "Gadis Neon Tokyo",
        "Bang Warno", "Penyanyi Koplo", "Pendekar Bambu"
    )
    // Aksen khas tiap tema; pengguna bisa mengganti lewat 6 titik aksen.
    val signature = intArrayOf(
        0xFF2EE6C8.toInt(), 0xFFE5638C.toInt(), 0xFF35C4FF.toInt(),
        0xFFE8B54D.toInt(), 0xFFFF8A5C.toInt(), 0xFF7ED957.toInt()
    )
    val accents = intArrayOf(
        0xFF2EE6C8.toInt(), 0xFFE8B54D.toInt(), 0xFFF2A7C3.toInt(),
        0xFF6FA8FF.toInt(), 0xFF57D977.toInt(), 0xFFFF7A6B.toInt()
    )
    const val MUSTARD = 0xFFE8B54D.toInt()

    fun palette(theme: Int, dark: Boolean): Palette = when (theme) {
        1 -> if (dark) Palette(c("#241318"), c("#331C24"), c("#40242E"), c("#54303E"),
            c("#F7E9EC"), c("#D8B4BE"), c("#A9838F"), true)
        else Palette(c("#FFF3F2"), c("#FFFFFF"), c("#FFE7E4"), c("#F3D2CE"),
            c("#33202A"), c("#5F3D49"), c("#6E4B57"), false)
        2 -> if (dark) Palette(c("#0A0F24"), c("#121A38"), c("#1A2450"), c("#28336B"),
            c("#EDF2FF"), c("#A9B8E8"), c("#7284BC"), true)
        else Palette(c("#EEF3FF"), c("#FFFFFF"), c("#DCE8FF"), c("#C3D4F5"),
            c("#16204A"), c("#35467A"), c("#43558A"), false)
        3 -> if (dark) Palette(c("#0B1210"), c("#141E1B"), c("#1A2622"), c("#26352F"),
            c("#F2EDE3"), c("#A7B5AE"), c("#6E7F77"), true)
        else Palette(c("#F4EFE3"), c("#FFFDF6"), c("#EAE2CC"), c("#D8CBA8"),
            c("#26302A"), c("#435247"), c("#4E5F52"), false)
        // Senja Koplo: cokelat tua + krem hangat, suasana warung jam lima sore.
        4 -> if (dark) Palette(c("#221208"), c("#331B0E"), c("#422514"), c("#5C3620"),
            c("#FFF1DE"), c("#E3B98F"), c("#B98A63"), true)
        else Palette(c("#FFF0DC"), c("#FFF9EF"), c("#FFE3C2"), c("#F0CDA3"),
            c("#3A2110"), c("#5E3D20"), c("#6B4827"), false)
        // Bambu Malam: hijau hutan pekat + ivory, tenang buat dengar lama.
        5 -> if (dark) Palette(c("#0A1A10"), c("#12261A"), c("#1A3324"), c("#274A35"),
            c("#EFF7EA"), c("#A9C7AC"), c("#72917A"), true)
        else Palette(c("#EDF6E9"), c("#FFFFFF"), c("#DDEED6"), c("#C2DCB8"),
            c("#17301E"), c("#37543C"), c("#426348"), false)
        else -> if (dark) Palette(c("#07181B"), c("#0E2429"), c("#143139"), c("#1E4A52"),
            c("#F2EDE3"), c("#A8C4C6"), c("#6E9296"), true)
        else Palette(c("#EAF6F4"), c("#FFFFFF"), c("#D8EFEA"), c("#BFE0D9"),
            c("#12333A"), c("#33565E"), c("#3D646C"), false)
    }

    private fun c(hex: String) = Color.parseColor(hex)
}

/** Semua simpanan lokal: favorit, playlist, tema, equalizer. Tanpa akun, tanpa server. */
object Prefs {
    private fun sp(ctx: Context) = ctx.getSharedPreferences("tokiplay", Context.MODE_PRIVATE)

    fun theme(ctx: Context) = sp(ctx).getInt("theme", 0)
    fun setTheme(ctx: Context, v: Int) = sp(ctx).edit().putInt("theme", v).apply()
    fun accent(ctx: Context) = sp(ctx).getInt("accent", Themes.signature[0])
    fun setAccent(ctx: Context, v: Int) = sp(ctx).edit().putInt("accent", v).apply()
    /** 0 gelap, 1 terang, 2 otomatis. */
    fun mode(ctx: Context) = sp(ctx).getInt("mode", 0)
    fun setMode(ctx: Context, v: Int) = sp(ctx).edit().putInt("mode", v).apply()
    fun coverBg(ctx: Context) = sp(ctx).getBoolean("coverBg", true)
    fun setCoverBg(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("coverBg", v).apply()
    fun vizMode(ctx: Context) = sp(ctx).getInt("viz", 0)
    fun setVizMode(ctx: Context, v: Int) = sp(ctx).edit().putInt("viz", v).apply()

    fun favorites(ctx: Context): MutableSet<Long> =
        (sp(ctx).getStringSet("favs", emptySet()) ?: emptySet()).mapNotNull { it.toLongOrNull() }.toMutableSet()

    fun toggleFavorite(ctx: Context, id: Long): Boolean {
        val favs = favorites(ctx)
        val now = if (favs.contains(id)) { favs.remove(id); false } else { favs.add(id); true }
        sp(ctx).edit().putStringSet("favs", favs.map { it.toString() }.toSet()).apply()
        return now
    }

    // Playlist disimpan sebagai teks: nama \u0001 id,id,id per baris.
    fun playlists(ctx: Context): MutableList<Pair<String, MutableList<Long>>> {
        val raw = sp(ctx).getString("playlists", "") ?: ""
        if (raw.isEmpty()) return mutableListOf()
        return raw.split("\n").filter { it.isNotBlank() }.map { line ->
            val parts = line.split("\u0001")
            val ids = if (parts.size > 1) parts[1].split(",").mapNotNull { it.toLongOrNull() }.toMutableList()
            else mutableListOf()
            parts[0] to ids
        }.toMutableList()
    }

    fun savePlaylists(ctx: Context, list: List<Pair<String, List<Long>>>) {
        val raw = list.joinToString("\n") { (name, ids) ->
            name.replace("\n", " ").replace("\u0001", " ") + "\u0001" + ids.joinToString(",")
        }
        sp(ctx).edit().putString("playlists", raw).apply()
    }

    fun eqEnabled(ctx: Context) = sp(ctx).getBoolean("eqOn", true)
    fun setEqEnabled(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("eqOn", v).apply()
    /** 5 band, nilai -100..100. */
    fun eqBands(ctx: Context): IntArray {
        val raw = sp(ctx).getString("eqBands", null) ?: return intArrayOf(0, 0, 0, 0, 0)
        val vals = raw.split(",").mapNotNull { it.toIntOrNull() }
        return IntArray(5) { vals.getOrElse(it) { 0 }.coerceIn(-100, 100) }
    }
    fun setEqBands(ctx: Context, bands: IntArray) =
        sp(ctx).edit().putString("eqBands", bands.joinToString(",")).apply()
    fun bass(ctx: Context) = sp(ctx).getInt("bass", 30)
    fun setBass(ctx: Context, v: Int) = sp(ctx).edit().putInt("bass", v.coerceIn(0, 100)).apply()
    fun eqPreset(ctx: Context) = sp(ctx).getString("eqPreset", "Koplo") ?: "Koplo"
    fun setEqPreset(ctx: Context, v: String) = sp(ctx).edit().putString("eqPreset", v).apply()


    // ---- v1.2: library bersih ----
    fun excludedFolders(ctx: Context): MutableSet<String> =
        (sp(ctx).getStringSet("excludedFolders", emptySet()) ?: emptySet()).toMutableSet()
    fun setExcludedFolders(ctx: Context, v: Set<String>) =
        sp(ctx).edit().putStringSet("excludedFolders", v).apply()
    // ---- v2.2: mode folder disertakan (include-only) ----
    /** 0 = kecualikan folder terpilih (lama), 1 = hanya folder terpilih yang tampil. */
    fun folderMode(ctx: Context) = sp(ctx).getInt("folderMode", 0).coerceIn(0, 1)
    fun setFolderMode(ctx: Context, v: Int) =
        sp(ctx).edit().putInt("folderMode", v.coerceIn(0, 1)).apply()
    fun includedFolders(ctx: Context): MutableSet<String> =
        (sp(ctx).getStringSet("includedFolders", emptySet()) ?: emptySet()).toMutableSet()
    fun setIncludedFolders(ctx: Context, v: Set<String>) =
        sp(ctx).edit().putStringSet("includedFolders", v).apply()
    fun minDurSec(ctx: Context) = sp(ctx).getInt("minDurSec", 0)
    fun setMinDurSec(ctx: Context, v: Int) = sp(ctx).edit().putInt("minDurSec", v.coerceIn(0, 600)).apply()
    /** 0 judul, 1 artis, 2 album, 3 terbaru, 4 durasi panjang, 5 durasi pendek. */
    fun sortMode(ctx: Context) = sp(ctx).getInt("sortMode", 0)
    fun setSortMode(ctx: Context, v: Int) = sp(ctx).edit().putInt("sortMode", v.coerceIn(0, 5)).apply()
    fun gridMode(ctx: Context) = sp(ctx).getBoolean("gridMode", false)
    fun setGridMode(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("gridMode", v).apply()

    // ---- v1.2: kontinuitas ----
    fun headsetPause(ctx: Context) = sp(ctx).getBoolean("headsetPause", true)
    fun setHeadsetPause(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("headsetPause", v).apply()
    fun btResume(ctx: Context) = sp(ctx).getBoolean("btResume", false)
    fun setBtResume(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("btResume", v).apply()

    // ---- v2.0: gapless dual-player ----
    /** Transisi antar lagu tanpa jeda. Default mati: perilaku persis v1.9.3. */
    fun gapless(ctx: Context) = sp(ctx).getBoolean("gapless", false)
    fun setGapless(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("gapless", v).apply()

    // ---- v1.3: anti-autoplay, variasi tampilan, auto-detect rekaman ----
    /** Lanjut putar otomatis saat aplikasi dibuka lagi. Default mati. */
    fun autoResumePlay(ctx: Context) = sp(ctx).getBoolean("autoResumePlay", false)
    fun setAutoResumePlay(ctx: Context, v: Boolean) =
        sp(ctx).edit().putBoolean("autoResumePlay", v).apply()
    /** Sembunyikan rekaman & voice note otomatis. Default menyala. */
    fun hideRecordings(ctx: Context) = sp(ctx).getBoolean("hideRecordings", true)
    fun setHideRecordings(ctx: Context, v: Boolean) =
        sp(ctx).edit().putBoolean("hideRecordings", v).apply()
    /** Folder yang selalu ditampilkan walau terdeteksi rekaman (override manual). */
    fun keepFolders(ctx: Context): MutableSet<String> =
        (sp(ctx).getStringSet("keepFolders", emptySet()) ?: emptySet()).toMutableSet()
    fun setKeepFolders(ctx: Context, v: Set<String>) =
        sp(ctx).edit().putStringSet("keepFolders", v).apply()
    /** Layout Now Playing: 0 cincin jam, 1 panel manga, 2 visualizer dominan. */
    fun npLayout(ctx: Context) = sp(ctx).getInt("npLayout", 0)
    fun setNpLayout(ctx: Context, v: Int) = sp(ctx).edit().putInt("npLayout", v.coerceIn(0, 2)).apply()
    /** Bentuk cover: 0 membulat, 1 lingkaran, 2 persegi. */
    fun coverShape(ctx: Context) = sp(ctx).getInt("coverShape", 0)
    fun setCoverShape(ctx: Context, v: Int) =
        sp(ctx).edit().putInt("coverShape", v.coerceIn(0, 2)).apply()
    /** Kepadatan library: 0 ringkas, 1 nyaman, 2 lega. */
    fun density(ctx: Context) = sp(ctx).getInt("density", 1)
    /** Karakter latar tema di Library & Now Playing. Default menyala. */
    fun charBg(ctx: Context) = sp(ctx).getBoolean("charBg", true)
    fun setCharBg(ctx: Context, v: Boolean) = sp(ctx).edit().putBoolean("charBg", v).apply()
    /** Foto sendiri sebagai background tema custom (v1.8). File-nya di filesDir. */
    fun useCustomBg(ctx: Context) = sp(ctx).getBoolean("useCustomBg", false)
    fun setUseCustomBg(ctx: Context, v: Boolean) =
        sp(ctx).edit().putBoolean("useCustomBg", v).apply()
    /**
     * Cari lirik online (v1.8): opt-in eksplisit, default mati.
     * Saat mati aplikasi tidak membuat koneksi apa pun; saat menyala pun
     * pencarian hanya jalan bila pengguna mengetuk tombolnya.
     */
    fun onlineLyrics(ctx: Context) = sp(ctx).getBoolean("onlineLyrics", false)
    fun setOnlineLyrics(ctx: Context, v: Boolean) =
        sp(ctx).edit().putBoolean("onlineLyrics", v).apply()
    fun setDensity(ctx: Context, v: Int) = sp(ctx).edit().putInt("density", v.coerceIn(0, 2)).apply()

    data class Resume(val ids: List<Long>, val index: Int, val posMs: Long,
                      val shuffle: Boolean, val repeat: Int)
    fun saveResume(ctx: Context, ids: List<Long>, index: Int, posMs: Long,
                   shuffle: Boolean, repeat: Int) {
        sp(ctx).edit()
            .putString("resumeIds", ids.joinToString(","))
            .putInt("resumeIndex", index)
            .putLong("resumePos", posMs.coerceAtLeast(0))
            .putBoolean("resumeShuffle", shuffle)
            .putInt("resumeRepeat", repeat)
            .apply()
    }
    fun resume(ctx: Context): Resume? {
        val ids = (sp(ctx).getString("resumeIds", "") ?: "")
            .split(",").mapNotNull { it.toLongOrNull() }
        if (ids.isEmpty()) return null
        return Resume(ids, sp(ctx).getInt("resumeIndex", 0),
            sp(ctx).getLong("resumePos", 0L),
            sp(ctx).getBoolean("resumeShuffle", false),
            sp(ctx).getInt("resumeRepeat", 0))
    }

    // ---- v1.2: statistik dengar lokal (id,count,terakhir per baris) ----
    fun playStats(ctx: Context): MutableMap<Long, Pair<Int, Long>> {
        val raw = sp(ctx).getString("playStats", "") ?: ""
        val map = mutableMapOf<Long, Pair<Int, Long>>()
        raw.split("\n").forEach { line ->
            val f = line.split(",")
            if (f.size == 3) {
                val id = f[0].toLongOrNull(); val c = f[1].toIntOrNull(); val t = f[2].toLongOrNull()
                if (id != null && c != null && t != null) map[id] = c to t
            }
        }
        return map
    }
    fun savePlayStats(ctx: Context, map: Map<Long, Pair<Int, Long>>) {
        // Batasi 2000 entri terakhir supaya prefs tidak membengkak.
        val trimmed = map.entries.sortedByDescending { it.value.second }.take(2000)
        sp(ctx).edit().putString("playStats",
            trimmed.joinToString("\n") { "${it.key},${it.value.first},${it.value.second}" }).apply()
    }
    fun recordPlay(ctx: Context, id: Long) {
        val map = playStats(ctx)
        val old = map[id]
        map[id] = ((old?.first ?: 0) + 1) to System.currentTimeMillis()
        savePlayStats(ctx, map)
    }

    // ---- v1.2: bookmark posisi per lagu ----
    fun bookmarks(ctx: Context): MutableMap<Long, Long> {
        val raw = sp(ctx).getString("bookmarks", "") ?: ""
        val map = mutableMapOf<Long, Long>()
        raw.split("\n").forEach { line ->
            val f = line.split(",")
            if (f.size == 2) {
                val id = f[0].toLongOrNull(); val pos = f[1].toLongOrNull()
                if (id != null && pos != null) map[id] = pos
            }
        }
        return map
    }
    fun setBookmark(ctx: Context, id: Long, posMs: Long?) {
        val map = bookmarks(ctx)
        if (posMs == null) map.remove(id) else map[id] = posMs.coerceAtLeast(0)
        sp(ctx).edit().putString("bookmarks",
            map.entries.joinToString("\n") { "${it.key},${it.value}" }).apply()
    }

    // ---- v1.2: suara lanjutan ----
    /** Persen: 50..200, 100 = normal. */
    fun speedPct(ctx: Context) = sp(ctx).getInt("speedPct", 100)
    fun setSpeedPct(ctx: Context, v: Int) = sp(ctx).edit().putInt("speedPct", v.coerceIn(50, 200)).apply()
    fun pitchPct(ctx: Context) = sp(ctx).getInt("pitchPct", 100)
    fun setPitchPct(ctx: Context, v: Int) = sp(ctx).edit().putInt("pitchPct", v.coerceIn(50, 200)).apply()
    /** -100 kiri penuh .. 100 kanan penuh. */
    fun balance(ctx: Context) = sp(ctx).getInt("balance", 0)
    fun setBalance(ctx: Context, v: Int) = sp(ctx).edit().putInt("balance", v.coerceIn(-100, 100)).apply()
    fun virtualizer(ctx: Context) = sp(ctx).getInt("virtualizer", 0)
    fun setVirtualizer(ctx: Context, v: Int) = sp(ctx).edit().putInt("virtualizer", v.coerceIn(0, 100)).apply()
    /** 0 mati, 1 ruangan kecil, 2 sedang, 3 besar, 4 aula. */
    fun reverb(ctx: Context) = sp(ctx).getInt("reverb", 0)
    fun setReverb(ctx: Context, v: Int) = sp(ctx).edit().putInt("reverb", v.coerceIn(0, 4)).apply()

    fun setLastSong(ctx: Context, title: String, artist: String) =
        sp(ctx).edit().putString("lastTitle", title).putString("lastArtist", artist).apply()
    fun lastTitle(ctx: Context) = sp(ctx).getString("lastTitle", "TokiPlay") ?: "TokiPlay"
    fun lastArtist(ctx: Context) = sp(ctx).getString("lastArtist", "Ketuk untuk membuka") ?: ""
}

/**
 * Deteksi otomatis rekaman & voice note supaya tidak nyampur lagu.
 * Konservatif: lagu asli dengan metadata wajar tidak disembunyikan.
 * Yang ditandai hanya pola yang sangat khas rekaman: folder voice
 * note/rekaman yang dikenal, format opus/amr, nama file pola
 * PTT/AUD/REC/timestamp, audio sangat pendek, atau audio pendek
 * tanpa artis dan album sama sekali. Folder bisa di-override manual
 * lewat Prefs.keepFolders, dan saklarnya bisa dimatikan di Setelan.
 */
object SongDetector {
    private val recordingFolders = setOf(
        "whatsapp voice notes", "whatsapp audio", "voice notes", "voicenotes",
        "voice note", "recordings", "recording", "call recordings",
        "call recording", "callrecordings", "callrecord", "phone record",
        "phonerecord", "sound recorder", "soundrecorder", "sound_recorder",
        "voice recorder", "voicerecorder", "recorder", "rekaman",
        "rekaman panggilan", "rekaman suara", "ringtones", "ringtone",
        "notifications", "alarms", "ui sounds", "system sounds"
    )
    private val namePattern = Regex(
        """^(ptt|aud|vn|rec|voice|call|record|rekaman)[-_ ]?\d.*""",
        RegexOption.IGNORE_CASE
    )
    private val timestampPattern = Regex("""^\d{8}[-_]\d{6}.*""")
    private val waPattern = Regex(
        """^(whatsapp audio|audio whatsapp|ptt-\d{8}-wa\d+).*""",
        RegexOption.IGNORE_CASE
    )

    /** Alasan tersembunyi, atau null bila ini lagu wajar. */
    fun recordingReason(song: Song): String? {
        val path = song.path.lowercase()
        val fileName = path.substringAfterLast('/')
        val segments = song.folderPath.lowercase().split('/').filter { it.isNotEmpty() }
        if (segments.any { it in recordingFolders }) return "Folder rekaman/voice note"
        if (path.contains("whatsapp") && (path.contains("voice") || path.contains("audio"))) {
            return "Voice note WhatsApp"
        }
        // v1.7: opus/amr adalah format lagu sah. Hanya sembunyikan
        // bila tanpa metadata lagu sama sekali (ciri voice note);
        // folder/nama voice note tetap tertangkap aturan lain.
        val noMetaEarly = song.artist == "Artis tidak dikenal" &&
            song.album == "Album tidak dikenal"
        if ((fileName.endsWith(".opus") || fileName.endsWith(".amr")) && noMetaEarly) {
            return "Format voice note (${fileName.substringAfterLast('.')})"
        }
        val title = song.title.trim()
        if (waPattern.matches(title) || waPattern.matches(fileName)) return "Voice note WhatsApp"
        if (namePattern.matches(title) || namePattern.matches(fileName)) return "Nama file pola rekaman"
        if (timestampPattern.matches(title) || timestampPattern.matches(fileName)) {
            return "Nama file pola rekaman"
        }
        if (song.durationMs in 1..14_999) return "Audio sangat pendek (${song.durationMs / 1000} dtk)"
        val noMeta = song.artist == "Artis tidak dikenal" && song.album == "Album tidak dikenal"
        if (noMeta && song.durationMs in 1..89_999) {
            return "Pendek tanpa artis/album"
        }
        return null
    }
}

object Library {
    fun load(ctx: Context): List<Song> {
        val songs = mutableListOf<Song>()
        val proj = arrayOf(
            MediaStore.Audio.Media._ID, MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST, MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID, MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA, MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.MIME_TYPE, MediaStore.Audio.Media.SIZE
        )
        // v1.7 support any song format: jangan saring IS_MUSIC, karena
        // sebagian format (opus/ogg/midi/wav hasil unduhan) tidak ditandai
        // musik oleh MediaStore. Rekaman/ringtone tetap disaring
        // SongDetector di lapisan library, bukan di query.
        val sel = "${MediaStore.Audio.Media.DURATION} > 5000 OR ${MediaStore.Audio.Media.MIME_TYPE} LIKE '%midi%'"
        try {
            ctx.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, proj, sel, null,
                "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
            )?.use { cur ->
                val iId = cur.getColumnIndexOrThrow(proj[0])
                val iTitle = cur.getColumnIndexOrThrow(proj[1])
                val iArtist = cur.getColumnIndexOrThrow(proj[2])
                val iAlbum = cur.getColumnIndexOrThrow(proj[3])
                val iAlbumId = cur.getColumnIndexOrThrow(proj[4])
                val iDur = cur.getColumnIndexOrThrow(proj[5])
                val iData = cur.getColumnIndex(proj[6])
                val iAdded = cur.getColumnIndex(proj[7])
                val iMime = cur.getColumnIndex(proj[8])
                val iSize = cur.getColumnIndex(proj[9])
                while (cur.moveToNext()) {
                    val path = if (iData >= 0) cur.getString(iData) ?: "" else ""
                    val folderPath = path.substringBeforeLast('/', "")
                    val folder = folderPath.substringAfterLast('/')
                        .ifEmpty { "Penyimpanan" }
                    songs.add(
                        Song(
                            id = cur.getLong(iId),
                            title = cur.getString(iTitle)?.takeIf { it.isNotBlank() } ?: "Tanpa judul",
                            artist = cur.getString(iArtist)?.takeIf { it.isNotBlank() && it != "<unknown>" } ?: "Artis tidak dikenal",
                            album = cur.getString(iAlbum)?.takeIf { it.isNotBlank() } ?: "Album tidak dikenal",
                            albumId = cur.getLong(iAlbumId),
                            durationMs = cur.getLong(iDur),
                            path = path,
                            folder = folder,
                            folderPath = folderPath,
                            dateAdded = if (iAdded >= 0) cur.getLong(iAdded) else 0L,
                            mimeType = if (iMime >= 0) cur.getString(iMime) ?: "" else "",
                            sizeBytes = if (iSize >= 0) cur.getLong(iSize) else 0L
                        )
                    )
                }
            }
        } catch (e: Exception) {
            // Izin belum ada atau MediaStore kosong: library kosong, bukan crash.
        }
        return songs
    }
}

fun fmtTime(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}


/** Backup/restore lokal ke file pilihan pengguna. Tanpa server, tanpa akun. */
object Backup {
    private fun songRef(s: Song) = JSONObject()
        .put("id", s.id).put("path", s.path).put("title", s.title).put("artist", s.artist)

    fun exportJson(ctx: Context, songs: List<Song>): String {
        val byId = songs.associateBy { it.id }
        val root = JSONObject()
        root.put("app", "TokiPlay").put("backupVersion", 1)
            .put("exportedAt", System.currentTimeMillis())
        root.put("theme", Prefs.theme(ctx)).put("accent", Prefs.accent(ctx))
            .put("mode", Prefs.mode(ctx)).put("coverBg", Prefs.coverBg(ctx))
            .put("viz", Prefs.vizMode(ctx))
            .put("eqOn", Prefs.eqEnabled(ctx))
            .put("eqBands", JSONArray(Prefs.eqBands(ctx).toList()))
            .put("bass", Prefs.bass(ctx)).put("eqPreset", Prefs.eqPreset(ctx))
            .put("speedPct", Prefs.speedPct(ctx)).put("pitchPct", Prefs.pitchPct(ctx))
            .put("balance", Prefs.balance(ctx)).put("virtualizer", Prefs.virtualizer(ctx))
            .put("reverb", Prefs.reverb(ctx))
            .put("minDurSec", Prefs.minDurSec(ctx)).put("sortMode", Prefs.sortMode(ctx))
            .put("gridMode", Prefs.gridMode(ctx))
            .put("headsetPause", Prefs.headsetPause(ctx)).put("btResume", Prefs.btResume(ctx))
            .put("autoResumePlay", Prefs.autoResumePlay(ctx))
            .put("hideRecordings", Prefs.hideRecordings(ctx))
            .put("npLayout", Prefs.npLayout(ctx)).put("coverShape", Prefs.coverShape(ctx))
            .put("density", Prefs.density(ctx))
            .put("charBg", Prefs.charBg(ctx))
            .put("onlineLyrics", Prefs.onlineLyrics(ctx))
            .put("gapless", Prefs.gapless(ctx))
            .put("keepFolders", JSONArray(Prefs.keepFolders(ctx).toList()))
            .put("excludedFolders", JSONArray(Prefs.excludedFolders(ctx).toList()))
            .put("folderMode", Prefs.folderMode(ctx))
            .put("includedFolders", JSONArray(Prefs.includedFolders(ctx).toList()))
        root.put("favorites", JSONArray().apply {
            Prefs.favorites(ctx).forEach { id -> byId[id]?.let { put(songRef(it)) } }
        })
        root.put("playlists", JSONArray().apply {
            Prefs.playlists(ctx).forEach { (name, ids) ->
                put(JSONObject().put("name", name).put("songs", JSONArray().apply {
                    ids.forEach { id -> byId[id]?.let { put(songRef(it)) } }
                }))
            }
        })
        root.put("bookmarks", JSONArray().apply {
            Prefs.bookmarks(ctx).forEach { (id, pos) ->
                byId[id]?.let { put(songRef(it).put("posMs", pos)) }
            }
        })
        root.put("playStats", JSONArray().apply {
            Prefs.playStats(ctx).forEach { (id, v) ->
                byId[id]?.let { put(songRef(it).put("count", v.first).put("last", v.second)) }
            }
        })
        return root.toString(2)
    }

    /** Kembalikan ringkasan; lagu dicocokkan lewat path dulu, lalu id. */
    fun importJson(ctx: Context, text: String, songs: List<Song>): String {
        val root = JSONObject(text)
        require(root.optString("app") == "TokiPlay") { "Bukan backup TokiPlay" }
        val byPath = songs.filter { it.path.isNotEmpty() }.associateBy { it.path }
        val byId = songs.associateBy { it.id }
        fun resolve(o: JSONObject): Song? =
            byPath[o.optString("path")] ?: byId[o.optLong("id", -1L)]

        if (root.has("theme")) Prefs.setTheme(ctx, root.optInt("theme", 0).coerceIn(0, 5))
        if (root.has("accent")) Prefs.setAccent(ctx, root.optInt("accent", Themes.signature[0]))
        if (root.has("mode")) Prefs.setMode(ctx, root.optInt("mode", 0).coerceIn(0, 2))
        if (root.has("coverBg")) Prefs.setCoverBg(ctx, root.optBoolean("coverBg", true))
        if (root.has("viz")) Prefs.setVizMode(ctx, root.optInt("viz", 0).coerceIn(0, 2))
        if (root.has("eqOn")) Prefs.setEqEnabled(ctx, root.optBoolean("eqOn", true))
        root.optJSONArray("eqBands")?.let { arr ->
            Prefs.setEqBands(ctx, IntArray(5) { arr.optInt(it, 0) })
        }
        if (root.has("bass")) Prefs.setBass(ctx, root.optInt("bass", 30))
        if (root.has("eqPreset")) Prefs.setEqPreset(ctx, root.optString("eqPreset", "Koplo"))
        if (root.has("speedPct")) Prefs.setSpeedPct(ctx, root.optInt("speedPct", 100))
        if (root.has("pitchPct")) Prefs.setPitchPct(ctx, root.optInt("pitchPct", 100))
        if (root.has("balance")) Prefs.setBalance(ctx, root.optInt("balance", 0))
        if (root.has("virtualizer")) Prefs.setVirtualizer(ctx, root.optInt("virtualizer", 0))
        if (root.has("reverb")) Prefs.setReverb(ctx, root.optInt("reverb", 0))
        if (root.has("minDurSec")) Prefs.setMinDurSec(ctx, root.optInt("minDurSec", 0))
        if (root.has("sortMode")) Prefs.setSortMode(ctx, root.optInt("sortMode", 0))
        if (root.has("gridMode")) Prefs.setGridMode(ctx, root.optBoolean("gridMode", false))
        if (root.has("headsetPause")) Prefs.setHeadsetPause(ctx, root.optBoolean("headsetPause", true))
        if (root.has("btResume")) Prefs.setBtResume(ctx, root.optBoolean("btResume", false))
        if (root.has("autoResumePlay")) Prefs.setAutoResumePlay(ctx, root.optBoolean("autoResumePlay", false))
        if (root.has("hideRecordings")) Prefs.setHideRecordings(ctx, root.optBoolean("hideRecordings", true))
        if (root.has("npLayout")) Prefs.setNpLayout(ctx, root.optInt("npLayout", 0))
        if (root.has("coverShape")) Prefs.setCoverShape(ctx, root.optInt("coverShape", 0))
        if (root.has("density")) Prefs.setDensity(ctx, root.optInt("density", 1))
        if (root.has("charBg")) Prefs.setCharBg(ctx, root.optBoolean("charBg", true))
        if (root.has("onlineLyrics")) Prefs.setOnlineLyrics(ctx, root.optBoolean("onlineLyrics", false))
        if (root.has("gapless")) Prefs.setGapless(ctx, root.optBoolean("gapless", false))
        // Backup lama mungkin membawa "lang" (deteksi bahasa v1.7):
        // fitur itu dihapus di v1.8, kuncinya diabaikan saja.
        root.optJSONArray("keepFolders")?.let { arr ->
            Prefs.setKeepFolders(ctx,
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { v -> v.isNotEmpty() } }.toSet())
        }
        root.optJSONArray("excludedFolders")?.let { arr ->
            Prefs.setExcludedFolders(ctx,
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { v -> v.isNotEmpty() } }.toSet())
        }
        if (root.has("folderMode")) Prefs.setFolderMode(ctx, root.optInt("folderMode", 0))
        root.optJSONArray("includedFolders")?.let { arr ->
            Prefs.setIncludedFolders(ctx,
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { v -> v.isNotEmpty() } }.toSet())
        }
        var favCount = 0
        root.optJSONArray("favorites")?.let { arr ->
            val favs = mutableSetOf<Long>()
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { o ->
                resolve(o)?.let { favs.add(it.id) }
            }
            favCount = favs.size
            // Tulis lewat toggle tidak efisien; pakai prefs langsung via save helper di bawah.
            ctx.getSharedPreferences("tokiplay", Context.MODE_PRIVATE).edit()
                .putStringSet("favs", favs.map { it.toString() }.toSet()).apply()
        }
        var plCount = 0; var plSongs = 0
        root.optJSONArray("playlists")?.let { arr ->
            val lists = mutableListOf<Pair<String, MutableList<Long>>>()
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { o ->
                val ids = mutableListOf<Long>()
                o.optJSONArray("songs")?.let { sa ->
                    for (j in 0 until sa.length()) sa.optJSONObject(j)?.let { so ->
                        resolve(so)?.let { if (!ids.contains(it.id)) ids.add(it.id) }
                    }
                }
                lists.add(o.optString("name", "Playlist") to ids)
                plSongs += ids.size
            }
            plCount = lists.size
            Prefs.savePlaylists(ctx, lists)
        }
        root.optJSONArray("bookmarks")?.let { arr ->
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { o ->
                resolve(o)?.let { Prefs.setBookmark(ctx, it.id, o.optLong("posMs", 0L)) }
            }
        }
        root.optJSONArray("playStats")?.let { arr ->
            val map = Prefs.playStats(ctx)
            for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { o ->
                resolve(o)?.let {
                    map[it.id] = o.optInt("count", 1).coerceAtLeast(1) to o.optLong("last", 0L)
                }
            }
            Prefs.savePlayStats(ctx, map)
        }
        return "Restore beres: $favCount favorit, $plCount playlist ($plSongs lagu), tema & EQ ikut pulih."
    }

    fun exportM3u(songs: List<Song>): String {
        val sb = StringBuilder("#EXTM3U\n")
        songs.forEach { s ->
            sb.append("#EXTINF:").append(s.durationMs / 1000).append(",")
                .append(s.artist).append(" - ").append(s.title).append("\n")
            sb.append(s.path.ifEmpty { s.title }).append("\n")
        }
        return sb.toString()
    }

    fun importM3u(text: String, songs: List<Song>): List<Song> {
        val byPath = songs.filter { it.path.isNotEmpty() }.associateBy { it.path }
        val byName = songs.groupBy { it.path.substringAfterLast('/').lowercase() }
        val out = mutableListOf<Song>()
        text.lines().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEach
            val found = byPath[line]
                ?: byName[line.substringAfterLast('/').lowercase()]?.firstOrNull()
                ?: byName[line.substringAfterLast('\\').lowercase()]?.firstOrNull()
            if (found != null && !out.contains(found)) out.add(found)
        }
        return out
    }
}
