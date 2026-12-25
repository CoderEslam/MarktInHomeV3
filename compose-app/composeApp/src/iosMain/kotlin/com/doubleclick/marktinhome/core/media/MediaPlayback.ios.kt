package com.doubleclick.marktinhome.core.media

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.doubleclick.domain.model.map.LatLng
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Duration

// No iOS media yet: stubs until the iOS app is built. The recorder and the player can be made (the chat
// opens), but using them throws.

actual fun createVoiceRecorder(): VoiceRecorder = object : VoiceRecorder {
    override val elapsed: StateFlow<Duration> = MutableStateFlow(Duration.ZERO)
    override fun start(): Boolean = throw NotImplementedError("Voice recorder on iOS")
    override fun stop(): PickedFile? = null
    override fun cancel() = Unit
}

actual fun createMediaPlayer(): MediaPlayer = object : MediaPlayer {
    override val state: StateFlow<PlaybackState> = MutableStateFlow(PlaybackState())
    override fun play(url: String) = throw NotImplementedError("Media player on iOS")
    override fun pause() = Unit
    override fun release() = Unit
}

@Composable
actual fun VideoPlayer(url: String, modifier: Modifier): Unit = throw NotImplementedError("Video player on iOS")

actual fun openExternal(target: ExternalTarget): Boolean = throw NotImplementedError("Opening other apps on iOS")

actual suspend fun currentLocation(): LatLng? = throw NotImplementedError("Current location on iOS")

actual fun hasPermission(permission: AppPermission): Boolean = throw NotImplementedError("Permissions on iOS")

@Composable
actual fun rememberPermissionRequest(permission: AppPermission, onResult: (Boolean) -> Unit): PermissionRequest =
    PermissionRequest { throw NotImplementedError("Permissions on iOS") }
