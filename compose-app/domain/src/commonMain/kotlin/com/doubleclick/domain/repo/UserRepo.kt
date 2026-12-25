package com.doubleclick.domain.repo

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.user.UpdateMeRequest
import com.doubleclick.domain.model.user.User

interface UserRepo {
    suspend fun getMe(response: (RequestState<ApiBaseResponse<User>>) -> Unit)

    /** `PUT me` replaces the whole editable profile. */
    suspend fun updateMe(request: UpdateMeRequest, response: (RequestState<ApiBaseResponse<User>>) -> Unit)
}
