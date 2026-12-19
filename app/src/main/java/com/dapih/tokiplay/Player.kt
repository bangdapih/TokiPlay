package com.dapih.tokiplay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.IntentFilter
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.PlaybackParams
import android.media.MediaMetadata
import android.media.MediaPlayer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.widget.RemoteViews
import android.widget.Toast
import kotlin.random.Random

/**
 * Mesin putar satu-satunya. Activity, notifikasi, dan widget semua
 * berbicara ke sini supaya statusnya tidak pernah beda-beda.
 */
object Engine {
    private var appCtx: Context? = null
    private var player: MediaPlayer? = null
    /**
     * Gapless v2.0 (saklar default mati): player lagu berikutnya yang
     * disiapkan diam-diam lalu dipasang lewat setNextMediaPlayer.
     * Framework yang men-start-nya di akhir lagu sekarang; aplikasi
     * TIDAK PERNAH start() player ini sendiri (dokumentasi resmi).
     * Saat saklar mati semua field ini selalu null/-1 dan jalur
     * putaran persis v1.9.3.
     */
    private var nextPlayer: MediaPlayer? = null
    /** Indeks antrean yang disiapkan di nextPlayer; -1 = tidak ada. */
    private var nextIndex = -1
    /** Indeks lagu sekarang saat nextPlayer disiapkan (penjaga basi). */
    private var nextForIndex = -1
    private var nextReady = false
    private var nextArmed = false
    /**
     * Lagu berikutnya yang gagal disiapkan gapless (codec rusak):
     * dilewati sekali di transisi otomatis dengan pesan jelas,
     * bukan toast dini saat lagu sekarang masih jalan.
     */
    private var brokenNextIndex = -1
    private var brokenForIndex = -1
    private var brokenNextSong: Song? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizerFx: Virtualizer? = null
    private var reverbFx: PresetReverb? = null
    private var receiversRegistered = false
    private var pausedByNoisy = false
    private var pendingSeekMs = 0L
    private var countedThisStart = false
    private var duckFactor = 1f
    private var fadeFactor = 1f
    var abA: Long = -1L
        private set
    var abB: Long = -1L
        private set
    /** Sisa lagu sebelum tidur; -1 = mati. */
    var sleepSongsLeft: Int = -1
        private set
    private var focusRequest: AudioFocusRequest? = null
    private var focusHeld = false
    private var resumeAfterFocusGain = false
    /**
     * Kecepatan/pitch menunggu lagu benar-benar bunyi. Bug v1.2:
     * setPlaybackParams dipanggil saat player Prepared/Paused bisa
     * menghidupkan putaran di sebagian perangkat, jadi restore yang
     * dijanjikan pause malah autoplay saat aplikasi dibuka lagi.
     */
    private var pendingSpeedPitch = false
    /** Waktu restore cold start terakhir; 0 = bukan hasil restore. */
    private var coldRestoredAtMs = 0L
    private var userPlayedSinceRestore = false
    /** Lagu sedang prepareAsync; start() di fase ini melempar IllegalState. */
    var preparing = false
        private set
    /** Niat pengguna: true = lagu harus bunyi begitu siap/fokus dapat. */
    var playWhenReady = false
        private set
    private val handler = Handler(Looper.getMainLooper())
    private var errorStreak = 0

    var queue: List<Song> = emptyList()
        private set
    var index: Int = -1
        private set
    var shuffle = false
    /** 0 mati, 1 semua, 2 satu lagu. */
    var repeat = 0
    var sleepAtMs: Long = 0L
        private set

    private val listeners = mutableSetOf<() -> Unit>()
    fun addListener(l: () -> Unit) { listeners.add(l) }
    fun removeListener(l: () -> Unit) { listeners.remove(l) }
    private fun emit() { listeners.toList().forEach { runCatching { it() } } }

    val current: Song? get() = queue.getOrNull(index)
    /** Gapless benar-benar terpasang: player berikutnya siap + terpasang. */
    val gaplessArmed: Boolean get() = nextArmed && nextReady && nextPlayer != null
    val isPlaying: Boolean get() = try { player?.isPlaying == true } catch (e: Exception) { false }
    /** Ikon pause tampil bila bunyi, atau sedang menyiapkan lagu yang memang mau diputar. */
    val showsPauseIcon: Boolean get() = isPlaying || (preparing && playWhenReady)
    val positionMs: Long get() = try { (player?.currentPosition ?: 0).toLong() } catch (e: Exception) { 0L }
    val durationMs: Long get() = current?.durationMs ?: try { (player?.duration ?: 0).toLong() } catch (e: Exception) { 0L }

    fun init(ctx: Context) {
        appCtx = ctx.applicationContext
        if (receiversRegistered) return
        receiversRegistered = true
        val app = ctx.applicationContext
        // Headset kabel dicabut: Android menyiarkan BECOMING_NOISY.
        // Pause supaya lagu tidak tiba-tiba bunyi dari speaker.
        runCatching {
            app.registerReceiver(object : BroadcastReceiver() {
                override fun onReceive(c: Context?, i: Intent?) {
                    if (Prefs.headsetPause(app) && isPlaying) {
                        pausedByNoisy = true
                        pause()
                        pausedByNoisy = true // pause() tidak menghapus flag ini
                    }
                }
            }, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
        }
        // Bluetooth tersambung: lanjut hanya bila tadi pause karena noisy
        // dan pengguna mengaktifkan opsinya. Tanpa izin Bluetooth tambahan.
        runCatching {
            val am = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.registerAudioDeviceCallback(object : AudioDeviceCallback() {
                override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) {
                    val bt = added.any {
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                            it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                            it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
                    }
                    if (bt && Prefs.btResume(app) && pausedByNoisy && current != null) {
                        pausedByNoisy = false
                        play()
                    }
                }
            }, handler)
        }
        handler.post(periodic)
    }

