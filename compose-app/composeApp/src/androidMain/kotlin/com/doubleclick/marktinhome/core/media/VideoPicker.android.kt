package com.doubleclick.marktinhome.core.media

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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

@Composable
actual fun rememberVideoPicker(onPicked: (PickedFile) -> Unit, onFailed: (String) -> Unit): MediaPicker {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val latestPicked by rememberUpdatedState(onPicked)
    val latestFailed by rememberUpdatedState(onFailed)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    readPickedFile(resolver, uri, setOf("video/mp4"), "chat_video_unsupported", "video.mp4")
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
                launcher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
            } catch (_: ActivityNotFoundException) {
                // No photo picker or gallery on the device.
                latestFailed("video_pick_unavailable")
            }
        }
    }
}
