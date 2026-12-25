package com.doubleclick.marktinhome.ui.user.screens.chat.chat

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import cafe.adriel.voyager.core.screen.Screen
import com.doubleclick.data.imageUrl
import com.doubleclick.domain.model.chat.Message
import com.doubleclick.domain.model.chat.MessageType
import com.doubleclick.marktinhome.core.image.ImagePicker
import com.doubleclick.marktinhome.core.image.rememberImagePicker
import com.doubleclick.marktinhome.core.media.AppPermission
import com.doubleclick.marktinhome.core.media.ExternalTarget
import com.doubleclick.marktinhome.core.media.MediaPicker
import com.doubleclick.marktinhome.core.media.PermissionRequest
import com.doubleclick.marktinhome.core.media.currentLocation
import com.doubleclick.marktinhome.core.media.hasPermission
import com.doubleclick.marktinhome.core.media.openExternal
import com.doubleclick.marktinhome.core.media.rememberContactPicker
import com.doubleclick.marktinhome.core.media.rememberPdfPicker
import com.doubleclick.marktinhome.core.media.rememberPermissionRequest
import com.doubleclick.marktinhome.core.media.rememberVideoPicker
import com.doubleclick.marktinhome.ui.user.screens.chat.chat.components.Attachment
import com.doubleclick.marktinhome.ui.user.screens.chat.media.ImageViewerScreen
import com.doubleclick.marktinhome.ui.user.screens.chat.media.VideoPlayerScreen
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * The chat screen's side of media: the attach sheet's pickers (each answer becomes a [ChatEvent]),
 * the location lookup, and opening a message's media in a screen ([onOpenScreen]) or another app.
 */
@Stable
class ChatMediaActions(
    private val onEvent: (ChatEvent) -> Unit,
    private val onOpenScreen: (Screen) -> Unit,
    private val scope: CoroutineScope,
    private val photo: ImagePicker,
    private val video: MediaPicker,
    private val pdf: MediaPicker,
    private val contact: MediaPicker,
    private val locationPermission: PermissionRequest
) {
    /** The attach sheet is open. */
    var attaching by mutableStateOf(false)

    /** Looking up where the device is, to send it. */
    var locating by mutableStateOf(false)
        private set

    fun attach(attachment: Attachment) = when (attachment) {
        Attachment.PHOTO -> photo.launch()
        Attachment.VIDEO -> video.launch()
        Attachment.PDF -> pdf.launch()
        Attachment.CONTACT -> contact.launch()
        Attachment.LOCATION -> if (hasPermission(AppPermission.LOCATION)) locate() else locationPermission.launch()
    }

    /** Sends where the device is now, once it is known (up to 15 s). */
    fun locate() {
        if (locating) return
        locating = true
        scope.launch {
            try {
                val point = currentLocation()
                onEvent(
                    if (point != null) ChatEvent.SendLocation(point.lat, point.lng)
                    else ChatEvent.ShowMessage("location_unavailable")
                )
            } finally {
                locating = false
            }
        }
    }

    /** A tap on a bubble: a photo or video opens full screen, a PDF or location in another app. */
    fun open(message: Message) {
        val media = message.mediaUrl
        when (message.type) {
            MessageType.IMAGE -> media?.let { onOpenScreen(ImageViewerScreen(it)) }
            MessageType.VIDEO -> media?.let { onOpenScreen(VideoPlayerScreen(it)) }
            MessageType.FILE -> imageUrl(media)?.let { external(ExternalTarget.Url(it)) }
            MessageType.LOCATION -> parseLocation(message.body)?.let { external(ExternalTarget.Geo(it.lat, it.lng)) }
            else -> Unit
        }
    }

    fun external(target: ExternalTarget) {
        if (!openExternal(target)) onEvent(ChatEvent.ShowMessage("chat_open_failed"))
    }
}

@Composable
fun rememberChatMedia(onEvent: (ChatEvent) -> Unit, onOpen: (Screen) -> Unit): ChatMediaActions {
    val latestEvent by rememberUpdatedState(onEvent)
    val latestOpen by rememberUpdatedState(onOpen)
    val send: (ChatEvent) -> Unit = { latestEvent(it) }
    val showMessage: (String) -> Unit = { latestEvent(ChatEvent.ShowMessage(it)) }
    val scope = rememberCoroutineScope()
    val photo = rememberImagePicker(onPicked = { send(ChatEvent.SendImage(it)) }, onFailed = showMessage)
    val video = rememberVideoPicker(onPicked = { send(ChatEvent.SendFile(it, MessageType.VIDEO)) }, onFailed = showMessage)
    val pdf = rememberPdfPicker(onPicked = { send(ChatEvent.SendFile(it, MessageType.FILE)) }, onFailed = showMessage)
    val contact = rememberContactPicker(onPicked = { send(ChatEvent.SendContact(it)) }, onFailed = showMessage)
    // Set below: the permission's answer goes to the actions it belongs to.
    var actions: ChatMediaActions? = null
    val locationPermission = rememberPermissionRequest(AppPermission.LOCATION) { granted ->
        if (granted) actions?.locate() else showMessage("chat_location_denied")
    }
    return remember(scope, photo, video, pdf, contact, locationPermission) {
        ChatMediaActions(send, { latestOpen(it) }, scope, photo, video, pdf, contact, locationPermission)
    }.also { actions = it }
}