    private var periodicTicks = 0
    private val periodic = object : Runnable {
        override fun run() {
            periodicTicks++
            // A-B repeat dicek rapat; simpan resume tiap ~5 detik saat jalan.
            if (abA >= 0 && abB > abA && isPlaying && positionMs >= abB) {
                runCatching { player?.seekTo(abA.toInt()) }
            }
            if (periodicTicks % 10 == 0 && (isPlaying || preparing)) persist()
            // Watchdog gapless v2.0.1 (laporan Dapih: "gapless gak
            // jalan"): pemasangan hanya dipicu di titik-titik tertentu
            // (onPrepared, play, promosi, saklar), dan ada jalur yang
            // melewatkannya, mis. promosi dari onCompletion sebelum
            // player baru terdengar bunyi (isPlaying masih false saat
            // armGapless dipanggil) atau resume dari jalur yang tidak
            // memanggil arm. Sekali terlewat, tidak ada yang memasang
            // ulang sampai lagu berganti, jadi transisi berjeda lagi.
            // Watchdog ini memasang ulang tiap 500 ms selama lagu
            // bunyi; armGapless sendiri no-op murah bila sudah
            // terpasang, tidak ada lagu berikutnya, atau lagu
            // berikutnya terbukti rusak (penjaga brokenNext).
            val ctx = appCtx
            if (ctx != null && Prefs.gapless(ctx) && isPlaying && playWhenReady && !preparing) {
                armGapless()
            }
            handler.postDelayed(this, 500)
        }
    }

    /** Simpan antrean/posisi supaya pulih setelah aplikasi ditutup/dibunuh. */
    fun persist() {
        val ctx = appCtx ?: return
        if (queue.isEmpty()) return
        val pos = if (preparing) pendingSeekMs else positionMs
        Prefs.saveResume(ctx, queue.map { it.id }, index, pos, shuffle, repeat)
    }

    /**
     * Pulihkan antrean terakhir setelah cold start. Default pause,
     * TIDAK autoplay; hanya bunyi bila pengguna menyalakan opsi
     * "Lanjut putar otomatis saat dibuka" di Setelan. Beda dengan
     * service yang masih hidup: di jalur itu queue tidak kosong,
     * restore tidak jalan, dan putaran background memang berlanjut.
     * Lagu yang sudah dihapus dilewati; posisi hanya dipakai bila
     * lagu saat itu masih ada.
     */
    fun restoreQueue(ctx: Context, songs: List<Song>): Boolean {
        init(ctx)
        if (queue.isNotEmpty() || songs.isEmpty()) return false
        val saved = Prefs.resume(ctx) ?: return false
        val byId = songs.associateBy { it.id }
        val mapped = saved.ids.mapNotNull { byId[it] }
        if (mapped.isEmpty()) return false
        val savedCurrentId = saved.ids.getOrNull(saved.index)
        val newIndex = mapped.indexOfFirst { it.id == savedCurrentId }
        queue = mapped
        index = if (newIndex >= 0) newIndex else saved.index.coerceIn(0, mapped.lastIndex)
        shuffle = saved.shuffle
        repeat = saved.repeat.coerceIn(0, 2)
        errorStreak = 0
        // Sisa niat dari sesi lama tidak boleh menghidupkan restore ini.
        resumeAfterFocusGain = false
        pausedByNoisy = false
        coldRestoredAtMs = System.currentTimeMillis()
        userPlayedSinceRestore = false
        startCurrent(startPaused = !Prefs.autoResumePlay(ctx),
            seekMs = if (newIndex >= 0) saved.posMs else 0L)
        return true
    }

    /**
     * Play dari MediaSession (headset/sistem). Tepat setelah restore
     * cold start, sebagian sistem mengirim onPlay sendiri; abaikan
     * selama 3 detik pertama bila autoplay mati dan pengguna belum
     * menekan play sendiri. Tombol notifikasi/widget tidak lewat
     * sini, itu ketukan eksplisit pengguna.
     */
    fun playFromSession() {
        val ctx = appCtx ?: return
        val justRestored = coldRestoredAtMs > 0 &&
            System.currentTimeMillis() - coldRestoredAtMs < 3000 &&
            !userPlayedSinceRestore && !Prefs.autoResumePlay(ctx)
        if (justRestored) return
        play()
    }

    private fun maybeRecordStart() {
        if (countedThisStart) return
        val ctx = appCtx ?: return
        val song = current ?: return
        if (!isPlaying) return
        countedThisStart = true
        Prefs.recordPlay(ctx, song.id)
    }

    fun applyVolume() {
        val ctx = appCtx ?: return
        val bal = Prefs.balance(ctx)
        val left = if (bal > 0) 1f - bal / 100f else 1f
        val right = if (bal < 0) 1f + bal / 100f else 1f
        val base = duckFactor * fadeFactor
        runCatching { player?.setVolume(base * left, base * right) }
        // Volume/balance/duck/fade sleep timer ikut ke player gapless
        // yang sedang disiapkan, supaya transisi tidak melonjak.
        runCatching { nextPlayer?.setVolume(base * left, base * right) }
    }

