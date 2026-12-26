package com.doubleclick.marktinhome.core.media

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.doubleclick.marktinhome.app.BaseApp
import com.doubleclick.marktinhome.map.formatCoordinate

actual fun openExternal(target: ExternalTarget): Boolean {
    val intent = when (target) {
        is ExternalTarget.Url -> Intent(Intent.ACTION_VIEW, Uri.parse(target.url))
        is ExternalTarget.Geo -> {
            val point = "${formatCoordinate(target.lat)},${formatCoordinate(target.lng)}"
            // q= puts a pin at the point (geo:lat,lng alone only centres the map there).
            Intent(Intent.ACTION_VIEW, Uri.parse("geo:$point?q=$point"))
        }
        is ExternalTarget.Dial -> Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", target.phone, null))
        ExternalTarget.AppSettings -> Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", BaseApp.applicationContext().packageName, null)
        )
    }
    // Started from the application context, so it needs its own task.
    return try {
        BaseApp.applicationContext().startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
