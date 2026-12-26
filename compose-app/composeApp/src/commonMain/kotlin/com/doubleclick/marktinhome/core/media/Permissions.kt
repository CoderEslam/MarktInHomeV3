package com.doubleclick.marktinhome.core.media

import androidx.compose.runtime.Composable

/** A runtime permission a feature asks for (the chat's mic and location, the QR scanner's camera). */
enum class AppPermission { MICROPHONE, LOCATION, CAMERA }

/** Asks for a permission; the answer comes to the callback it was remembered with. */
fun interface PermissionRequest {
    fun launch()
}

/** Whether [permission] is granted already. */
expect fun hasPermission(permission: AppPermission): Boolean

/** Asks the system for [permission]; [onResult] gets whether it was granted. Android: `RequestMultiplePermissions`. */
@Composable
expect fun rememberPermissionRequest(permission: AppPermission, onResult: (Boolean) -> Unit): PermissionRequest
