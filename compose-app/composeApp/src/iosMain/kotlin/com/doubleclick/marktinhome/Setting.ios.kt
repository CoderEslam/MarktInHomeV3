package com.doubleclick.marktinhome

import com.russhwolf.settings.NSUserDefaultsSettings
import com.russhwolf.settings.Settings
import platform.Foundation.NSUserDefaults

actual fun getSettings(): Settings {
    return NSUserDefaultsSettings(NSUserDefaults.standardUserDefaults)
}

actual fun deviceName(): String = "iOS ${platform.UIKit.UIDevice.currentDevice.model}"
