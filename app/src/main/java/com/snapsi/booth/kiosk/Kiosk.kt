package com.snapsi.booth.kiosk

import android.app.Activity
import android.app.ActivityManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import com.snapsi.booth.data.files.AppLog

/**
 * Screen pinning and home-app helpers (F28 kiosk, D23 amended in Round A).
 * Snapsi uses user-confirmed screen pinning (no device owner), started and stopped from inside the app.
 */
object Kiosk {
    /** The disabled-by-default activity alias that makes Snapsi selectable as the home app. */
    const val HOME_ALIAS = "com.snapsi.booth.HomeAlias"

    fun isPinned(context: Context): Boolean {
        val am = context.getSystemService(ActivityManager::class.java) ?: return false
        return am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
    }

    fun startPinning(activity: Activity): Boolean = runCatching { activity.startLockTask() }
        .onFailure { AppLog.w("Kiosk", "startLockTask failed", it) }.isSuccess

    fun stopPinning(activity: Activity) {
        if (!isPinned(activity)) return
        runCatching { activity.stopLockTask() }.onFailure { AppLog.w("Kiosk", "stopLockTask failed", it) }
    }

    /**
     * Opens Android's screen-pinning settings (where "Ask for PIN before unpinning" lives) when the device
     * offers that screen, else the security settings. Returns false if neither could be opened.
     */
    fun openPinningSettings(context: Context): Boolean {
        val candidates = listOf(
            Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.Settings\$ScreenPinningSettingsActivity")),
            Intent(Settings.ACTION_SECURITY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS),
        )
        for (i in candidates) {
            val ok = runCatching { context.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
            if (ok) return true
        }
        return false
    }

    fun isHomeAliasEnabled(context: Context): Boolean =
        context.packageManager.getComponentEnabledSetting(ComponentName(context, HOME_ALIAS)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED

    /** Enables/disables the home alias; Android then lets the user pick (or un-pick) Snapsi as home app. */
    fun setHomeAlias(context: Context, enabled: Boolean) {
        context.packageManager.setComponentEnabledSetting(
            ComponentName(context, HOME_ALIAS),
            if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP,
        )
        AppLog.i("Kiosk", "Home alias ${if (enabled) "enabled" else "disabled"}")
    }

    fun openHomeSettings(context: Context): Boolean =
        runCatching { context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess ||
            runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
}
