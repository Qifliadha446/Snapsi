package com.snapsi.booth.printing

import android.Manifest
import android.app.Notification
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.snapsi.booth.R
import com.snapsi.booth.data.files.AppLog

/**
 * Keeps the process alive while print jobs are pending or running (F41: "the job runs in a foreground service
 * until it ends"). The queue itself lives in the app container; this service only holds the foreground state.
 */
class PrintForegroundService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ensureChannel(this)
        val n: Notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.print_service_title))
            .setContentText(getString(R.string.print_service_body))
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        try {
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE else 0
            ServiceCompat.startForeground(this, NOTIFICATION_ID, n, type)
        } catch (e: Exception) {
            // Missing Bluetooth permission or background-start restrictions: jobs still run while the app is open.
            AppLog.w("PrintService", "startForeground failed", e)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    companion object {
        private const val CHANNEL = "printing"
        private const val NOTIFICATION_ID = 41
        @Volatile private var running = false

        fun start(context: Context) {
            if (running) return
            // A connectedDevice foreground service needs the Bluetooth permission on Android 12+; without it
            // startForeground would fail after the service was started, so don't start it at all.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
            ) return
            running = true
            try {
                context.startForegroundService(Intent(context, PrintForegroundService::class.java))
            } catch (e: Exception) {
                running = false
                AppLog.w("PrintService", "Could not start", e)
            }
        }

        fun stop(context: Context) {
            if (!running) return
            running = false
            context.stopService(Intent(context, PrintForegroundService::class.java))
        }

        private fun ensureChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL) == null) {
                nm.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.print_service_channel), NotificationManager.IMPORTANCE_LOW))
            }
        }
    }
}
