package com.doubleclick.marktinhome.ui.user.screens.chat.chat

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.domain.model.chat.Message
import com.doubleclick.domain.model.chat.MessageType
import com.doubleclick.marktinhome.core.media.ExternalTarget
import com.doubleclick.marktinhome.core.media.rememberMediaPlayer
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.chat_empty
import com.doubleclick.marktinhome.generated.resources.chat_title
import com.doubleclick.marktinhome.generated.resources.chat_you
import com.doubleclick.marktinhome.plainTextClipEntry
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.EmptyView
import com.doubleclick.marktinhome.ui.components.ErrorView
import com.doubleclick.marktinhome.ui.components.LoadMoreWhenNearEnd
import com.doubleclick.marktinhome.ui.components.LoadingView
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.components.PagingFooter
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.components.AttachSheet
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.components.ChatHeader
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.components.ChatInput
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.components.DateDivider
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.components.DeleteMessageDialog
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.components.LocatingBar
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.components.MessageBubble
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.components.ReplyBar
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.components.chatDay
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import org.koin.core.parameter.parametersOf

/** The chat with [userId] (the other person): the messages, newest at the bottom, and the input. */
class ChatScreen(val userId: Long) : Screen {

    // Its own key per copy (stored, so it survives the saved state): the same chat open in two tabs,
    // or over another chat, must not share its models. A notification finds an open chat by [userId].
    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<ChatViewModel> { parametersOf(userId) }
        val state by viewModel.state.collectAsState()
        val listState = rememberLazyListState()
        val clipboard = LocalClipboard.current
        val scope = rememberCoroutineScope()
        var deleting by remember { mutableStateOf<Message?>(null) }
        val player = rememberMediaPlayer()
        val playback by player.state.collectAsState()
        val media = rememberChatMedia(
            onEvent = viewModel::onEvent,
            onOpen = { screen ->
                // The voice message stops: one thing plays at a time.
                player.pause()
                navigator.push(screen)
            }
        )

        ChatOpenEffect(
            onOpened = { viewModel.onEvent(ChatEvent.Opened) },
            onClosed = {
                // In the background (or gone): the voice message stops too.
                player.pause()
                viewModel.onEvent(ChatEvent.Closed)
            }
        )
        // The list is reversed, so its end is the top: older messages load as it comes into view.
        LoadMoreWhenNearEnd(
            listState,
            enabled = state.hasMore && !state.isLoading && !state.isLoadingOlder && state.loadOlderError.isEmpty()
        ) { viewModel.onEvent(ChatEvent.LoadOlder) }
        // A new message at the bottom stays in view while reading the newest, and always when it is mine.
        val newest = state.items.lastOrNull()
        LaunchedEffect(newest?.localKey) {
            if (newest != null && (listState.firstVisibleItemIndex <= 1 || state.isMine(newest.message))) {
                listState.animateScrollToItem(0)
            }
        }

        val rows = remember(state.items) { chatRows(state.items) }
        val you = stringResource(Res.string.chat_you)
        val peerName = state.peer?.name ?: stringResource(Res.string.chat_title)
        fun authorOf(senderId: Long) = if (senderId == state.myId) you else peerName

