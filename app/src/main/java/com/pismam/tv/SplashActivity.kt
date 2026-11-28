package com.pismam.tv

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.pismam.tv.data.SettingsStore

/**
 * Uygulama açılışında PISMAM TV logosu ve "Hoşgeldiniz" yazısı.
 * 30 saniye animasyonlu gösterilir, sonra oynatıcıya geçilir.
 * Ekrana çift dokunulursa ayarlar açılır.
 */
class SplashActivity : AppCompatActivity() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var logo: ImageView
    private lateinit var subtitleText: TextView
    private lateinit var gestures: DoubleTapDetector

    private var introAnimator: AnimatorSet? = null
    private var pulseAnimator: ObjectAnimator? = null
    private var navigated = false

    private val goToPlayer = Runnable { openPlayer() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)
        hideSystemBars()
        applyOrientation(SettingsStore(this).loadPlayback().orientation)

        logo = findViewById(R.id.logoImage)
        subtitleText = findViewById(R.id.subtitleText)
        gestures = DoubleTapDetector(this) { openSettings() }

        playIntro()

        // 30 saniye sonra oynatıcı
        handler.postDelayed(goToPlayer, SPLASH_DURATION_MS)
    }

    /** Logo yumuşakça büyür, sonra "Hoşgeldiniz" belirir ve logo nefes alır gibi atar. */
    private fun playIntro() {
        logo.scaleX = 0.7f
        logo.scaleY = 0.7f
        logo.alpha = 0f

        val logoIn = AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofPropertyValuesHolder(
                    logo,
                    PropertyValuesHolder.ofFloat(View.SCALE_X, 0.7f, 1f),
                    PropertyValuesHolder.ofFloat(View.SCALE_Y, 0.7f, 1f),
                    PropertyValuesHolder.ofFloat(View.ALPHA, 0f, 1f)
                ).apply { duration = 1800L }
            )
        }

        subtitleText.animate()
            .alpha(1f)
            .setStartDelay(1500L)
            .setDuration(1500L)
            .withEndAction { startPulse() }
            .start()

        introAnimator = logoIn.also { it.start() }
    }

    private fun startPulse() {
        pulseAnimator = ObjectAnimator.ofPropertyValuesHolder(
            logo,
            PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.03f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.03f)
        ).apply {
            duration = 2400L
            repeatCount = ObjectAnimator.INFINITE
            repeatMode = ObjectAnimator.REVERSE
            start()
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        gestures.onTouch(ev)
        return super.dispatchTouchEvent(ev)
    }

    private fun openSettings() {
        if (navigated) return
        navigated = true
        handler.removeCallbacksAndMessages(null)
        startActivity(
            Intent(this, SettingsActivity::class.java)
                .putExtra(SettingsActivity.EXTRA_FROM_SPLASH, true)
        )
        finish()
    }

    private fun openPlayer() {
        if (navigated) return
        navigated = true
        startActivity(Intent(this, PlayerActivity::class.java))
        finish()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        introAnimator?.cancel()
        pulseAnimator?.cancel()
        super.onDestroy()
    }

    companion object {
        private const val SPLASH_DURATION_MS = 30_000L
    }
}
