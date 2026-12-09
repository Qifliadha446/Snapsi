package com.snapsi.booth

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.snapsi.booth.ui.nav.AppNav
import com.snapsi.booth.ui.pin.StaffGateHost
import com.snapsi.booth.ui.kiosk.KioskHost
import com.snapsi.booth.ui.theme.SnapsiTheme

class MainActivity : AppCompatActivity() {
    private val container get() = (application as SnapsiApp).container

    override fun onCreate(savedInstanceState: Bundle?) {
        // V1 splash: logo on red until the first frame (Theme.Snapsi.Starting → Theme.Snapsi).
        installSplashScreen()
        // V1: Indonesian is the default language until staff pick one (English is the second language).
        if (androidx.appcompat.app.AppCompatDelegate.getApplicationLocales().isEmpty) {
            androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(androidx.core.os.LocaleListCompat.forLanguageTags("in"))
        }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Debug builds: JankStats frame logging (class only exists in src/debug; R8 drops this branch in release).
        if (BuildConfig.DEBUG) {
            runCatching { Class.forName("com.snapsi.booth.debug.JankLogger").getMethod("install", android.app.Activity::class.java).invoke(null, this) }
        }
        setContent {
            SnapsiTheme {
                StaffGateHost { KioskHost { AppNav() } }
            }
        }
    }

    /** Volume keys start a session while the welcome screen is showing (F06 hardware trigger). */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if ((keyCode == KeyEvent.KEYCODE_VOLUME_UP || keyCode == KeyEvent.KEYCODE_VOLUME_DOWN) && container.volumeTriggerActive) {
            if (event?.repeatCount == 0) container.emitHardwareTrigger()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}
