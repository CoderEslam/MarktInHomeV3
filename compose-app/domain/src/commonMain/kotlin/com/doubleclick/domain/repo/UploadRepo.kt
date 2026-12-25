package com.doubleclick.domain.repo

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.upload.Upload

interface UploadRepo {
    /** Sends one image as the multipart part `file` (jpeg, png or webp, up to 10 MB). */
    suspend fun upload(
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        response: (RequestState<ApiBaseResponse<Upload>>) -> Unit
    )
}
