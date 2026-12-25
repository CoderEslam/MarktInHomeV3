package com.doubleclick.data.remote

import com.doubleclick.data.json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

// Matches a key handled by String.getErrorMessage() so network/timeout/serialization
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
