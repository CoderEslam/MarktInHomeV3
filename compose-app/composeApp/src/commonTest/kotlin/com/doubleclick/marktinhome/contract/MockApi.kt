package com.doubleclick.marktinhome.contract

import com.doubleclick.data.SettingsManager
import com.doubleclick.data.createHttpClient
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.user.User
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf

/** What the server received: HTTP method, path under /api/v1/, raw (encoded) query and JSON body. */
data class Sent(val method: String, val path: String, val query: String, val body: String?)

/** A real client (only the engine is a mock) that answers every call with [status] and [json], recording each call in [sent]. */
class MockApi(status: HttpStatusCode = HttpStatusCode.OK, json: String = """{"status":"success","data":null,"message":""}""") {
    val sent = mutableListOf<Sent>()
    val client: HttpClient = createHttpClient(
        SettingsManager(MapSettings()).apply { saveSession("tok", User(id = 7, name = "Ana")) },
        MockEngine { request ->
            sent += Sent(
                method = request.method.value,
                path = request.url.encodedPath.removePrefix("/api/v1/"),
                query = request.url.encodedQuery,
                body = (request.body as? OutgoingContent.ByteArrayContent)?.bytes()?.decodeToString()
            )
            respond(json, status, headersOf(HttpHeaders.ContentType, "application/json"))
        }
    )
    val last: Sent get() = sent.last()
}

/** Runs [call] and returns every state it reported, in order. */
suspend fun <T> states(call: suspend ((RequestState<T>) -> Unit) -> Unit): List<RequestState<T>> {
    val seen = mutableListOf<RequestState<T>>()
    call { seen += it }
    return seen
}
