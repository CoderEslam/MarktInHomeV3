package com.doubleclick.marktinhome.core.media

import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.doubleclick.marktinhome.app.BaseApp
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

actual fun createMediaPlayer(): MediaPlayer = ExoMediaPlayer()

/** One ExoPlayer, made on the first [play] and freed by [release]; used on the main thread only. */
private class ExoMediaPlayer : MediaPlayer {
    private val context = BaseApp.applicationContext()
    private val scope = MainScope()
    private val _state = MutableStateFlow(PlaybackState())
    override val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private var player: ExoPlayer? = null
    private var ticker: Job? = null

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) startTicker() else stopTicker()
            publish()
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            // Back to the start once it has played to the end, ready to play again.
            if (playbackState == Player.STATE_ENDED) player?.run { pause(); seekTo(0) }
            publish()
        }

        override fun onPlayerError(error: PlaybackException) {
            stopTicker()
            _state.update { it.copy(isPlaying = false, positionMs = 0) }
        }
    }

    override fun play(url: String) {
        val current = player ?: ExoPlayer.Builder(context).build().also {
            it.addListener(listener)
            player = it
        }
        if (_state.value.url != url || current.playerError != null) {
            current.setMediaItem(MediaItem.fromUri(url))
            current.prepare()
            _state.value = PlaybackState(url = url)
        }
        current.play()
    }

    override fun pause() {
        player?.pause()
    }

    override fun release() {
        stopTicker()
        player?.run {
            removeListener(listener)
            release()
        }
        player = null
        _state.value = PlaybackState()
    }

    private fun publish() {
        val current = player ?: return
        _state.update {
            it.copy(
                isPlaying = current.isPlaying,
                positionMs = current.currentPosition.coerceAtLeast(0),
                durationMs = current.duration.takeIf { d -> d != C.TIME_UNSET && d > 0 } ?: it.durationMs
            )
        }
    }

    private fun startTicker() {
        if (ticker?.isActive == true) return
        ticker = scope.launch {
            while (isActive) {
                publish()
                delay(200)
            }
        }
    }

    private fun stopTicker() {
        ticker?.cancel()
        ticker = null
    }
}
