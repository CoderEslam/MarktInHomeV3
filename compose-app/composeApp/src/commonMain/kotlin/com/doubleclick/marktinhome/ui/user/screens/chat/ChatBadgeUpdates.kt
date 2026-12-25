package com.doubleclick.marktinhome.ui.user.screens.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.chat.ChatSocketEvent
import com.doubleclick.domain.usecase.ChatUseCase
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import org.koin.compose.koinInject

/** Lets the Home messages badge reload: a new message, a conversation read, the socket back. */
internal object ChatBadgeUpdates {
    private val revision = MutableStateFlow(0)
    val changes = revision.asStateFlow()

    fun invalidate() {
        revision.update { it + 1 }
    }
}

/**
 * The number of conversations with unread messages, for the Home messages icon. It loads each time
 * the caller is shown (the Home tab) and reloads on every [ChatBadgeUpdates.invalidate], which the
 * live socket triggers on a message, a read and a reconnect.
 */
@Composable
internal fun rememberUnreadConversationCount(): Int {
    val chats = koinInject<ChatUseCase>()
    LaunchedEffect(chats) {
        chats.socketEvents.collect { event ->
            when (event) {
                is ChatSocketEvent.MessageReceived, is ChatSocketEvent.Read, ChatSocketEvent.Connected ->
                    ChatBadgeUpdates.invalidate()
                else -> Unit
            }
        }
    }
    val count by produceState(initialValue = 0, chats) {
        ChatBadgeUpdates.changes.collectLatest {
            val requestContext = currentCoroutineContext()
            chats.getUnreadCount { response ->
                requestContext.ensureActive()
                if (response is RequestState.Success) {
                    value = response.data.data?.conversations ?: 0
                }
            }
        }
    }
    return count
}
