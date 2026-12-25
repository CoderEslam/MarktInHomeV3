package com.doubleclick.data.remote

import com.doubleclick.data.Constants
import com.doubleclick.data.getApiResponseSync
import com.doubleclick.data.postApiResponseSync
import com.doubleclick.data.putApiResponseSync
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.device.DeviceRequest
import com.doubleclick.domain.model.user.UpdateMeRequest
import com.doubleclick.domain.model.user.User
import io.ktor.client.HttpClient

class UserApiService(private val client: HttpClient) {

    suspend fun getMe(response: (RequestState<ApiBaseResponse<User>>) -> Unit) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiBaseResponse<User>>(Constants.ME))
    }

    suspend fun updateMe(request: UpdateMeRequest, response: (RequestState<ApiBaseResponse<User>>) -> Unit) {
        response(RequestState.Loading)
        response(client.putApiResponseSync<UpdateMeRequest, ApiBaseResponse<User>>(Constants.ME, request))
    }

    suspend fun registerDevice(request: DeviceRequest, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        response(RequestState.Loading)
        response(client.postApiResponseSync<DeviceRequest, ApiBaseResponse<Unit?>>(Constants.DEVICES, request))
    }
}