    fun applySpeedPitch() {
        val ctx = appCtx ?: return
        val mp = player ?: return
        // JANGAN setPlaybackParams saat Prepared/Paused: di sebagian
        // perangkat itu menghidupkan putaran sendiri (autoplay restore
        // v1.2). Simpan sebagai pending, terapkan begitu lagu bunyi.
        if (preparing || !isPlaying) {
            pendingSpeedPitch = true
            return
        }
        pendingSpeedPitch = false
        val speed = Prefs.speedPct(ctx) / 100f
        val pitch = Prefs.pitchPct(ctx) / 100f
        try {
            mp.playbackParams = PlaybackParams().setSpeed(speed).setPitch(pitch)
        } catch (e: Exception) {
            // Sebagian perangkat menolak pitch terpisah: coba kecepatan saja.
            runCatching { mp.playbackParams = PlaybackParams().setSpeed(speed) }
        }
        emit()
    }

    /** Terapkan speed/pitch pending sesudah start() berhasil. */
    private fun applyPendingSpeedPitch() {
        if (pendingSpeedPitch && isPlaying) applySpeedPitch()
    }

    fun setAbA() { abA = positionMs; if (abB in 0..abA) abB = -1; emit() }
    fun setAbB() {
        if (positionMs > abA) {
            abB = positionMs
            // A-B aktif: lagu berputar di potongan, gapless dibatalkan.
            clearNextPlayer()
        }
        emit()
    }
    fun clearAb() { abA = -1; abB = -1; refreshGapless(); emit() }

    fun playQueue(ctx: Context, songs: List<Song>, startIndex: Int) {
        init(ctx)
        if (songs.isEmpty()) return
        queue = songs
        index = startIndex.coerceIn(0, songs.lastIndex)
        errorStreak = 0
        startCurrent()
    }

    fun playNextInQueue(song: Song) {
        if (queue.isEmpty()) { queue = listOf(song); index = 0; startCurrent(); return }
        val list = queue.toMutableList()
        list.add((index + 1).coerceAtMost(list.size), song)
        queue = list
        // Lagu berikutnya berubah: rencana gapless lama tidak berlaku.
        refreshGapless(force = true)
        persist(); emit()
    }

    fun addToQueue(song: Song) {
        if (queue.isEmpty()) { queue = listOf(song); index = 0; startCurrent(); return }
        queue = queue + song
        // Antrean bertambah: bila tadi lagu terakhir, sekarang bisa gapless.
        refreshGapless()
        persist(); emit()
    }

    fun jumpTo(i: Int) {
        if (i !in queue.indices) return
        index = i; errorStreak = 0; startCurrent()
    }

