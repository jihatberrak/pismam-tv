package com.pismam.tv

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import com.pismam.tv.data.Orient
import android.view.GestureDetector
import android.view.MotionEvent
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Ekranda çift dokunmayı yakalar. Activity'nin dispatchTouchEvent içinden
 * [onTouch] çağrılarak kullanılır; dokunuşu tüketmez.
 */
class DoubleTapDetector(context: Context, action: () -> Unit) {
    private val detector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent): Boolean = true

            override fun onDoubleTap(e: MotionEvent): Boolean {
                action()
                return true
            }
        }
    )

    fun onTouch(event: MotionEvent) {
        detector.onTouchEvent(event)
    }
}

/** Kullanıcının seçtiği ekran yönünü uygular. */
fun Activity.applyOrientation(orient: Orient) {
    requestedOrientation = when (orient) {
        Orient.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        Orient.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
    }
}

/** Durum çubuğu ve gezinme çubuğunu gizler (tam ekran). */
fun Activity.hideSystemBars() {
    WindowCompat.setDecorFitsSystemWindows(window, false)
    WindowInsetsControllerCompat(window, window.decorView).apply {
        hide(WindowInsetsCompat.Type.systemBars())
        systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }
}
