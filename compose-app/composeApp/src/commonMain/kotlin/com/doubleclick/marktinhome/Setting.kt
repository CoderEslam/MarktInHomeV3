package com.doubleclick.marktinhome

import androidx.compose.ui.platform.ClipEntry
import com.russhwolf.settings.Settings

expect fun getSettings(): Settings

/** Name of this device sent on login, e.g. "Android Pixel 8". */
expect fun deviceName(): String

/** The `platform` sent with this device's push token (`POST me/devices`): "android" or "ios". */
expect fun pushPlatform(): String

/** Opens the platform share sheet with [text] (the product page shares its `marktinhome://product/{id}` link). */
expect fun shareText(text: String)

/** [text] as plain text for `LocalClipboard.current.setClipEntry` (copying a chat message). */
expect fun plainTextClipEntry(text: String): ClipEntry
