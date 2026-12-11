package com.snapsi.booth.update

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.core.app.NotificationCompat
import com.snapsi.booth.BuildConfig
import com.snapsi.booth.MainActivity
import com.snapsi.booth.R
import com.snapsi.booth.SnapsiApp
import com.snapsi.booth.data.files.AppLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.io.File

/**
 * Result of the PackageInstaller session (1.1.0). PENDING_USER_ACTION → show Android's confirm screen;
 * failures → friendly message in Settings → About, the APK is kept for "Coba lagi". On success Android replaces
 * the app and [UpdatedReceiver] runs in the new version.
 */
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION) return
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
        val updates = (context.applicationContext as SnapsiApp).container.updates
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm: Intent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                } else {
                    intent.getParcelableExtra(Intent.EXTRA_INTENT)
                }
                if (confirm == null) {
                    updates.onInstallResult(PackageInstaller.STATUS_FAILURE, "no confirm intent")
                } else {
                    runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        .onFailure { AppLog.w("Update", "Confirm screen blocked", it); updates.onInstallResult(PackageInstaller.STATUS_FAILURE_BLOCKED, it.message) }
                }
            }
            PackageInstaller.STATUS_SUCCESS -> AppLog.i("Update", "Install succeeded")
            else -> updates.onInstallResult(status, message)
        }
    }

    companion object {
        const val ACTION = "com.snapsi.booth.update.INSTALL_RESULT"
    }
}

/**
 * Runs in the NEW version right after an update (ACTION_MY_PACKAGE_REPLACED, not exported): removes the downloaded
 * APK and the app's temporary cache files (never filesDir, the database, DataStore or Pictures/Snapsi), writes the
 * audit row, posts "Snapsi diperbarui ke …" and tries to bring the app back.
 */
class UpdatedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        val c = (context.applicationContext as SnapsiApp).container
        CoroutineScope(Dispatchers.IO).launch {
            try {
                cleanCache(context.cacheDir)
                val s = c.settings.current()
                val viaUpdater = !s.updatePrevVersionName.isNullOrBlank()
                val old = s.updatePrevVersionName?.takeIf { it.isNotBlank() } ?: "?"
                val now = System.currentTimeMillis()
                c.records.audit("app", "version", old, BuildConfig.VERSION_NAME,
                    if (viaUpdater) "updated via in-app updater" else "app updated", "system", now)
                AppLog.i("Update", "Updated $old → ${BuildConfig.VERSION_NAME} (in-app: $viaUpdater)")
                if (viaUpdater) c.settings.completeUpdate(BuildConfig.VERSION_NAME)
                notifyUpdated(context)
                // Android 10+ usually blocks this from the background; the notification (or the home app) covers it.
                runCatching { context.startActivity(Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    .onFailure { AppLog.i("Update", "Relaunch blocked: ${it.message}") }
            } catch (e: Exception) {
                AppLog.e("Update", "After-update step failed", e)
            } finally {
                pending.finish()
            }
        }
    }

    private fun notifyUpdated(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.u11_channel), NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(context.getString(R.string.u11_notif_title, BuildConfig.VERSION_NAME))
            .setContentText(context.getString(R.string.u11_notif_body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(NOTIFICATION_ID, n) }.onFailure { AppLog.w("Update", "Notification not allowed", it) }
    }

    companion object {
        private const val CHANNEL = "updates"
        private const val NOTIFICATION_ID = 4711

        /**
         * Deletes only what the app itself keeps temporarily in cacheDir: the downloaded update, finished exports
         * and temp work folders. Capture frames of a session (temp/session) are kept for session recovery.
         */
        fun cleanCache(cacheDir: File) {
            File(cacheDir, UpdateManager.UPDATES_DIR).deleteRecursively()
            File(cacheDir, "exports").listFiles()?.forEach { it.deleteRecursively() }
            File(cacheDir, "temp").listFiles()?.filter { it.name != "session" }?.forEach { it.deleteRecursively() }
        }
    }
}