    private fun startCurrent(startPaused: Boolean = false, seekMs: Long = 0L) {
        val ctx = appCtx ?: return
        val song = current ?: return
        releasePlayer()
        val mp = MediaPlayer()
        player = mp
        preparing = true
        playWhenReady = !startPaused
        if (!startPaused) userPlayedSinceRestore = true
        pendingSeekMs = seekMs.coerceIn(0, (song.durationMs - 1000).coerceAtLeast(0))
        countedThisStart = false
        abA = -1; abB = -1
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.setWakeMode(ctx, PowerManager.PARTIAL_WAKE_LOCK)
            mp.setDataSource(ctx, song.uri)
            mp.setOnPreparedListener {
                // Player lama yang sudah diganti tidak boleh ikut campur.
                if (player !== it) return@setOnPreparedListener
                preparing = false
                errorStreak = 0
                if (pendingSeekMs > 0) {
                    runCatching { it.seekTo(pendingSeekMs.toInt()) }
                    pendingSeekMs = 0
                }
                applyVolume()
                if (playWhenReady && requestFocus(ctx)) {
                    runCatching { it.start() }
                    maybeRecordStart()
                    // Gapless hanya disiapkan sesudah lagu benar-benar
                    // bunyi: restore pause tidak menyiapkan apa pun.
                    armGapless()
                }
                // Speed/pitch hanya sesudah start; saat pause ia pending.
                pendingSpeedPitch = true
                applyPendingSpeedPitch()
                // Efek sesudah start, dan kegagalan EQ tidak boleh menggagalkan lagu.
                runCatching { attachEffects(ctx, it.audioSessionId) }
                emit(); updateExternal(ctx)
            }
            mp.setOnCompletionListener { onPlayerCompletion(it) }
            mp.setOnErrorListener { p, _, _ -> onPlayerError(p); true }
            Prefs.setLastSong(ctx, song.title, song.artist)
            persist()
            mp.prepareAsync()
            emit(); updateExternal(ctx)
        } catch (e: Exception) {
            preparing = false
            Toast.makeText(ctx, unsupportedMsg(ctx, song), Toast.LENGTH_LONG).show()
            errorStreak++
            if (playWhenReady && errorStreak <= queue.size.coerceAtLeast(1)) {
                handler.post { next(auto = true) }
            }
            emit()
        }
    }

    /** Pesan jujur bila codec format ini tidak ada di HP: bukan crash. */
    private fun unsupportedMsg(ctx: Context, song: Song): String =
        "HP ini tidak bisa memutar format ${song.formatLabel}: ${song.title}"

    private fun releasePlayer() {
        preparing = false
        clearNextPlayer(clearOnCurrent = false)
        brokenNextIndex = -1; brokenForIndex = -1; brokenNextSong = null
        runCatching { equalizer?.release() }; equalizer = null
        runCatching { bassBoost?.release() }; bassBoost = null
        runCatching { virtualizerFx?.release() }; virtualizerFx = null
        runCatching { reverbFx?.release() }; reverbFx = null
        runCatching { player?.reset() }
        runCatching { player?.release() }
        player = null
    }


    // ---- Gapless v2.0: dual-player setNextMediaPlayer ----

    /** Lepas player berikutnya; batalkan pemasangan di player sekarang. */
    private fun clearNextPlayer(clearOnCurrent: Boolean = true) {
        if (clearOnCurrent) runCatching { player?.setNextMediaPlayer(null) }
        runCatching { nextPlayer?.reset() }
        runCatching { nextPlayer?.release() }
        nextPlayer = null
        nextIndex = -1; nextForIndex = -1
        nextReady = false; nextArmed = false
    }

    /**
     * Indeks lagu berikutnya untuk gapless, atau -1 bila tidak boleh:
     * saklar mati, repeat satu lagu (looping tidak didukung
     * setNextMediaPlayer), sleep timer berhenti di akhir lagu ini,
     * A-B aktif, atau antrean habis tanpa repeat semua. Shuffle
     * direncanakan acak dari sekarang supaya bisa disiapkan.
     */
    private fun gaplessPlannedIndex(): Int {
        val ctx = appCtx ?: return -1
        if (!Prefs.gapless(ctx)) return -1
        if (queue.isEmpty() || index !in queue.indices) return -1
        if (repeat == 2) return -1
        if (sleepSongsLeft == 1) return -1
        if (abA >= 0 && abB > abA) return -1
        return when {
            shuffle && queue.size > 1 -> {
                var r = Random.nextInt(queue.size)
                if (r == index) r = (r + 1) % queue.size
                r
            }
            index + 1 < queue.size -> index + 1
            repeat == 1 -> 0
            else -> -1
        }
    }

    /** Syarat gapless masih berlaku untuk rencana yang sudah disiapkan. */
    private fun gaplessStillValid(): Boolean {
        val ctx = appCtx ?: return false
        return Prefs.gapless(ctx) && repeat != 2 && sleepSongsLeft != 1 &&
            !(abA >= 0 && abB > abA) && nextForIndex == index &&
            nextIndex in queue.indices
    }

    /**
     * Siapkan lagu berikutnya diam-diam. Hanya saat lagu sekarang
     * benar-benar bunyi dan niatnya play: restore pause dan pause
     * pengguna tidak menyiapkan apa pun, jadi tidak ada autoplay
     * dari jalur ini. Player berikutnya tidak pernah di-start()
     * aplikasi; framework yang men-start-nya di akhir lagu.
     */
    private fun armGapless() {
        val ctx = appCtx ?: return
        val cur = player ?: return
        if (preparing || !playWhenReady || !isPlaying) return
        if (nextPlayer != null && nextForIndex == index) {
            if (nextReady && !nextArmed && gaplessStillValid()) {
                runCatching { cur.setNextMediaPlayer(nextPlayer) }
                nextArmed = true
                emit()
            }
            return
        }
        val planned = gaplessPlannedIndex()
        if (planned < 0) return
        // Lagu berikutnya sudah terbukti rusak untuk lagu sekarang:
        // jangan coba siapkan lagi (watchdog akan memanggil terus).
        // Ia dilewati sekali di transisi otomatis (next(auto=true)).
        if (brokenForIndex == index && brokenNextIndex == planned) return
        clearNextPlayer()
        val song = queue.getOrNull(planned) ?: return
        val mp = MediaPlayer()
        nextPlayer = mp
        nextIndex = planned
        nextForIndex = index
        nextReady = false
        nextArmed = false
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            mp.setWakeMode(ctx, PowerManager.PARTIAL_WAKE_LOCK)
            mp.setDataSource(ctx, song.uri)
            mp.setOnPreparedListener { p ->
                if (nextPlayer !== p) return@setOnPreparedListener
                nextReady = true
                applyVolume()
                // Keadaan bisa berubah selama prepare (saklar dimatikan,
                // sleep 1 lagu, A-B dipasang, lagu diganti): pasang hanya
                // bila rencana masih sah, selain itu buang diam-diam.
                if (player != null && gaplessStillValid()) {
                    runCatching { player?.setNextMediaPlayer(p) }
                    nextArmed = true
                    emit()
                } else {
                    clearNextPlayer()
                }
            }
            mp.setOnInfoListener { p, what, _ ->
                if (what == MediaPlayer.MEDIA_INFO_STARTED_AS_NEXT &&
                    nextPlayer === p) {
                    promoteGapless(p)
                }
                true
            }
            mp.setOnCompletionListener { onPlayerCompletion(it) }
            mp.setOnErrorListener { p, _, _ -> onPlayerError(p); true }
            mp.prepareAsync()
        } catch (e: Exception) {
            // Lagu berikutnya rusak sejak awal: catat untuk dilewati
            // sekali di transisi, lagu sekarang tidak diganggu.
            brokenNextIndex = planned
            brokenForIndex = index
            brokenNextSong = song
            clearNextPlayer()
        }
    }

    /**
     * Saklar gapless, shuffle, repeat, atau antrean berubah:
     * rencana lama dibuang (force) atau dipasang ulang sesuai
     * keadaan sekarang. Saklar mati = player berikutnya dilepas.
     */
    fun refreshGapless(force: Boolean = false) {
        val ctx = appCtx ?: return
        if (force) {
            clearNextPlayer()
            brokenNextIndex = -1; brokenForIndex = -1; brokenNextSong = null
        }
        if (!Prefs.gapless(ctx)) {
            clearNextPlayer()
            return
        }
        if (nextPlayer != null && !gaplessStillValid()) clearNextPlayer()
        armGapless()
    }

    /**
     * Transisi gapless terjadi: player berikutnya sudah di-start
     * framework. Promosikan jadi player utama, lepas yang lama,
     * pindahkan efek ke sesi audio barunya, lalu siapkan lagu
     * sesudahnya supaya rantai gapless berlanjut. Dipanggil dari
     * MEDIA_INFO_STARTED_AS_NEXT atau onCompletion player lama,
     * mana yang duluan; penjaga identitas mencegah promosi ganda.
     */
    private fun promoteGapless(p: MediaPlayer) {
        val ctx = appCtx ?: return
        if (nextPlayer !== p) return
        val old = player
        val newIndex = nextIndex
        nextPlayer = null
        nextIndex = -1; nextForIndex = -1
        nextReady = false; nextArmed = false
        player = p
        index = newIndex
        preparing = false
        playWhenReady = true
        countedThisStart = false
        abA = -1; abB = -1
        errorStreak = 0
        pendingSeekMs = 0
        // Sleep timer per lagu: satu lagu selesai di transisi ini.
        // Saat dipasang sisa tidak mungkin 1 (itu dilarang arm),
        // jadi pengurangan ini tidak pernah menghentikan di sini.
        if (sleepSongsLeft > 0) sleepSongsLeft--
        if (old !== p) {
            runCatching { old?.reset() }
            runCatching { old?.release() }
        }
        current?.let { Prefs.setLastSong(ctx, it.title, it.artist) }
        applyVolume()
        // Speed/pitch baru dipasang sesudah lagu bunyi (bug autoplay
        // v1.3): player gapless tidak disentuh playbackParams saat
        // masih disiapkan. Bila promosi datang dari onCompletion
        // sebelum bunyi terdengar, coba lagi sebentar kemudian.
        pendingSpeedPitch = true
        applyPendingSpeedPitch()
        handler.postDelayed({
            if (player === p) { applyPendingSpeedPitch(); maybeRecordStart() }
        }, 350)
        // EQ/bass/virtualizer/reverb pindah ke sesi audio lagu baru.
        runCatching { attachEffects(ctx, p.audioSessionId) }
        maybeRecordStart()
        persist(); emit(); updateExternal(ctx)
        armGapless()
    }

    /** Completion player mana pun; identitas menentukan jalurnya. */
    private fun onPlayerCompletion(mp: MediaPlayer) {
        val ctx = appCtx ?: return
        if (player !== mp) return
        // Gapless terpasang: framework sudah/akan men-start player
        // berikutnya, promosikan. Sleep/repeat/A-B sudah dijaga
        // sejak arm dan dibatalkan bila berubah di tengah lagu.
        val np = nextPlayer
        if (nextArmed && nextReady && np != null) {
            promoteGapless(np)
            return
        }
        if (sleepSongsLeft > 0) {
            sleepSongsLeft--
            if (sleepSongsLeft == 0) {
                sleepSongsLeft = -1
                playWhenReady = false
                runCatching { mp.seekTo(0) }
                Toast.makeText(ctx, "Sleep timer: berhenti di akhir lagu", Toast.LENGTH_SHORT).show()
                persist(); emit(); updateExternal(ctx)
                return
            }
        }
        when {
            repeat == 2 -> {
                runCatching { mp.seekTo(0); if (playWhenReady) mp.start() }
                emit(); updateExternal(ctx)
            }
            else -> next(auto = true)
        }
    }

    /** Error player mana pun; player berikutnya yang rusak dilewati. */
    private fun onPlayerError(mp: MediaPlayer) {
        val ctx = appCtx ?: return
        if (nextPlayer === mp) {
            // Lagu berikutnya gagal disiapkan: catat, buang, dan
            // transisi otomatis nanti melompatinya dengan pesan.
            brokenNextIndex = nextIndex
            brokenForIndex = nextForIndex
            brokenNextSong = queue.getOrNull(nextIndex)
            clearNextPlayer()
            return
        }
        if (player !== mp) return
        val song = current ?: return
        // File rusak/hilang: lewati, jangan crash, jangan loop selamanya.
        preparing = false
        errorStreak++
        Toast.makeText(ctx, unsupportedMsg(ctx, song), Toast.LENGTH_LONG).show()
        if (playWhenReady && errorStreak <= queue.size.coerceAtLeast(1)) {
            handler.post { next(auto = true) }
        } else {
            playWhenReady = false
            emit(); updateExternal(ctx)
        }
    }

    fun toggle() {
        val ctx = appCtx ?: return
        val mp = player
        if (mp == null) {
            if (current != null) startCurrent()
            return
        }
        if (preparing) {
            // Belum boleh start(): cukup balik niatnya, onPrepared yang mengeksekusi.
            playWhenReady = !playWhenReady
            emit(); updateExternal(ctx)
            return
        }
        try {
            if (mp.isPlaying) {
                playWhenReady = false
                resumeAfterFocusGain = false
                mp.pause()
            } else {
                playWhenReady = true
                userPlayedSinceRestore = true
                pausedByNoisy = false
                if (requestFocus(ctx)) {
                    mp.start(); maybeRecordStart(); applyPendingSpeedPitch()
                    armGapless()
                }
            }
        } catch (e: Exception) {
            if (current != null) startCurrent()
        }
        persist(); emit(); updateExternal(ctx)
    }

    /** Play eksplisit (MediaSession onPlay): tidak pernah berubah jadi pause. */
    fun play() {
        val ctx = appCtx ?: return
        val mp = player
        if (mp == null) {
            if (current != null) startCurrent()
            return
        }
        playWhenReady = true
        userPlayedSinceRestore = true
        pausedByNoisy = false
        if (!preparing && !isPlaying && requestFocus(ctx)) {
            runCatching { mp.start() }
            maybeRecordStart()
            applyPendingSpeedPitch()
            armGapless()
        }
        persist(); emit(); updateExternal(ctx)
    }

    fun pause() {
        playWhenReady = false
        resumeAfterFocusGain = false
        runCatching { if (player?.isPlaying == true) player?.pause() }
        persist()
        appCtx?.let { emit(); updateExternal(it) }
    }

    /** Pause karena fokus audio diambil aplikasi lain; niat pengguna tidak dihapus. */
    private fun pauseForFocusLoss() {
        runCatching { if (player?.isPlaying == true) player?.pause() }
        appCtx?.let { emit(); updateExternal(it) }
    }

    fun next(auto: Boolean = false) {
        if (queue.isEmpty()) return
        val nextIndex = when {
            shuffle && queue.size > 1 -> {
                var r = Random.nextInt(queue.size)
                if (r == index) r = (r + 1) % queue.size
                r
            }
            index + 1 < queue.size -> index + 1
            repeat == 1 || !auto -> 0
            else -> -1
        }
        var target = nextIndex
        if (auto && brokenNextIndex >= 0 && target == brokenNextIndex &&
            brokenForIndex == index && queue.size > 1) {
            // Lagu berikutnya terbukti rusak saat disiapkan gapless:
            // lewati sekali dengan pesan jelas, jangan berhenti di situ.
            val broken = brokenNextSong
            brokenNextIndex = -1; brokenForIndex = -1; brokenNextSong = null
            appCtx?.let { ctx ->
                if (broken != null) {
                    Toast.makeText(ctx, unsupportedMsg(ctx, broken), Toast.LENGTH_LONG).show()
                }
            }
            target = when {
                shuffle && queue.size > 2 -> {
                    var r = Random.nextInt(queue.size)
                    while (r == index || r == nextIndex) r = (r + 1) % queue.size
                    r
                }
                nextIndex + 1 < queue.size -> nextIndex + 1
                repeat == 1 -> if (nextIndex == 0) 1 else 0
                else -> -1
            }
        }
        if (target < 0) {
            // Antrean habis: berhenti rapi di lagu terakhir.
            playWhenReady = false
            runCatching { player?.pause(); player?.seekTo(0) }
            appCtx?.let { emit(); updateExternal(it) }
            return
        }
        index = target
        startCurrent()
    }

    fun prev() {
        if (queue.isEmpty()) return
        if (positionMs > 3000) {
            runCatching { player?.seekTo(0) }
            emit(); return
        }
        index = if (index - 1 >= 0) index - 1 else queue.lastIndex
        startCurrent()
    }

    fun seekTo(ms: Long) {
        // Pending seek juga di-clamp ke durasi (audit v1.9.3): seek
        // melewati akhir lagu saat prepare bisa memicu completion.
        if (preparing) pendingSeekMs = ms.coerceIn(0, durationMs.coerceAtLeast(0))
        runCatching { player?.seekTo(ms.coerceIn(0, durationMs.coerceAtLeast(0)).toInt()) }
        persist(); emit()
    }

    fun setSleepSongs(count: Int) {
        handler.removeCallbacks(sleepRunnable)
        handler.removeCallbacks(fadeRunnable)
        fadeStepRunnable?.let { handler.removeCallbacks(it) }
        sleepAtMs = 0L
        fadeFactor = 1f; applyVolume()
        sleepSongsLeft = if (count > 0) count else -1
        // Berhenti di akhir lagu ini tidak boleh gapless ke lagu
        // berikutnya; pilihan lain memasang ulang rencananya.
        if (sleepSongsLeft == 1) clearNextPlayer() else refreshGapless()
        emit()
    }

    fun setSleepTimer(minutes: Int) {
        handler.removeCallbacks(sleepRunnable)
        handler.removeCallbacks(fadeRunnable)
        fadeStepRunnable?.let { handler.removeCallbacks(it) }
        sleepSongsLeft = -1
        fadeFactor = 1f; applyVolume()
        if (minutes <= 0) { sleepAtMs = 0L; emit(); return }
        sleepAtMs = System.currentTimeMillis() + minutes * 60_000L
        // 10 detik terakhir volume turun pelan, lalu pause.
        handler.postDelayed(fadeRunnable, (minutes * 60_000L - 10_000L).coerceAtLeast(0))
        handler.postDelayed(sleepRunnable, minutes * 60_000L)
        emit()
    }

    /**
     * Langkah fade yang sedang jalan, disimpan supaya bisa dibatalkan.
     * Audit v1.9.3: dulu runnable langkah fade anonim dan tidak bisa
     * di-remove; membatalkan sleep timer di 10 detik terakhir
     * meninggalkan satu langkah fade yang tetap jalan sesudah
     * fadeFactor di-reset, jadi volume nyangkut teredam.
     */
    private var fadeStepRunnable: Runnable? = null
    private val fadeRunnable = Runnable {
        var step = 0
        val fade = object : Runnable {
            override fun run() {
                if (sleepAtMs <= 0L) return
                step++
                val v = (1f - step / 20f).coerceAtLeast(0f)
                fadeFactor = v; applyVolume()
                if (step < 20 && sleepAtMs > 0) handler.postDelayed(this, 500)
            }
        }
        fadeStepRunnable = fade
        handler.post(fade)
    }
    private val sleepRunnable = Runnable {
        sleepAtMs = 0L
        pause()
        fadeFactor = 1f; applyVolume()
        emit()
    }

    /** Pasang equalizer + bass boost ke sesi audio player saat ini. */
    fun attachEffects(ctx: Context, sessionId: Int) {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizerFx?.release() }
        runCatching { reverbFx?.release() }
        equalizer = null; bassBoost = null; virtualizerFx = null; reverbFx = null
        try { equalizer = Equalizer(0, sessionId) } catch (e: Exception) { }
        try { bassBoost = BassBoost(0, sessionId) } catch (e: Exception) { }
        try { virtualizerFx = Virtualizer(0, sessionId) } catch (e: Exception) { }
        try { reverbFx = PresetReverb(0, sessionId) } catch (e: Exception) { }
        // Sebagian perangkat menolak efek: musik tetap jalan tanpa efek.
        applyEffects(ctx)
    }

    fun applyEffects(ctx: Context) {
        val on = Prefs.eqEnabled(ctx)
        val bands = Prefs.eqBands(ctx)
        try {
            equalizer?.let { eq ->
                eq.enabled = on
                if (on) {
                    val range = eq.bandLevelRange
                    val count = eq.numberOfBands.toInt().coerceAtLeast(1)
                    for (b in 0 until count) {
                        // Petakan 5 band UI ke berapa pun band perangkat.
                        val pos = if (count == 1) 2 else (b * 4f / (count - 1)).toInt().coerceIn(0, 4)
                        val level = (bands[pos] / 100f * range[1]).toInt()
                            .coerceIn(range[0].toInt(), range[1].toInt())
                        eq.setBandLevel(b.toShort(), level.toShort())
                    }
                }
            }
            bassBoost?.let { bb ->
                bb.enabled = on
                if (on && bb.strengthSupported) {
                    bb.setStrength((Prefs.bass(ctx) * 10).toShort().coerceIn(0, 1000))
                }
            }
        } catch (e: Exception) { /* EQ opsional, abaikan */ }
        // Virtualizer + reverb mandiri dari saklar EQ; hasil tergantung perangkat.
        try {
            virtualizerFx?.let { v ->
                val strength = Prefs.virtualizer(ctx)
                v.enabled = strength > 0
                if (strength > 0 && v.strengthSupported) {
                    v.setStrength((strength * 10).toShort().coerceIn(0, 1000))
                }
            }
        } catch (e: Exception) { }
        try {
            reverbFx?.let { r ->
                val preset = when (Prefs.reverb(ctx)) {
                    1 -> PresetReverb.PRESET_SMALLROOM
                    2 -> PresetReverb.PRESET_MEDIUMROOM
                    3 -> PresetReverb.PRESET_LARGEROOM
                    4 -> PresetReverb.PRESET_LARGEHALL
                    else -> PresetReverb.PRESET_NONE
                }
                r.preset = preset
                r.enabled = preset != PresetReverb.PRESET_NONE
            }
        } catch (e: Exception) { }
        applyVolume()
    }

    /**
     * SATU AudioFocusRequest dipakai ulang seumur aplikasi.
     * Bug v1: request baru di tiap lagu membuat Android mengirim
     * AUDIOFOCUS_LOSS ke listener lama, yang lalu mem-pause lagu baru
     * yang baru saja start. Gejalanya: lagu pertama jalan, habis Next
     * diam dan tombol Play pun tidak bisa menghidupkan lagi.
     */
    private fun requestFocus(ctx: Context): Boolean {
        if (focusHeld) return true
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAcceptsDelayedFocusGain(true)
            .setOnAudioFocusChangeListener { change ->
                when (change) {
                    AudioManager.AUDIOFOCUS_LOSS -> {
                        focusHeld = false
                        resumeAfterFocusGain = false
                        // Audit v1.9.3: duck yang belum pulih tidak
                        // boleh ikut ke putaran berikutnya.
                        duckFactor = 1f; applyVolume()
                        pauseForFocusLoss()
                    }
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                        focusHeld = false
                        resumeAfterFocusGain = isPlaying
                        pauseForFocusLoss()
                    }
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                        duckFactor = 0.3f; applyVolume()
                    }
                    AudioManager.AUDIOFOCUS_GAIN -> {
                        focusHeld = true
                        duckFactor = 1f; applyVolume()
                        // Fokus tertunda (mis. habis telepon) atau kembali
                        // dari transient loss: lanjutkan bila memang niatnya play.
                        if ((resumeAfterFocusGain || playWhenReady) && !preparing && !isPlaying) {
                            runCatching { player?.start() }
                            maybeRecordStart()
                            applyPendingSpeedPitch()
                            armGapless()
                        }
                        resumeAfterFocusGain = false
                        appCtx?.let { emit(); updateExternal(it) }
                    }
                }
            }
            .build()
            .also { focusRequest = it }
        val result = am.requestAudioFocus(req)
        focusHeld = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        // DELAYED: fokus menyusul lewat AUDIOFOCUS_GAIN, lagu mulai di sana.
        return focusHeld
    }

    private fun abandonFocus(ctx: Context) {
        val req = focusRequest ?: return
        val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        runCatching { am.abandonAudioFocusRequest(req) }
        focusHeld = false
        resumeAfterFocusGain = false
    }

    fun updateExternal(ctx: Context) {
        // Service menjaga proses tetap hidup + notifikasi kontrol.
        val intent = Intent(ctx, PlaybackService::class.java).setAction(PlaybackService.ACTION_UPDATE)
        try {
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(intent) else ctx.startService(intent)
        } catch (e: Exception) { /* background start ditolak: UI tetap jalan */ }
        PlayWidget.updateAll(ctx)
    }

    fun stopService(ctx: Context) {
        pause()
        abandonFocus(ctx)
        ctx.startService(Intent(ctx, PlaybackService::class.java).setAction(PlaybackService.ACTION_STOP))
    }
}

