package com.snapsi.booth

import android.app.Application
import com.snapsi.booth.data.files.AppLog

class SnapsiApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        AppLog.init(container.files.logs)
        AppLog.i("App", "Start ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        container.onAppStart()
    }
}
