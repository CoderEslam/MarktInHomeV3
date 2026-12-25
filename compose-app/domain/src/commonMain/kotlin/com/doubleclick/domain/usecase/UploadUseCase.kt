package com.doubleclick.domain.usecase

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.upload.Upload
import com.doubleclick.domain.repo.UploadRepo

class UploadUseCase(private val repo: UploadRepo) {

    suspend fun upload(
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        response: (RequestState<ApiBaseResponse<Upload>>) -> Unit
    ) = repo.upload(bytes, fileName, mimeType, response)
}
