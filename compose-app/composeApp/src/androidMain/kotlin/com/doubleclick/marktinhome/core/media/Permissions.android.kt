package com.doubleclick.marktinhome.core.media

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.core.content.ContextCompat
import com.doubleclick.marktinhome.app.BaseApp

/** The Android permissions of each [AppPermission]; any one of them granted is enough. */
private fun AppPermission.names(): Array<String> = when (this) {
    AppPermission.MICROPHONE -> arrayOf(Manifest.permission.RECORD_AUDIO)
    AppPermission.LOCATION -> arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    AppPermission.CAMERA -> arrayOf(Manifest.permission.CAMERA)
}

actual fun hasPermission(permission: AppPermission): Boolean {
    val context = BaseApp.applicationContext()
    return permission.names().any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
}

@Composable
actual fun rememberPermissionRequest(permission: AppPermission, onResult: (Boolean) -> Unit): PermissionRequest {
    val latestResult by rememberUpdatedState(onResult)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        latestResult(grants.values.any { it })
    }
    return remember(launcher, permission) { PermissionRequest { launcher.launch(permission.names()) } }
}
