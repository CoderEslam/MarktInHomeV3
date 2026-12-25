package com.doubleclick.marktinhome.ui.user.screens.chat.chat

import com.doubleclick.domain.model.chat.ContactCard
import com.doubleclick.domain.model.chat.Message
import com.doubleclick.domain.model.chat.MessageType
import com.doubleclick.marktinhome.core.image.PickedImage
import com.doubleclick.marktinhome.core.media.PickedFile

sealed interface ChatEvent {
    data class InputChanged(val text: String) : ChatEvent
    data object SendText : ChatEvent

    /** Uploads the photo, then sends it as an IMAGE message. */
    data class SendImage(val image: PickedImage) : ChatEvent

    /** Uploads [file], then sends it as [type]: VIDEO (MP4), VOICE (audio) or FILE (PDF, named by its file name). */
    data class SendFile(val file: PickedFile, val type: MessageType) : ChatEvent
    data class SendContact(val card: ContactCard) : ChatEvent
    data class SendLocation(val lat: Double, val lng: Double) : ChatEvent

    /**
     * Sends a failed bubble again, as the same message (same clientId): a failed upload is uploaded
     * again, a failed send of an uploaded file only sent again.
     */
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

    /** Shows a message (a string-resource key) from the screen: a picker or the recorder failed. */
    data class ShowMessage(val key: String) : ChatEvent
}
