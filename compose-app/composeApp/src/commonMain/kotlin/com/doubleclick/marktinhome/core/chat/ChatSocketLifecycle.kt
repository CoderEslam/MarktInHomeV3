package com.doubleclick.marktinhome.core.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.doubleclick.data.ChatSocket
import org.koin.compose.koinInject

/**
 * Keeps the live chat socket open while the app is in the foreground: it connects on ON_START and closes
 * on ON_STOP, and when this leaves the composition (logout, expired session). Place once, inside the
 * signed-in part of the app root.
 */
@Composable
fun ChatSocketLifecycle() {
    val chatSocket = koinInject<ChatSocket>()
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, chatSocket) {
        // Added while already started, the observer is sent ON_START at once.
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> chatSocket.start()
                Lifecycle.Event.ON_STOP -> chatSocket.stop()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            chatSocket.stop()
        }
    }
}