class PlaybackService : Service() {
    companion object {
        const val ACTION_UPDATE = "com.dapih.tokiplay.UPDATE"
        const val ACTION_TOGGLE = "com.dapih.tokiplay.TOGGLE"
        const val ACTION_NEXT = "com.dapih.tokiplay.NEXT"
        const val ACTION_PREV = "com.dapih.tokiplay.PREV"
        const val ACTION_STOP = "com.dapih.tokiplay.STOP"
        private const val CHANNEL = "tokiplay_playback"
        private const val NOTIF_ID = 7101
    }

    private var session: MediaSession? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        Engine.init(this)
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Pemutaran TokiPlay", NotificationManager.IMPORTANCE_LOW)
        )
        session = MediaSession(this, "TokiPlay").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() { Engine.playFromSession() }
                override fun onPause() { Engine.pause() }
                override fun onSkipToNext() { Engine.next() }
                override fun onSkipToPrevious() { Engine.prev() }
                override fun onSeekTo(pos: Long) { Engine.seekTo(pos) }
                override fun onStop() { Engine.stopService(this@PlaybackService) }
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Engine.init(this)
        // ACTION_UPDATE dan restart sticky (intent null) hanya menyegarkan
        // notifikasi; tidak pernah memicu play. Play hanya dari ketukan
        // eksplisit pengguna di notifikasi/widget/headset.
        when (intent?.action) {
            ACTION_TOGGLE -> {
                if (Engine.current == null) {
                    startActivity(Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } else Engine.toggle()
            }
            ACTION_NEXT -> Engine.next()
            ACTION_PREV -> Engine.prev()
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
        }
        startForeground(NOTIF_ID, buildNotification())
        updateSession()
        PlayWidget.updateAll(this)
        return START_STICKY
    }

    override fun onDestroy() {
        session?.release()
        super.onDestroy()
    }

    private fun actionIntent(action: String, code: Int): PendingIntent =
        PendingIntent.getForegroundService(
            this, code, Intent(this, PlaybackService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun buildNotification(): Notification {
        val song = Engine.current
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val style = Notification.MediaStyle()
            .setShowActionsInCompactView(0, 1, 2)
        session?.let { style.setMediaSession(it.sessionToken) }
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(song?.title ?: Prefs.lastTitle(this))
            .setContentText(song?.artist ?: Prefs.lastArtist(this))
            .setContentIntent(open)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOnlyAlertOnce(true)
            .setOngoing(Engine.showsPauseIcon)
            .addAction(Notification.Action.Builder(
                android.R.drawable.ic_media_previous, "Sebelumnya", actionIntent(ACTION_PREV, 1)).build())
            .addAction(Notification.Action.Builder(
                if (Engine.showsPauseIcon) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                if (Engine.showsPauseIcon) "Jeda" else "Putar", actionIntent(ACTION_TOGGLE, 2)).build())
            .addAction(Notification.Action.Builder(
                android.R.drawable.ic_media_next, "Berikutnya", actionIntent(ACTION_NEXT, 3)).build())
            .setStyle(style)
            .build()
    }

    private fun updateSession() {
        val song = Engine.current ?: return
        session?.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, song.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, song.artist)
                .putString(MediaMetadata.METADATA_KEY_ALBUM, song.album)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, song.durationMs)
                .build()
        )
        session?.setPlaybackState(
            PlaybackState.Builder()
                .setState(
                    if (Engine.isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    Engine.positionMs, Prefs.speedPct(this) / 100f
                )
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackState.ACTION_SEEK_TO
                )
                .build()
        )
    }
}

