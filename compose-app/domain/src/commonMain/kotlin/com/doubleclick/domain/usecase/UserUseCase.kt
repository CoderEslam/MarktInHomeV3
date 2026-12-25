package com.doubleclick.domain.usecase

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.device.DeviceRequest
import com.doubleclick.domain.model.user.UpdateMeRequest
import com.doubleclick.domain.model.user.User
import com.doubleclick.domain.repo.UserRepo

class UserUseCase(private val repo: UserRepo) {

    suspend fun getMe(response: (RequestState<ApiBaseResponse<User>>) -> Unit) = repo.getMe(response)

    suspend fun updateMe(request: UpdateMeRequest, response: (RequestState<ApiBaseResponse<User>>) -> Unit) =
        repo.updateMe(request, response)

    suspend fun registerDevice(request: DeviceRequest, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        repo.registerDevice(request, response)
}