        Column(Modifier.fillMaxSize().imePadding()) {
            ChatHeader(peer = state.peer, peerTyping = state.peerTyping, onBack = { navigator.pop() })
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.error.isNotEmpty() -> ErrorView(
                        message = state.error.getErrorMessage(isError = true),
                        onRetry = { viewModel.onEvent(ChatEvent.Reload) }
                    )

                    state.isLoading && state.items.isEmpty() -> LoadingView()

                    state.items.isEmpty() -> EmptyView(message = stringResource(Res.string.chat_empty))

                    else -> LazyColumn(
                        state = listState,
                        reverseLayout = true,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = Dimens.spaceSm)
                    ) {
                        items(rows, key = { it.key }) { row ->
                            when (row) {
                                is ChatRow.Day -> DateDivider(row.day)
                                is ChatRow.Bubble -> {
                                    val message = row.item.message
                                    MessageBubble(
                                        item = row.item,
                                        isMine = state.isMine(message),
                                        seen = state.isSeen(message),
                                        quotedAuthor = message.replyTo?.let { authorOf(it.senderId) }.orEmpty(),
                                        onReply = { viewModel.onEvent(ChatEvent.ReplyTo(message)) },
                                        onCopy = {
                                            scope.launch { clipboard.setClipEntry(plainTextClipEntry(message.body.orEmpty())) }
                                        },
                                        onDelete = { deleting = message },
                                        onRetry = { viewModel.onEvent(ChatEvent.Retry(row.item.localKey)) },
                                        playback = playback,
                                        onPlayVoice = player::play,
                                        onPauseVoice = player::pause,
                                        onOpen = media::open,
                                        onCall = { media.external(ExternalTarget.Dial(it)) }
                                    )
                                }
                            }
                        }
                        if (state.isLoadingOlder || state.loadOlderError.isNotEmpty()) {
                            item(key = "older") {
                                PagingFooter(
                                    shown = state.items.size,
                                    total = 0,
                                    isLoadingMore = state.isLoadingOlder,
                                    loadMoreError = state.loadOlderError.takeIf { it.isNotEmpty() }
                                        ?.getErrorMessage(isError = true).orEmpty(),
                                    onRetry = { viewModel.onEvent(ChatEvent.LoadOlder) }
                                )
                            }
                        }
                    }
                }
                MessageSnackbar(
                    message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                    onShown = { viewModel.onEvent(ChatEvent.ClearMessage) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
            state.replyTo?.let { replyTo ->
                ReplyBar(
                    replyTo = replyTo,
                    authorName = authorOf(replyTo.senderId),
                    onCancel = { viewModel.onEvent(ChatEvent.CancelReply) }
                )
            }
            if (media.locating) LocatingBar()
            ChatInput(
                value = state.input,
                onValueChange = { viewModel.onEvent(ChatEvent.InputChanged(it)) },
                onSend = { viewModel.onEvent(ChatEvent.SendText) },
                onAttach = { media.attaching = true },
                onVoice = { viewModel.onEvent(ChatEvent.SendFile(it, MessageType.VOICE)) },
                onMessage = { viewModel.onEvent(ChatEvent.ShowMessage(it)) },
                // One thing at a time: a voice message playing stops for the recording.
                onRecordingStarted = player::pause,
                // The first load failed: what is sent would be hidden behind the error until Retry.
                enabled = state.error.isEmpty()
            )
        }

        if (media.attaching) {
            AttachSheet(onPick = media::attach, onDismiss = { media.attaching = false })
        }

        deleting?.let { message ->
            DeleteMessageDialog(
                onConfirm = {
                    viewModel.onEvent(ChatEvent.Delete(message.id))
                    deleting = null
                },
                onDismiss = { deleting = null }
            )
        }
    }
}

/**
 * Opened while the chat is on screen with the app in the foreground, Closed when the app goes to the
 * background or the chat leaves the screen (the same lifecycle as `ChatSocketLifecycle`).
 */
@Composable
private fun ChatOpenEffect(onOpened: () -> Unit, onClosed: () -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        // Added while already started, the observer is sent ON_START at once.
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> onOpened()
                Lifecycle.Event.ON_STOP -> onClosed()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            onClosed()
        }
    }
}

/** A row of the reversed list: a bubble, or the day above that day's bubbles. */
private sealed interface ChatRow {
    val key: String

    data class Bubble(val item: ChatMessageUi) : ChatRow {
        override val key get() = item.localKey
    }

    data class Day(val day: LocalDate, val firstKey: String) : ChatRow {
        override val key get() = "day:$firstKey"
    }
}

/** The bubbles newest first (the list is reversed), each day's divider after its oldest bubble. */
private fun chatRows(items: List<ChatMessageUi>): List<ChatRow> {
    val rows = ArrayList<ChatRow>(items.size + 8)
    val newestFirst = items.asReversed()
    newestFirst.forEachIndexed { index, item ->
        rows += ChatRow.Bubble(item)
        val day = chatDay(item.message.createdAt) ?: return@forEachIndexed
        val older = newestFirst.getOrNull(index + 1)?.let { chatDay(it.message.createdAt) }
        if (older != day) rows += ChatRow.Day(day, item.localKey)
    }
    return rows
}
