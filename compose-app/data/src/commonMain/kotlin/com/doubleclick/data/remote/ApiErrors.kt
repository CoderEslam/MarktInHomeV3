package com.doubleclick.data.remote

import com.doubleclick.data.json
import com.doubleclick.domain.ServerMessage
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

// Matches a key handled by String.getErrorMessage() (composeApp core/extension/String.kt) so network/timeout/serialization
// failures resolve to a generic, localized message instead of leaving the caller's
// RequestState stuck on Loading with no feedback at all.
@PublishedApi
internal const val GENERIC_ERROR_KEY = "server_error_or_internet_connection_problem"

/**
 * Reads a Laravel validation body, e.g.
 * `{"status":"error","data":{"errors":{"email":["The email has already been taken."]}},"message":"..."}`:
 * every field message on its own line (`errors` may also sit at the top level), else `message`.
 */
internal fun validationMessage(body: String): String? = runCatching {
    val root = json().parseToJsonElement(body).jsonObject
    val errors = (root["data"] as? JsonObject)?.get("errors") as? JsonObject
        ?: root["errors"] as? JsonObject
    val lines = errors?.values.orEmpty().flatMap { value ->
        when (value) {
            is JsonArray -> value.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            is JsonPrimitive -> listOfNotNull(value.contentOrNull)
            else -> emptyList()
        }
    }.map(String::trim).filter(String::isNotEmpty).distinct()
    lines.joinToString("\n").ifEmpty { (root["message"] as? JsonPrimitive)?.contentOrNull.orEmpty().trim() }
}.getOrNull()?.takeIf { it.isNotEmpty() }

/**
 * The parts of an error body the UI can show: the backend's `message` and its per-field
 * validation errors (`data.errors` or top-level `errors`, field path -> messages). Anything that
 * is not that JSON envelope (HTML error pages, empty bodies) gives (null, empty).
 */
fun errorDetails(body: String): Pair<String?, Map<String, List<String>>> = runCatching {
    val root = json().parseToJsonElement(body).jsonObject
    val message = (root["message"] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
    val errors = (root["data"] as? JsonObject)?.get("errors") as? JsonObject
        ?: root["errors"] as? JsonObject
    val fields = errors.orEmpty().mapValues { (_, value) ->
        when (value) {
            is JsonArray -> value.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim() }
            is JsonPrimitive -> listOfNotNull(value.contentOrNull?.trim())
            else -> emptyList()
        }.filter(String::isNotEmpty)
    }.filterValues { it.isNotEmpty() }
    message to fields
}.getOrDefault(null to emptyMap())


/**
 * The message an error body is reported with: a 422 gets its validation lines, any other status the
 * envelope's own `message` (e.g. a 409 "This order was already handled."), both marked with
 * [ServerMessage] so the UI shows them word for word. A body that is not that envelope (HTML, empty)
 * stays raw, and the UI replaces it with the generic text.
 */
fun errorBodyMessage(status: Int, raw: String): String {
    val text = if (status == 422) validationMessage(raw) else errorDetails(raw).first
    return text?.let(ServerMessage::wrap) ?: raw
}
