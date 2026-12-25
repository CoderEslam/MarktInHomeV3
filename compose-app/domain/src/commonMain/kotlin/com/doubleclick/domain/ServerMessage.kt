package com.doubleclick.domain

/**
 * Backend text written for the user, e.g. a 422's "The email has already been taken.", carried in
 * a [RequestState.Error] message. Other error messages are string-resource keys or raw bodies,
 * which the UI never shows as-is; a message marked here is shown word for word.
 */
object ServerMessage {
    private const val PREFIX = "server_message:"

    fun wrap(text: String): String = PREFIX + text

    /** The text to show, or null when [message] isn't a marked server message. */
    fun unwrap(message: String): String? =
        if (message.startsWith(PREFIX)) message.removePrefix(PREFIX) else null
}
