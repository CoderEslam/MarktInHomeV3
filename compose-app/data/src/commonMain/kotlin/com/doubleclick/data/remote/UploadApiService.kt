package com.doubleclick.data.remote

import com.doubleclick.data.Constants
import com.doubleclick.data.postMultipartApiResponseSync
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.upload.Upload
import io.ktor.client.HttpClient
import io.ktor.client.request.forms.formData
import io.ktor.http.Headers
import io.ktor.http.HttpHeaders

/** Uses the multipart client (`createHttpClientSendFile`), not the JSON one. */
class UploadApiService(private val client: HttpClient) {

    suspend fun upload(
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        response: (RequestState<ApiBaseResponse<Upload>>) -> Unit
    ) {
        response(RequestState.Loading)
        val parts = formData {
            append("file", bytes, Headers.build {
                append(HttpHeaders.ContentType, mimeType)
                append(HttpHeaders.ContentDisposition, "filename=\"$fileName\"")
            })
        }
        response(client.postMultipartApiResponseSync<ApiBaseResponse<Upload>>(Constants.UPLOADS, parts))
    }
}
