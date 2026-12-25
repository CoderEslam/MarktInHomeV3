package com.doubleclick.data.repo

import com.doubleclick.data.remote.AuthApiService
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.auth.AuthResponse
import com.doubleclick.domain.model.auth.ForgotPasswordRequest
import com.doubleclick.domain.model.auth.LoginRequest
import com.doubleclick.domain.model.auth.RegisterRequest
import com.doubleclick.domain.model.auth.ResetPasswordRequest
import com.doubleclick.domain.repo.AuthRepo

class AuthRepoImpl(private val apiService: AuthApiService) : AuthRepo {

    override suspend fun login(
        request: LoginRequest,
        response: (RequestState<ApiBaseResponse<AuthResponse>>) -> Unit
    ) = apiService.login(request, response)

    override suspend fun register(
        request: RegisterRequest,
        response: (RequestState<ApiBaseResponse<AuthResponse>>) -> Unit
    ) = apiService.register(request, response)

    override suspend fun logout(deviceToken: String?, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        apiService.logout(deviceToken, response)

    override suspend fun forgotPassword(
        request: ForgotPasswordRequest,
        response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit
    ) = apiService.forgotPassword(request, response)

    override suspend fun resetPassword(
        request: ResetPasswordRequest,
        response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit
    ) = apiService.resetPassword(request, response)
}
