package com.doubleclick.marktinhome.ui.user.screens.chat.media

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.message_preview_photo
import com.doubleclick.marktinhome.ui.components.RemoteImage
import org.jetbrains.compose.resources.stringResource

/** A chat photo full screen, on black; [url] is the message's media URL (a backend path or full URL). */
class ImageViewerScreen(val url: String) : Screen {

    // Its own key per copy (stored, so it survives the saved state): the same screen open in two
    // tabs, or twice in one, must not share its models.
    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        Box(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
            RemoteImage(
                url = url,
                contentDescription = stringResource(Res.string.message_preview_photo),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            MediaCloseButton(onClick = { navigator.pop() })
        }
    }
}
