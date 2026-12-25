package com.doubleclick.data

import com.doubleclick.data.remote.GENERIC_ERROR_KEY
import com.doubleclick.data.remote.errorDetails
import com.doubleclick.data.remote.errorBodyMessage
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.delete
import io.ktor.client.request.forms.MultiPartFormDataContent
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.content.PartData
import io.ktor.http.isSuccess
import kotlin.coroutines.cancellation.CancellationException

/**
 * No usable HTTP response (connection refused, DNS, CORS, timeout): the same [GENERIC_ERROR_KEY] as
 * always, with [StatusCode.RequestTimeout] when the client gave up waiting, so a UI can say "took
 * too long" (the request may still have been applied) instead of "can't reach the server".
 */
@PublishedApi
internal fun transportError(e: Throwable): RequestState.Error =
    RequestState.Error(GENERIC_ERROR_KEY, if (e.isTimeout()) StatusCode.RequestTimeout else StatusCode.Unknown)

private fun Throwable.isTimeout(): Boolean =
    this is io.ktor.client.plugins.HttpRequestTimeoutException ||
        this::class.simpleName.orEmpty().contains("Timeout") ||
        (cause?.let { it !== this && it.isTimeout() } ?: false)

@PublishedApi
internal fun HttpResponse.getStatusCode(): StatusCode =
    StatusCode.entries.find { it.code == status.value } ?: StatusCode.Unknown

/**
 * Builds the user-facing message for a non-2xx response. The backend's message (a 422's
 * validation text, or the envelope `message` of any other error) is meant for the user, so it is marked with [ServerMessage]; other errors keep the raw
 * body for the caller (UI will replace it with [GENERIC_ERROR_KEY] when it can't be shown).
 */
@PublishedApi
internal suspend fun HttpResponse.toErrorMessage(): String = toError().message

/** [toErrorMessage] plus the backend's own message and per-field errors, read from one body. */
@PublishedApi
internal suspend fun HttpResponse.toError(): RequestState.Error {
    val raw = runCatching { bodyAsText() }.getOrDefault("")
    val message = errorBodyMessage(status.value, raw)
    val (server, fields) = errorDetails(raw)
    return RequestState.Error(message, getStatusCode(), fields, server)
}

suspend inline fun <reified Body, reified Response> HttpClient.postApiResponseSync(
    urlString: String,
    body: Body? = null,
    block: HttpRequestBuilder.() -> Unit = {},
): RequestState<Response> = try {
    val response: HttpResponse = post(urlString) {
        block()
        body?.let { setBody(it) }
    }
    if (response.status.isSuccess()) {
        try {
            RequestState.Success(response.body())
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            RequestState.Error("Failed to parse response: ${e.message}", response.getStatusCode())
        }
    } else {
        response.toError()
    }
} catch (e: Exception) {
    if (e is CancellationException) throw e
    transportError(e)
}

suspend inline fun <reified Response> HttpClient.postApiResponseSync(
    urlString: String,
    block: HttpRequestBuilder.() -> Unit = {},
): RequestState<Response> = try {
    val response: HttpResponse = post(urlString) { block() }
    if (response.status.isSuccess()) {
        try {
            RequestState.Success(response.body())
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            RequestState.Error("Failed to parse response: ${e.message}", response.getStatusCode())
        }
    } else {
        response.toError()
    }
} catch (e: Exception) {
    if (e is CancellationException) throw e
    transportError(e)
}

suspend inline fun <reified Response> HttpClient.getApiResponseSync(
    urlString: String,
    block: HttpRequestBuilder.() -> Unit = {},
): RequestState<Response> = try {
    val response: HttpResponse = get(urlString) { block() }
    if (response.status.isSuccess()) {
        try {
            RequestState.Success(response.body())
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            RequestState.Error("Failed to parse response: ${e.message}", response.getStatusCode())
        }
    } else {
        response.toError()
    }
} catch (e: Exception) {
    if (e is CancellationException) throw e
    transportError(e)
}

suspend inline fun <reified Response> HttpClient.deleteApiResponseSync(
    urlString: String,
    block: HttpRequestBuilder.() -> Unit = {},
): RequestState<Response> = try {
    val response: HttpResponse = delete(urlString) { block() }
    if (response.status.isSuccess()) {
        try {
            RequestState.Success(response.body())
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            RequestState.Error("Failed to parse response: ${e.message}", response.getStatusCode())
        }
    } else {
        response.toError()
    }
} catch (e: Exception) {
    if (e is CancellationException) throw e
    transportError(e)
}

suspend inline fun <reified Body, reified Response> HttpClient.putApiResponseSync(
    urlString: String,
    body: Body,
    block: HttpRequestBuilder.() -> Unit = {},
): RequestState<Response> = try {
    val response: HttpResponse = put(urlString) {
        setBody(body)
        block()
    }
    if (response.status.isSuccess()) {
        try {
            RequestState.Success(response.body())
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            RequestState.Error("Failed to parse response: ${e.message}", response.getStatusCode())
        }
    } else {
        response.toError()
    }
} catch (e: Exception) {
    if (e is CancellationException) throw e
    transportError(e)
}

suspend inline fun <reified Response> HttpClient.putApiResponseSync(
    urlString: String,
    block: HttpRequestBuilder.() -> Unit = {},
): RequestState<Response> = try {
    val response: HttpResponse = put(urlString) { block() }
    if (response.status.isSuccess()) {
        try {
            RequestState.Success(response.body())
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            RequestState.Error("Failed to parse response: ${e.message}", response.getStatusCode())
        }
    } else {
        response.toError()
    }
} catch (e: Exception) {
    if (e is CancellationException) throw e
    transportError(e)
}

/** Multipart upload (use with [createHttpClientSendFile]): `formData(...)` parts in, the JSON answer out. */
suspend inline fun <reified Response> HttpClient.postMultipartApiResponseSync(
    urlString: String,
    parts: List<PartData>,
    block: HttpRequestBuilder.() -> Unit = {},
): RequestState<Response> = try {
    val response: HttpResponse = post(urlString) {
        block()
        setBody(MultiPartFormDataContent(parts))
    }
    if (response.status.isSuccess()) {
        try {
            RequestState.Success(response.body())
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            RequestState.Error("Failed to parse response: ${e.message}", response.getStatusCode())
        }
    } else {
        response.toError()
    }
} catch (e: Exception) {
    if (e is CancellationException) throw e
    transportError(e)
}
