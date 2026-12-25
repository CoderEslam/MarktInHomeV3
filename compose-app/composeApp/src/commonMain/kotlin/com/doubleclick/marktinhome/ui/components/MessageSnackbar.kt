package com.doubleclick.marktinhome.ui.components

import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

/**
 * Shows [message] (a `state.message`) as a snackbar, then calls [onShown] so the ViewModel can
 * clear it. Place it in a screen's `Scaffold` as the `snackbarHost`, or at the bottom of a Box.
 */
@Composable
fun MessageSnackbar(
    message: String?,
    onShown: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hostState = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        if (!message.isNullOrBlank()) {
            hostState.showSnackbar(message)
            onShown()
        }
    }
    SnackbarHost(hostState, modifier)
}
