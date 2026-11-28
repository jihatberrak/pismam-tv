package com.pismam.tv

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.pismam.tv.data.Anim
import com.pismam.tv.data.MediaEntry
import com.pismam.tv.data.Orient
import com.pismam.tv.data.PlaybackSettings
import com.pismam.tv.data.SettingsStore
import com.pismam.tv.data.SourceConfig
import com.pismam.tv.net.LocalMedia
import com.pismam.tv.net.SmbClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Ayarlar: paylaşım yolu, giriş bilgileri, yerel kopyalama, resim süresi,
 * animasyon ve oynatma sırası.
 */
class SettingsActivity : AppCompatActivity() {

    private lateinit var store: SettingsStore
    private lateinit var pathInput: EditText
    private lateinit var anonymousCheck: CheckBox
    private lateinit var userInput: EditText
    private lateinit var passInput: EditText
    private lateinit var loadButton: Button
    private lateinit var saveButton: Button
    private lateinit var statusText: TextView
    private lateinit var copyCheck: CheckBox
    private lateinit var spaceText: TextView
    private lateinit var imageSecondsInput: EditText
    private lateinit var animationSpinner: Spinner
    private lateinit var orientationSpinner: Spinner
    private lateinit var playlistList: RecyclerView
    private lateinit var adapter: VideoAdapter

    private val items = mutableListOf<VideoItem>()

    /** Listenin hangi kaynaktan alındığı (bulunan alan adı dahil). */
    private var listedSource: SourceConfig? = null
    private var fromSplash = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        store = SettingsStore(this)
        fromSplash = intent.getBooleanExtra(EXTRA_FROM_SPLASH, false)

        pathInput = findViewById(R.id.pathInput)
        anonymousCheck = findViewById(R.id.anonymousCheck)
        userInput = findViewById(R.id.userInput)
        passInput = findViewById(R.id.passInput)
        loadButton = findViewById(R.id.loadButton)
        saveButton = findViewById(R.id.saveButton)
        statusText = findViewById(R.id.statusText)
        copyCheck = findViewById(R.id.copyCheck)
        spaceText = findViewById(R.id.spaceText)
        imageSecondsInput = findViewById(R.id.imageSecondsInput)
        animationSpinner = findViewById(R.id.animationSpinner)
        orientationSpinner = findViewById(R.id.orientationSpinner)
        playlistList = findViewById(R.id.playlistList)

        val saved = store.loadSource()
        // Ekran yönü ayar ekranına uygulanmaz; ayar ekranı cihazın normal yönünde kalır.
        val playback = store.loadPlayback()

