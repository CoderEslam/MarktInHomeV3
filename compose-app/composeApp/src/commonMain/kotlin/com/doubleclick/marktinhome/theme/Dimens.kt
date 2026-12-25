package com.doubleclick.marktinhome.theme

import androidx.compose.ui.unit.dp

/**
 * Layout tokens. ResturantKMP derives these from window size classes and the `sdp` scale; this app
 * is phone-first, so they are plain `dp` constants.
 */
object Dimens {
    val spaceXs = 4.dp
    val spaceSm = 8.dp
    val spaceMd = 12.dp
    val spaceLg = 16.dp
    val spaceXl = 24.dp

    /** Horizontal gutter between the window edge and page content. */
    val screenPadding = 16.dp

    /** Card / sheet corner radius. */
    val cornerRadius = 14.dp

    /** Cap for forms and single-column inputs. */
    val formMaxWidth = 600.dp

    val buttonHeight = 52.dp
}
