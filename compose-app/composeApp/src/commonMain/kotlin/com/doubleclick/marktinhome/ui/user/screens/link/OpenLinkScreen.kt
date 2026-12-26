package com.doubleclick.marktinhome.ui.user.screens.link

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey

/**
 * Resolves an old Firebase [linkKey] of the given [kind] (`user|product|group|post`) and replaces itself
 * with the screen it points at. The key is named [linkKey] because `key` is Voyager's own screen key.
 * Placeholder for now: the state, the view model and the real content come with the resolver.
 */
class OpenLinkScreen(val kind: String, val linkKey: String) : Screen {

    // Its own key per copy (stored, so it survives the saved state), like the other screens.
    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        Box(Modifier.fillMaxSize())
    }
}
