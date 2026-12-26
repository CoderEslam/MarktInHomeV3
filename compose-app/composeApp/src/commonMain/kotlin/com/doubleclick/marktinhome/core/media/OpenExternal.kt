package com.doubleclick.marktinhome.core.media

/** Something another app opens: a web page or file, a point on a map, or a number to call. */
sealed interface ExternalTarget {
    /** A full URL (a PDF opens in the browser or a PDF viewer). */
    data class Url(val url: String) : ExternalTarget
    data class Geo(val lat: Double, val lng: Double) : ExternalTarget

    /** Opens the dialer with [phone] typed in; nothing is called until the user says so. */
    data class Dial(val phone: String) : ExternalTarget

    /** This app's page in the system settings (where a denied permission can be allowed). */
    data object AppSettings : ExternalTarget
}

/** Opens [target] in another app; false when no app on the device can. Android: an intent. */
expect fun openExternal(target: ExternalTarget): Boolean
