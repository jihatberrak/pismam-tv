package com.pismam.tv

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Cihaz açıldığında (ve sistem hazır olduğunda) uygulamayı başlatır.
 * Açılış ekranı normal açılıştaki gibi 30 sn gösterilir, sonra oynatıcı açılır.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == Intent.ACTION_BOOT_COMPLETED || action == ACTION_QUICKBOOT_POWERON) {
            context.startActivity(
                Intent(context, SplashActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    companion object {
        // Bazı üreticilerin (HTC vb.) hızlı açılış yayını
        private const val ACTION_QUICKBOOT_POWERON = "android.intent.action.QUICKBOOT_POWERON"
    }
}
