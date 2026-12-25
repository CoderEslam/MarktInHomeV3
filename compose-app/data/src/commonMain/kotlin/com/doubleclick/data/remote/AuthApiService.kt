package com.doubleclick.data.remote

import com.doubleclick.data.Constants
import com.doubleclick.data.postApiResponseSync
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.auth.AuthResponse
import com.doubleclick.domain.model.auth.ForgotPasswordRequest
import com.doubleclick.domain.model.auth.LoginRequest
import com.doubleclick.domain.model.auth.LogoutRequest
import com.doubleclick.domain.model.auth.RegisterRequest
import com.doubleclick.domain.model.auth.ResetPasswordRequest
import io.ktor.client.HttpClient

class AuthApiService(private val client: HttpClient) {

    suspend fun login(
        request: LoginRequest,
        response: (RequestState<ApiBaseResponse<AuthResponse>>) -> Unit
    ) {
        response(RequestState.Loading)
        response(client.postApiResponseSync<LoginRequest, ApiBaseResponse<AuthResponse>>(Constants.LOGIN, request))
    }

    suspend fun register(
        request: RegisterRequest,
        response: (RequestState<ApiBaseResponse<AuthResponse>>) -> Unit
    ) {
        response(RequestState.Loading)
        response(client.postApiResponseSync<RegisterRequest, ApiBaseResponse<AuthResponse>>(Constants.REGISTER, request))
    }

    suspend fun logout(deviceToken: String?, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        response(RequestState.Loading)
        response(
            client.postApiResponseSync<LogoutRequest, ApiBaseResponse<Unit?>>(Constants.LOGOUT, LogoutRequest(deviceToken))
        )
    }

    suspend fun forgotPassword(
        request: ForgotPasswordRequest,
        response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit
    ) {
        response(RequestState.Loading)
        response(client.postApiResponseSync<ForgotPasswordRequest, ApiBaseResponse<Unit?>>(Constants.FORGOT_PASSWORD, request))
    }

    suspend fun resetPassword(
        request: ResetPasswordRequest,
        response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit
    ) {
        response(RequestState.Loading)
        response(client.postApiResponseSync<ResetPasswordRequest, ApiBaseResponse<Unit?>>(Constants.RESET_PASSWORD, request))
    }
}
