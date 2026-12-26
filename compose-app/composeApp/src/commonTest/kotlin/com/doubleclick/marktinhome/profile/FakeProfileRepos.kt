package com.doubleclick.marktinhome.profile

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.device.DeviceRequest
import com.doubleclick.domain.model.upload.Upload
import com.doubleclick.domain.model.user.UpdateMeRequest
import com.doubleclick.domain.model.user.User
import com.doubleclick.domain.repo.UploadRepo
import com.doubleclick.domain.repo.UserRepo
import kotlinx.coroutines.CompletableDeferred

/** Answers `PUT me` with the preset result, or by echoing the request back as the saved user. */
class FakeUserRepo : UserRepo {
    var updateResult: RequestState<ApiBaseResponse<User>>? = null
    val updates = mutableListOf<UpdateMeRequest>()
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun getMe(response: (RequestState<ApiBaseResponse<User>>) -> Unit) {
        response(RequestState.Loading)
        response(RequestState.Success(ApiBaseResponse(data = User(id = 1))))
    }

    override suspend fun updateMe(request: UpdateMeRequest, response: (RequestState<ApiBaseResponse<User>>) -> Unit) {
        updates += request
        response(RequestState.Loading)
        gate?.await()
        response(
            updateResult ?: RequestState.Success(
                ApiBaseResponse(
                    data = User(
                        id = 7, name = request.name, email = "a@b.c",
                        phone = request.phone, address = request.address, imageUrl = request.imageUrl
                    )
                )
            )
        )
    }

    val devices = mutableListOf<DeviceRequest>()

    override suspend fun registerDevice(request: DeviceRequest, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        devices += request
        response(RequestState.Loading)
        response(RequestState.Success(ApiBaseResponse()))
    }
}

class FakeUploadRepo : UploadRepo {
    var result: RequestState<ApiBaseResponse<Upload>> =
        RequestState.Success(ApiBaseResponse(data = Upload(id = 3, url = "/files/2026/12/a.png", contentType = "image/png")))
    /** The answer to each upload by file name; [result] unless set. */
    var resultFor: (fileName: String) -> RequestState<ApiBaseResponse<Upload>> = { result }
    val uploads = mutableListOf<Triple<Int, String, String>>()
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun upload(
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        response: (RequestState<ApiBaseResponse<Upload>>) -> Unit
    ) {
        uploads += Triple(bytes.size, fileName, mimeType)
        response(RequestState.Loading)
        gate?.await()
        response(resultFor(fileName))
    }
}
