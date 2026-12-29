package com.xucenh.harmona

import android.app.Application
import android.os.Build
import android.os.Process
import com.xucenh.harmona.data.AppSettingsRepository
import com.xucenh.harmona.diagnostics.AppLog

class HarmonaApplication : Application() {
    val settingsRepository: AppSettingsRepository by lazy { AppSettingsRepository(this) }

    override fun onCreate() {
        super.onCreate()
        AppLog.init(this)
        AppLog.installCrashHandler(this)
        AppLog.info(
            "App",
            "Started ${packageName} pid=${Process.myPid()} on " +
                "${Build.MANUFACTURER} ${Build.MODEL} (API ${Build.VERSION.SDK_INT})",
        )
    }
}
