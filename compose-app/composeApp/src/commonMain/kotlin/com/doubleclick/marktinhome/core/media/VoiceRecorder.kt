package com.doubleclick.marktinhome.core.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** The longest voice message. */
val MAX_VOICE_DURATION: Duration = 5.minutes

/**
 * Records one voice message at a time, AAC in MP4 (`audio/mp4`, `.m4a`), for at most [MAX_VOICE_DURATION].
 * The caller has the microphone permission already. Android: `MediaRecorder`, into a temp file that
 * [stop] and [cancel] delete.
 */
interface VoiceRecorder {
    /** How long the current recording has run (zero when not recording). */
    val elapsed: StateFlow<Duration>

    /** Starts recording; false when the microphone could not be opened. */
    fun start(): Boolean

    /** Ends the recording and hands it over; null when nothing usable was recorded (too short). */
    fun stop(): PickedFile?

    /** Ends the recording, if one runs, and throws it away. */
    fun cancel()
}

/** The platform's [VoiceRecorder]. */
expect fun createVoiceRecorder(): VoiceRecorder

/** A [VoiceRecorder] for this screen; a recording still running when the screen leaves is thrown away. */
@Composable
fun rememberVoiceRecorder(): VoiceRecorder {
    val recorder = remember { createVoiceRecorder() }
    DisposableEffect(recorder) {
        onDispose { recorder.cancel() }
    }
    return recorder
}
