package com.snapsi.booth

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.snapsi.booth.data.files.AppLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Optional auto-start after reboot (F01 Kiosk, D83). Android 10+ may block activity starts from the background;
 * it works when the app is the home app or the device allows it.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        val app = context.applicationContext as SnapsiApp
        CoroutineScope(Dispatchers.Default).launch {
            try {
                if (app.container.settings.current().autoStart) {
                    AppLog.i("Boot", "Auto-start after reboot")
                    runCatching {
                        context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }.onFailure { AppLog.w("Boot", "Auto-start blocked", it) }
                }
            } finally {
                pending.finish()
            }
        }
    }
}
