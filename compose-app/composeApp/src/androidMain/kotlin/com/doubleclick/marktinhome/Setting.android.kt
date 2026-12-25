package com.doubleclick.marktinhome

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.ui.platform.ClipEntry
import com.doubleclick.marktinhome.app.BaseApp
import com.russhwolf.settings.Settings
import com.russhwolf.settings.SharedPreferencesSettings

actual fun getSettings(): Settings {
    val sharedPreferences =
        BaseApp.applicationContext().getSharedPreferences("app-setting", Context.MODE_PRIVATE)
    return SharedPreferencesSettings(sharedPreferences)
}

actual fun deviceName(): String = "Android ${android.os.Build.MODEL}".take(100)

actual fun pushPlatform(): String = "android"

actual fun shareText(text: String) {
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    // Started from the application context, so the chooser needs its own task.
    val chooser = Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    BaseApp.applicationContext().startActivity(chooser)
}

actual fun plainTextClipEntry(text: String): ClipEntry = ClipEntry(ClipData.newPlainText("message", text))
