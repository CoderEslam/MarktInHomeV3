package com.doubleclick.domain.usecase

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.auth.AuthResponse
import com.doubleclick.domain.model.auth.ForgotPasswordRequest
import com.doubleclick.domain.model.auth.LoginRequest
import com.doubleclick.domain.model.auth.RegisterRequest
import com.doubleclick.domain.model.auth.ResetPasswordRequest
import com.doubleclick.domain.repo.AuthRepo

class AuthUseCase(private val repo: AuthRepo) {

    suspend fun login(request: LoginRequest, response: (RequestState<ApiBaseResponse<AuthResponse>>) -> Unit) =
        repo.login(request, response)

    suspend fun register(request: RegisterRequest, response: (RequestState<ApiBaseResponse<AuthResponse>>) -> Unit) =
        repo.register(request, response)

    suspend fun logout(deviceToken: String?, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        repo.logout(deviceToken, response)

    suspend fun forgotPassword(request: ForgotPasswordRequest, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        repo.forgotPassword(request, response)

    suspend fun resetPassword(request: ResetPasswordRequest, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        repo.resetPassword(request, response)
}
