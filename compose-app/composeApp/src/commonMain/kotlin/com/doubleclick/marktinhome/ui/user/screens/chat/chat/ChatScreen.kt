package com.doubleclick.marktinhome.ui.user.screens.chat.chat

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.chat_coming_soon
import com.doubleclick.marktinhome.generated.resources.chat_title
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.EmptyView
import org.jetbrains.compose.resources.stringResource

/** The chat with [userId] (the other person). A placeholder until the chat itself is built. */
class ChatScreen(val userId: Long) : Screen {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        Column(Modifier.fillMaxSize()) {
            AppTopBar(title = stringResource(Res.string.chat_title), onBack = { navigator.pop() })
            EmptyView(message = stringResource(Res.string.chat_coming_soon))
        }
    }
}
