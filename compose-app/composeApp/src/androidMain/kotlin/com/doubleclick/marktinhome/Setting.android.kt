package com.doubleclick.marktinhome

import android.content.Context
import com.doubleclick.marktinhome.app.BaseApp
import com.russhwolf.settings.Settings
import com.russhwolf.settings.SharedPreferencesSettings

actual fun getSettings(): Settings {
    val sharedPreferences =
        BaseApp.applicationContext().getSharedPreferences("app-setting", Context.MODE_PRIVATE)
    return SharedPreferencesSettings(sharedPreferences)
}

actual fun deviceName(): String = "Android ${android.os.Build.MODEL}".take(100)
