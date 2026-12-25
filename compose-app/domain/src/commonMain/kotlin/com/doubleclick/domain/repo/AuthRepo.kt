package com.doubleclick.domain.repo

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.auth.AuthResponse
import com.doubleclick.domain.model.auth.ForgotPasswordRequest
import com.doubleclick.domain.model.auth.LoginRequest
import com.doubleclick.domain.model.auth.RegisterRequest
import com.doubleclick.domain.model.auth.ResetPasswordRequest

interface AuthRepo {
    suspend fun login(request: LoginRequest, response: (RequestState<ApiBaseResponse<AuthResponse>>) -> Unit)

    suspend fun register(request: RegisterRequest, response: (RequestState<ApiBaseResponse<AuthResponse>>) -> Unit)

    /** [deviceToken]: this device's push token, removed with the session (null: none). */
    suspend fun logout(deviceToken: String?, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit)

    suspend fun forgotPassword(request: ForgotPasswordRequest, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit)

    suspend fun resetPassword(request: ResetPasswordRequest, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit)
}
