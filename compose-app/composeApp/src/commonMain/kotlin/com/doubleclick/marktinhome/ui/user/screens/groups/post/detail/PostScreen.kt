package com.doubleclick.marktinhome.ui.user.screens.groups.post.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.post_comments_soon
import com.doubleclick.marktinhome.generated.resources.post_title
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.EmptyView
import org.jetbrains.compose.resources.stringResource

/** One post with its comments, [postId] being its numeric id. A placeholder until the post page is built. */
class PostScreen(val postId: Long) : Screen {

    // Its own key per copy (stored, so it survives the saved state): the same screen open in two
    // tabs, or twice in one, must not share its models.
    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        Column(Modifier.fillMaxSize()) {
            AppTopBar(title = stringResource(Res.string.post_title), onBack = { navigator.pop() })
            EmptyView(message = stringResource(Res.string.post_comments_soon))
        }
    }
}
