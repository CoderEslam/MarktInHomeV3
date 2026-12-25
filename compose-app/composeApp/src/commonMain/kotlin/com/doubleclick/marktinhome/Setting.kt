package com.doubleclick.marktinhome

import com.russhwolf.settings.Settings

expect fun getSettings(): Settings

/** Name of this device sent on login, e.g. "Android Pixel 8". */
expect fun deviceName(): String

/** Opens the platform share sheet with [text] (the product page shares its `marktinhome://product/{id}` link). */
expect fun shareText(text: String)
