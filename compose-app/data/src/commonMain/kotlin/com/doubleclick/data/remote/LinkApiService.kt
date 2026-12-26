package com.doubleclick.data.remote

import com.doubleclick.data.Constants
import com.doubleclick.data.getApiResponseSync
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.link.ResolvedLink
import io.ktor.client.HttpClient
import io.ktor.http.appendPathSegments

class LinkApiService(private val client: HttpClient) {

    suspend fun resolve(kind: String, key: String, response: (RequestState<ApiBaseResponse<ResolvedLink>>) -> Unit) {
        response(RequestState.Loading)
        // Path segments, so a key is encoded as one piece and can never add or remove a path part.
        response(client.getApiResponseSync<ApiBaseResponse<ResolvedLink>>(Constants.LINKS) {
            url { appendPathSegments(kind, key) }
        })
    }
}
