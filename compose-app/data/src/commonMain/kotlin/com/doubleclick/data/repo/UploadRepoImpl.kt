package com.doubleclick.data.repo

import com.doubleclick.data.remote.UploadApiService
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.upload.Upload
import com.doubleclick.domain.repo.UploadRepo

class UploadRepoImpl(private val apiService: UploadApiService) : UploadRepo {

    override suspend fun upload(
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        response: (RequestState<ApiBaseResponse<Upload>>) -> Unit
    ) = apiService.upload(bytes, fileName, mimeType, response)
}
