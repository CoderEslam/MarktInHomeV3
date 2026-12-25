package com.doubleclick.marktinhome.ui.user.screens.chat.media

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.data.imageUrl
import com.doubleclick.marktinhome.core.media.VideoPlayer
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.media_close
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import org.jetbrains.compose.resources.stringResource

/** A chat video full screen, playing from the start; [url] is the message's media URL. */
class VideoPlayerScreen(val url: String) : Screen {

    // Its own key per copy (stored, so it survives the saved state): the same screen open in two
    // tabs, or twice in one, must not share its models.
    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        Box(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
            imageUrl(url)?.let { VideoPlayer(it, Modifier.fillMaxSize()) }
            MediaCloseButton(onClick = { navigator.pop() })
        }
    }
}

/** Top start, white on the black of a media screen. */
@Composable
internal fun BoxScope.MediaCloseButton(onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.align(Alignment.TopStart).padding(Dimens.spaceSm)) {
        Icon(AppIcons.Close, contentDescription = stringResource(Res.string.media_close), tint = Color.White)
    }
}