        orientationSpinner.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item, Orient.values().map { it.label }
        )
        orientationSpinner.setSelection(playback.orientation.ordinal)

        pathInput.setText(if (saved.isConfigured) saved.sharePath else "")
        userInput.setText(saved.username)
        passInput.setText(saved.password)
        anonymousCheck.isChecked = saved.anonymous
        applyAnonymousState(saved.anonymous)
        anonymousCheck.setOnCheckedChangeListener { _, checked -> applyAnonymousState(checked) }

        copyCheck.isChecked = playback.copyLocal
        imageSecondsInput.setText(playback.imageSeconds.toString())
        animationSpinner.adapter = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item, Anim.values().map { it.label }
        )
        animationSpinner.setSelection(playback.animation.ordinal)

        listedSource = saved
        items.addAll(store.loadPlaylist().map { VideoItem(it, selected = true) })

        adapter = VideoAdapter(items)
        playlistList.layoutManager = LinearLayoutManager(this)
        playlistList.adapter = adapter

        loadButton.setOnClickListener { loadFromServer() }
        saveButton.setOnClickListener { saveAndPlay() }
        copyCheck.setOnCheckedChangeListener { _, _ ->
            autoSelectIfFits()
            adapter.notifyDataSetChanged()
            updateSpaceInfo()
        }

        setStatus(
            if (items.isEmpty()) "Listeyi görmek için 'Listeyi yükle' düğmesine basın."
            else "Kayıtlı liste: ${items.size} dosya. Gerekirse 'Listeyi yükle' ile yenileyin."
        )
        updateSpaceInfo()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                leaveSettings()
            }
        })
    }

    private fun applyAnonymousState(anonymous: Boolean) {
        userInput.isEnabled = !anonymous
        passInput.isEnabled = !anonymous
    }

    /** Formdaki yoldan kaynak bilgisini çıkarır. Yol geçersizse null. */
    private fun readForm(): SourceConfig? {
        val parsed = SourceConfig.parseSharePath(pathInput.text.toString()) ?: return null
        val anonymous = anonymousCheck.isChecked
        return SourceConfig(
            host = parsed.first,
            share = parsed.second,
            folder = parsed.third,
            anonymous = anonymous,
            username = if (anonymous) "" else userInput.text.toString().trim(),
            password = if (anonymous) "" else passInput.text.toString()
        )
    }

    private fun readPlayback(): PlaybackSettings = PlaybackSettings(
        copyLocal = copyCheck.isChecked,
        imageSeconds = imageSecondsInput.text.toString().toIntOrNull()?.coerceIn(1, 600) ?: 10,
        animation = Anim.values()[animationSpinner.selectedItemPosition],
        orientation = Orient.values()[orientationSpinner.selectedItemPosition]
    )

    private fun mediaOf(list: List<VideoItem>): List<MediaEntry> =
        list.map { MediaEntry(it.name, it.size) }

    /** Yer bilgisi satırını günceller: boş alan, seçili boyut, eksik kopya. */
    private fun updateSpaceInfo() {
        if (!copyCheck.isChecked) {
            spaceText.setTextColor(Color.parseColor("#9FB3FF"))
            spaceText.text = "Kopyalama kapalı: medya ağ paylaşımından akıtılır."
            return
        }
        val free = LocalMedia.freeBytes(this)
        val selected = items.filter { it.selected }
        val toCopy = LocalMedia.bytesToCopy(this, mediaOf(selected))
        val fits = toCopy <= free
        spaceText.setTextColor(
            Color.parseColor(if (fits) "#9FB3FF" else "#FF8A80")
        )
        spaceText.text = "Boş alan: ${LocalMedia.format(free)} · Kopyalanacak: ${LocalMedia.format(toCopy)}" +
            if (fits) "" else " · YER YETERSİZ, seçimi azaltın"
    }

    /** Kopyalama açıkken tüm liste sığıyorsa hepsini seçer. */
    private fun autoSelectIfFits() {
        if (!copyCheck.isChecked || items.isEmpty()) return
        val free = LocalMedia.freeBytes(this)
        if (LocalMedia.bytesToCopy(this, mediaOf(items)) <= free) {
            items.forEach { it.selected = true }
        }
    }

    /** Paylaşımdaki medyayı listeler. Mevcut sıra ve seçimler korunur. */
    private fun loadFromServer() {
        val cfg = readForm()
        if (cfg == null) {
            setStatus("Paylaşım yolu hatalı. Örnek: \\\\192.168.1.10\\VIDEOLAR")
            return
        }
        setStatus("Paylaşım taranıyor…")
        setBusy(true)

        lifecycleScope.launch {
            try {
                val (media, workingDomain) = withContext(Dispatchers.IO) { SmbClient.listMedia(cfg) }
                val byName = media.associateBy { it.name }

                val merged = items.filter { it.name in byName }
                    .map { VideoItem(it.name, it.selected, byName.getValue(it.name).size) }
                    .toMutableList()
                val known = merged.map { it.name }.toSet()
                media.filter { it.name !in known }
                    .forEach { merged.add(VideoItem(it.name, selected = false, size = it.size)) }

                items.clear()
                items.addAll(merged)
                listedSource = cfg.copy(domain = workingDomain)
                autoSelectIfFits()
                adapter.notifyDataSetChanged()
                updateSpaceInfo()

                setStatus(
                    if (media.isEmpty()) "Bu klasörde video ya da resim bulunamadı."
                    else "${media.size} dosya bulundu. İşaretleyin ve sıralayın."
                )
            } catch (e: Exception) {
                Log.e(TAG, "Paylaşım listelenemedi: ${cfg.sharePath}", e)
                setStatus("Bağlantı hatası: ${e.javaClass.simpleName}: ${e.message ?: "-"}")
            } finally {
                setBusy(false)
            }
        }
    }

    private fun saveAndPlay() {
        val cfg = readForm()
        if (cfg == null) {
            setStatus("Paylaşım yolu hatalı. Örnek: \\\\192.168.1.10\\VIDEOLAR")
            return
        }
        val listed = listedSource
        if (listed == null || cfg != listed.copy(domain = cfg.domain)) {
            setStatus("Paylaşım bilgileri değişti. Önce 'Listeyi yükle' ile listeyi güncelleyin.")
            return
        }
        val selected = items.filter { it.selected }
        if (selected.isEmpty()) {
            setStatus("En az bir dosya işaretleyin.")
            return
        }

        val playback = readPlayback()
        val selectedMedia = mediaOf(selected)
        val names = selected.map { it.name }

        if (playback.copyLocal) {
            val toCopy = LocalMedia.bytesToCopy(this, selectedMedia)
            val free = LocalMedia.freeBytes(this)
            if (toCopy > free) {
                setStatus("Yer yetersiz: ${LocalMedia.format(toCopy)} gerekli, ${LocalMedia.format(free)} boş.")
                return
            }
        }

        store.saveSource(listed)
        store.savePlaylist(names)
        store.savePlayback(playback)
        setBusy(true)

        lifecycleScope.launch {
            try {
                if (playback.copyLocal) {
                    withContext(Dispatchers.IO) {
                        LocalMedia.copy(this@SettingsActivity, listed, listed.domain, selectedMedia) { msg ->
                            runOnUiThread { setStatus(msg) }
                        }
                        LocalMedia.cleanup(this@SettingsActivity, names)
                    }
                } else {
                    // Akış modunda eski yerel kopyalar yer kaplamasın
                    withContext(Dispatchers.IO) { LocalMedia.cleanup(this@SettingsActivity, emptyList()) }
                }
                startActivity(
                    Intent(this@SettingsActivity, PlayerActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                )
                finish()
            } catch (e: Exception) {
                Log.e(TAG, "Kopyalama başarısız", e)
                setStatus("Kopyalama hatası: ${e.javaClass.simpleName}: ${e.message ?: "-"}")
                setBusy(false)
            }
        }
    }

    private fun leaveSettings() {
        // Açılış ekranından geldiyse ve liste hazırsa oynatıcıya geç
        if (fromSplash && store.loadSource().isConfigured && store.loadPlaylist().isNotEmpty()) {
            startActivity(Intent(this, PlayerActivity::class.java))
        }
        finish()
    }

    private fun setBusy(busy: Boolean) {
        loadButton.isEnabled = !busy
        saveButton.isEnabled = !busy
    }

    private fun setStatus(message: String) {
        statusText.text = message
    }

    companion object {
        const val EXTRA_FROM_SPLASH = "from_splash"
        private const val TAG = "PismamSMB"
    }
}
