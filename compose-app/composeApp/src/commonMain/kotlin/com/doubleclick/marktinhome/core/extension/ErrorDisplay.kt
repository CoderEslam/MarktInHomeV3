package com.doubleclick.marktinhome.core.extension

import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage

/** What a screen shows for a failed request: a general [message] and/or text under its fields. */
data class ErrorDisplay(
    val message: String = "",
    val fieldErrors: Map<String, String> = emptyMap()
)

/**
 * Splits a [RequestState.Error] for a form that shows [displayedFields]: the first 422 message of
 * each displayed field goes under that field. When the error has no field messages the general
 * message is kept; when it has some but none is for a displayed field (e.g. `email` on the reset
 * step), the first field message is shown as the general message so the user always gets feedback.
 * `null` means every field is displayed.
 */
fun RequestState.Error.toErrorDisplay(displayedFields: Set<String>? = null): ErrorDisplay {
    val first = fieldErrors.mapValues { (_, messages) -> messages.first() }
    if (first.isEmpty()) return ErrorDisplay(message = message)
    val shown = if (displayedFields == null) first else first.filterKeys { it in displayedFields }
    return if (shown.isEmpty()) {
        ErrorDisplay(message = ServerMessage.wrap(first.values.first()))
    } else {
        ErrorDisplay(fieldErrors = shown)
    }
}

/** String-resource key of the generic "something went wrong / check your connection" text. */
const val GENERIC_ERROR_KEY = "server_error_or_internet_connection_problem"

/**
 * The message a screen without form fields keeps for an error: backend text stays marked with
 * [ServerMessage]; a raw body or transport text becomes [GENERIC_ERROR_KEY], so the screen shows
 * the localized generic text through `getErrorMessage(isError = true)`.
 */
fun String.screenErrorKey(): String =
    if (ServerMessage.unwrap(this) != null) this else GENERIC_ERROR_KEY