class PlayWidget : android.appwidget.AppWidgetProvider() {
    companion object {
        fun updateAll(ctx: Context) {
            try {
                val mgr = AppWidgetManager.getInstance(ctx)
                val ids = mgr.getAppWidgetIds(ComponentName(ctx, PlayWidget::class.java))
                ids.forEach { id -> mgr.updateAppWidget(id, buildViews(ctx)) }
            } catch (e: Exception) { /* widget belum dipasang */ }
        }

        private fun buildViews(ctx: Context): RemoteViews {
            val views = RemoteViews(ctx.packageName, R.layout.widget)
            val song = Engine.current
            views.setTextViewText(R.id.widget_title, song?.title ?: Prefs.lastTitle(ctx))
            views.setTextViewText(R.id.widget_artist, song?.artist ?: Prefs.lastArtist(ctx))
            views.setTextViewText(R.id.widget_play, if (Engine.showsPauseIcon) "⏸" else "▶")
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                views.setContentDescription(R.id.widget_play,
                    if (Engine.showsPauseIcon) "Jeda" else "Putar")
            }
            fun svc(action: String, code: Int) = PendingIntent.getForegroundService(
                ctx, code, Intent(ctx, PlaybackService::class.java).setAction(action),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_play, svc(PlaybackService.ACTION_TOGGLE, 12))
            views.setOnClickPendingIntent(R.id.widget_next, svc(PlaybackService.ACTION_NEXT, 13))
            views.setOnClickPendingIntent(R.id.widget_prev, svc(PlaybackService.ACTION_PREV, 14))
            views.setOnClickPendingIntent(
                R.id.widget_root,
                PendingIntent.getActivity(
                    ctx, 11, Intent(ctx, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            return views
        }
    }

    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) {
        Engine.init(ctx)
        ids.forEach { id -> mgr.updateAppWidget(id, buildViews(ctx)) }
    }
}
