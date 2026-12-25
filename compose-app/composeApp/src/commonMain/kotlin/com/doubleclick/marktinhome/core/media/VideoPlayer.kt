package com.doubleclick.marktinhome.core.media

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Plays the video at [url] (a full URL) with the platform's controls, from the start, and frees the
 * player when it leaves the screen. Android: a media3 ExoPlayer in a `PlayerView`.
 */
@Composable
expect fun VideoPlayer(url: String, modifier: Modifier = Modifier)
