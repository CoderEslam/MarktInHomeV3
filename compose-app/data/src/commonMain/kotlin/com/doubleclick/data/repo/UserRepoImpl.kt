package com.doubleclick.data.repo

import com.doubleclick.data.remote.UserApiService
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.device.DeviceRequest
import com.doubleclick.domain.model.user.UpdateMeRequest
import com.doubleclick.domain.model.user.User
import com.doubleclick.domain.repo.UserRepo

class UserRepoImpl(private val apiService: UserApiService) : UserRepo {

    override suspend fun getMe(response: (RequestState<ApiBaseResponse<User>>) -> Unit) =
        apiService.getMe(response)

    override suspend fun updateMe(request: UpdateMeRequest, response: (RequestState<ApiBaseResponse<User>>) -> Unit) =
        apiService.updateMe(request, response)

    override suspend fun registerDevice(request: DeviceRequest, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        apiService.registerDevice(request, response)
}
