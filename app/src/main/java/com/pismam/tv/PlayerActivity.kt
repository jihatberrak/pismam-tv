package com.pismam.tv

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import com.pismam.tv.data.Anim
import com.pismam.tv.data.MediaEntry
import com.pismam.tv.data.PlaybackSettings
import com.pismam.tv.data.SettingsStore
import com.pismam.tv.data.SourceConfig
import com.pismam.tv.net.LocalMedia
import com.pismam.tv.net.SmbClient
import com.pismam.tv.net.SmbDataSource
import jcifs.CIFSContext
import jcifs.smb.SmbFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Seçilen videoları ve resimleri sırayla tam ekran oynatır.
 * Kaynak: cihazdaki yerel kopya (kopyalama açıksa) ya da ağ paylaşımı (akış).
 */
class PlayerActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private var player: ExoPlayer? = null
    private lateinit var playerView: PlayerView
    private lateinit var imageView: ImageView
    private lateinit var overlay: TextView
    private lateinit var gestures: DoubleTapDetector

    private var source = SourceConfig()
    private var playback = PlaybackSettings()
    private var entries: List<MediaEntry> = emptyList()
    private var index = 0
    private var smbContext: CIFSContext? = null

    /** Her başlatmada artar; eski, geciken işlemler bu sayı değişince iptal sayılır. */
    private var session = 0
    private var paused = false

    private val advance = Runnable { next() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_player)
        hideSystemBars()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        playerView = findViewById(R.id.playerView)
        imageView = findViewById(R.id.imageView)
        overlay = findViewById(R.id.overlayText)
        gestures = DoubleTapDetector(this) { openSettings() }

        startPlayback()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Ayarlardan "Kaydet ve oynat" ile yeni liste geldi
        startPlayback()
    }

    override fun onPause() {
        super.onPause()
        paused = true
        handler.removeCallbacks(advance)
        player?.playWhenReady = false
    }

    override fun onResume() {
        super.onResume()
        if (paused) {
            paused = false
            if (entries.isNotEmpty()) playCurrent(session)
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        gestures.onTouch(ev)
        return super.dispatchTouchEvent(ev)
    }

    private fun startPlayback() {
        releasePlayer()
        session++
        overlay.visibility = View.GONE

        val store = SettingsStore(this)
        source = store.loadSource()
        playback = store.loadPlayback()
        applyOrientation(playback.orientation)
        val names = store.loadPlaylist()

        if (!source.isConfigured || names.isEmpty()) {
            entries = emptyList()
            showOverlay("Oynatılacak liste yok. Ayarlar için ekrana çift dokunun.")
            return
        }

        entries = names.map { MediaEntry(it, 0L) }
        index = 0
        val mySession = session

        if (playback.copyLocal) {
            playCurrent(mySession)
        } else {
            // SMB bağlamı ağ erişimi yaptığı için arka planda kurulur
            lifecycleScope.launch {
                val ctx = withContext(Dispatchers.IO) { SmbClient.context(source, source.domain) }
                if (mySession != session) return@launch
                smbContext = ctx
                playCurrent(mySession)
            }
        }
    }

    private fun playCurrent(s: Int) {
        if (entries.isEmpty()) return
        val entry = entries[index]
        if (entry.isImage) showImage(entry, s) else playVideo(entry, s)
    }

    private fun next() {
        if (entries.isEmpty()) return
        index = (index + 1) % entries.size
        playCurrent(session)
    }

    private fun playVideo(entry: MediaEntry, s: Int) {
        imageView.visibility = View.GONE
        playerView.visibility = View.VISIBLE

        val uri: String = if (playback.copyLocal) {
            val f = LocalMedia.file(this, entry.name)
            if (!f.exists()) {
                showOverlay("Yerel kopya yok: ${entry.name}. Sıradakine geçiliyor…")
                scheduleNext(3_000L)
                return
            }
            Uri.fromFile(f).toString()
        } else {
            source.baseUrl + entry.name
        }

        val exo = ensurePlayer() ?: return
        exo.setMediaItem(MediaItem.fromUri(uri))
        exo.prepare()
        exo.playWhenReady = true
    }

    private fun showImage(entry: MediaEntry, s: Int) {
        player?.stop()
        playerView.visibility = View.GONE
        imageView.visibility = View.VISIBLE

        lifecycleScope.launch {
            val bitmap = withContext(Dispatchers.IO) { loadBitmap(entry) }
            if (s != session) return@launch
            if (bitmap == null) {
                showOverlay("Resim açılamadı: ${entry.name}. Sıradakine geçiliyor…")
                scheduleNext(3_000L)
                return@launch
            }
            overlay.visibility = View.GONE
            imageView.setImageBitmap(bitmap)
            val seconds = playback.imageSeconds.coerceIn(1, 600)
            applyAnimation(seconds * 1000L)
            scheduleNext(seconds * 1000L)
        }
    }

    /** Resmi ekrana göre küçülterek çözer (bellek tasarrufu). */
    private fun loadBitmap(entry: MediaEntry): Bitmap? {
        return try {
            if (playback.copyLocal) {
                val f = LocalMedia.file(this, entry.name)
                if (!f.exists()) return null
                decodeSampled { opts -> BitmapFactory.decodeFile(f.path, opts) }
            } else {
                val ctx = smbContext ?: return null
                val bytes = SmbFile(source.baseUrl + entry.name, ctx).openInputStream().use { it.readBytes() }
                decodeSampled { opts -> BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Resim okunamadı: ${entry.name}", e)
            null
        }
    }

    private fun decodeSampled(decode: (BitmapFactory.Options) -> Bitmap?): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        decode(bounds)
        var sample = 1
        while (bounds.outWidth / sample > MAX_IMAGE_DIM || bounds.outHeight / sample > MAX_IMAGE_DIM) {
            sample *= 2
        }
        return decode(BitmapFactory.Options().apply { inSampleSize = sample })
    }

    /** Resim geçişi animasyonu. Süre boyunca sürenler (yakınlaşma) resim süresine yayılır. */
    private fun applyAnimation(durationMs: Long) {
        imageView.animate().cancel()
        imageView.alpha = 1f
        imageView.scaleX = 1f
        imageView.scaleY = 1f
        imageView.translationX = 0f

        when (playback.animation) {
            Anim.NONE -> Unit
            Anim.FADE -> {
                imageView.alpha = 0f
                imageView.animate().alpha(1f).setDuration(900L).start()
            }
            Anim.SLIDE -> {
                imageView.alpha = 0f
                imageView.translationX = resources.displayMetrics.widthPixels.toFloat()
                imageView.animate().alpha(1f).translationX(0f).setDuration(900L).start()
            }
            Anim.ZOOM -> {
                imageView.alpha = 0f
                imageView.animate().alpha(1f).setDuration(600L).start()
                imageView.animate()
                    .scaleX(1.12f).scaleY(1.12f)
                    .setDuration(durationMs)
                    .start()
            }
        }
    }

    private fun ensurePlayer(): ExoPlayer? {
        player?.let { return it }

        val factory = if (playback.copyLocal) {
            DefaultMediaSourceFactory(this)
        } else {
            val ctx = smbContext ?: return null
            DefaultMediaSourceFactory(DataSource.Factory { SmbDataSource(ctx) })
        }

        val exo = ExoPlayer.Builder(this).setMediaSourceFactory(factory).build()
        exo.repeatMode = Player.REPEAT_MODE_OFF
        exo.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) overlay.visibility = View.GONE
                if (playbackState == Player.STATE_ENDED) next()
            }

            override fun onPlayerError(error: PlaybackException) {
                showOverlay("Video oynatılamadı, sıradakine geçiliyor… (${error.errorCodeName})")
                scheduleNext(3_000L)
            }
        })
        playerView.player = exo
        player = exo
        return exo
    }

    private fun scheduleNext(delayMs: Long) {
        handler.removeCallbacks(advance)
        handler.postDelayed(advance, delayMs)
    }

    private fun showOverlay(message: String) {
        overlay.text = message
        overlay.visibility = View.VISIBLE
    }

    private fun releasePlayer() {
        handler.removeCallbacks(advance)
        playerView.player = null
        player?.release()
        player = null
    }

    private fun openSettings() {
        startActivity(Intent(this, SettingsActivity::class.java))
    }

    override fun onDestroy() {
        session++
        releasePlayer()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "PismamPlayer"
        private const val MAX_IMAGE_DIM = 1920
    }
}
