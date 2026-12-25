package com.doubleclick.marktinhome.core.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.StateFlow

/** What the [MediaPlayer] has loaded ([url], null when nothing) and how far it is, in milliseconds. */
data class PlaybackState(
    val url: String? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0
) {
    fun isOf(url: String?): Boolean = url != null && this.url == url
}

/**
 * One player for a screen's sounds (the chat's voice messages): playing a URL stops whatever played
 * before, so only one plays at a time. Android: a media3 ExoPlayer, made on the first [play].
 */
interface MediaPlayer {
    val state: StateFlow<PlaybackState>

    /** Plays [url] (a full URL), from where it was paused when it is the one loaded. */
    fun play(url: String)

    fun pause()

    /** Frees the player; a later [play] makes a new one. */
    fun release()
}

/** The platform's [MediaPlayer]. */
expect fun createMediaPlayer(): MediaPlayer

/** A [MediaPlayer] for this screen, released when the screen leaves. */
@Composable
fun rememberMediaPlayer(): MediaPlayer {
    val player = remember { createMediaPlayer() }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    return player
}
