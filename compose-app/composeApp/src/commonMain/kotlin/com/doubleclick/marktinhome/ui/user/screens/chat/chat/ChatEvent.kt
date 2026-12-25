package com.doubleclick.marktinhome.ui.user.screens.chat.chat

import com.doubleclick.domain.model.chat.Message

sealed interface ChatEvent {
    data class InputChanged(val text: String) : ChatEvent
    data object SendText : ChatEvent

    /** Sends a failed bubble again, as the same message (same clientId). */
    data class Retry(val localKey: String) : ChatEvent

    /** The next older page (also retries a failed one). */
    data object LoadOlder : ChatEvent
    data class ReplyTo(val message: Message) : ChatEvent
    data object CancelReply : ChatEvent

    /** Deletes my own message (the screen has asked "are you sure?" already). */
    data class Delete(val messageId: Long) : ChatEvent

    /** The chat is on screen (and the app in the foreground). */
    data object Opened : ChatEvent

    /** The chat left the screen, or the app went to the background. */
    data object Closed : ChatEvent

    /** Loads the chat again after it failed to load. */
    data object Reload : ChatEvent
    data object ClearMessage : ChatEvent
}
