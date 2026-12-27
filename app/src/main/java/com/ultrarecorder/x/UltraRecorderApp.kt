package com.ultrarecorder.x

import android.app.Application
import com.ultrarecorder.x.data.SettingsRepository

class UltraRecorderApp : Application() {
    override fun onCreate() {
        super.onCreate()
        SettingsRepository.init(this)
    }
}
