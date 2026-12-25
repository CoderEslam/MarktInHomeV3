package com.doubleclick.marktinhome.core.media

import android.media.MediaRecorder
import android.os.Build
import com.doubleclick.marktinhome.app.BaseApp
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

actual fun createVoiceRecorder(): VoiceRecorder = AndroidVoiceRecorder()

/** `MediaRecorder` into a temp `.m4a` in the cache; the file is deleted once read or thrown away. */
private class AndroidVoiceRecorder : VoiceRecorder {
    private val context = BaseApp.applicationContext()
    private val scope = MainScope()
    private val _elapsed = MutableStateFlow(Duration.ZERO)
    override val elapsed: StateFlow<Duration> = _elapsed.asStateFlow()

    private var recorder: MediaRecorder? = null
    private var file: File? = null
    private var ticker: Job? = null

    // MediaRecorder stops by itself at the maximum duration; the file is complete then.
    @Volatile
    private var limitReached = false

    override fun start(): Boolean {
        cancel()
        // A recording the app was killed during is left behind: none is in use now.
        context.cacheDir.listFiles { f -> f.name.startsWith("voice") && f.name.endsWith(".m4a") }?.forEach { it.delete() }
        var out: File? = null
        var created: MediaRecorder? = null
        try {
            // Both can fail (no cache space, no recorder on the device): no recording, not a crash.
            out = File.createTempFile("voice", ".m4a", context.cacheDir)
            created = if (Build.VERSION.SDK_INT >= 31) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
            created.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(64_000)
                setAudioSamplingRate(44_100)
                setMaxDuration(MAX_VOICE_DURATION.inWholeMilliseconds.toInt())
                setOnInfoListener { _, what, _ ->
                    if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) limitReached = true
                }
                setOutputFile(out.absolutePath)
                prepare()
                start()
            }
        } catch (_: Exception) {
            created?.release()
            out?.delete()
            return false
        }
        recorder = created
        file = out
        limitReached = false
        val startedAt = TimeSource.Monotonic.markNow()
        ticker = scope.launch {
            while (isActive) {
                _elapsed.value = startedAt.elapsedNow().coerceAtMost(MAX_VOICE_DURATION)
                delay(200.milliseconds)
            }
        }
        return true
    }

    override fun stop(): PickedFile? {
        val current = recorder ?: return null
        val out = file
        // stop() throws when nothing was recorded yet (a tap rather than a hold).
        val finished = runCatching { current.stop() }.isSuccess || limitReached
        reset(current)
        val bytes = out?.takeIf { finished && it.length() > 0 }?.let { runCatching { it.readBytes() }.getOrNull() }
        out?.delete()
        file = null
        return bytes?.let { PickedFile(it, "voice.m4a", "audio/mp4") }
    }

    override fun cancel() {
        val current = recorder ?: return
        try {
            current.stop()
        } catch (_: RuntimeException) {
            // Nothing recorded yet: there is nothing to finish.
        }
        reset(current)
        file?.delete()
        file = null
    }

    private fun reset(current: MediaRecorder) {
        current.release()
        recorder = null
        ticker?.cancel()
        ticker = null
        _elapsed.value = Duration.ZERO
    }
}
