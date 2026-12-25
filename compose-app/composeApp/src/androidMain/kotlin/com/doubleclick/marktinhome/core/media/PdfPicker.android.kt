package com.doubleclick.marktinhome.core.media

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val PDF = "application/pdf"

@Composable
actual fun rememberPdfPicker(onPicked: (PickedFile) -> Unit, onFailed: (String) -> Unit): MediaPicker {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val latestPicked by rememberUpdatedState(onPicked)
    val latestFailed by rememberUpdatedState(onFailed)
    // OpenDocument grants read access to the chosen file only: no storage permission.
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    readPickedFile(resolver, uri, setOf(PDF), "chat_pdf_only", "document.pdf")
                }
                when (result) {
                    is ReadResult.Picked -> latestPicked(result.file)
                    is ReadResult.Failed -> latestFailed(result.key)
                }
            }
        }
    }
    return remember(launcher) {
        MediaPicker {
            try {
                launcher.launch(arrayOf(PDF))
            } catch (_: ActivityNotFoundException) {
                // No document picker on the device.
                latestFailed("file_pick_failed")
            }
        }
    }
}
