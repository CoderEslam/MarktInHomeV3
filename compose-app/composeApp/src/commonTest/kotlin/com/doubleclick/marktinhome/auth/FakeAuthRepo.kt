package com.doubleclick.marktinhome.auth

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.auth.AuthResponse
import com.doubleclick.domain.model.auth.ForgotPasswordRequest
import com.doubleclick.domain.model.auth.LoginRequest
import com.doubleclick.domain.model.auth.RegisterRequest
import com.doubleclick.domain.model.auth.ResetPasswordRequest
import com.doubleclick.domain.model.user.User
import com.doubleclick.domain.repo.AuthRepo

/** Answers every call with the preset result (Loading first, like the real service). */
class FakeAuthRepo : AuthRepo {
    var loginResult: RequestState<ApiBaseResponse<AuthResponse>> =
        RequestState.Success(ApiBaseResponse(data = AuthResponse(accessToken = "tok", user = User(id = 1, name = "A"))))
    var registerResult: RequestState<ApiBaseResponse<AuthResponse>> = loginResult
    var forgotResult: RequestState<ApiBaseResponse<Unit?>> = RequestState.Success(ApiBaseResponse())
    var resetResult: RequestState<ApiBaseResponse<Unit?>> = RequestState.Success(ApiBaseResponse())
    val logins = mutableListOf<LoginRequest>()
    val registers = mutableListOf<RegisterRequest>()
    val resets = mutableListOf<ResetPasswordRequest>()

    override suspend fun login(request: LoginRequest, response: (RequestState<ApiBaseResponse<AuthResponse>>) -> Unit) {
        logins += request
        response(RequestState.Loading)
        response(loginResult)
    }

    override suspend fun register(request: RegisterRequest, response: (RequestState<ApiBaseResponse<AuthResponse>>) -> Unit) {
        registers += request
        response(RequestState.Loading)
        response(registerResult)
    }

    var logoutResult: RequestState<ApiBaseResponse<Unit?>> = RequestState.Success(ApiBaseResponse())
    var logoutCalls = 0
    var logoutGate: kotlinx.coroutines.CompletableDeferred<Unit>? = null

    override suspend fun logout(deviceToken: String?, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        logoutCalls++
        response(RequestState.Loading)
        logoutGate?.await()
        response(logoutResult)
    }

    override suspend fun forgotPassword(request: ForgotPasswordRequest, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        response(RequestState.Loading)
        response(forgotResult)
    }

    override suspend fun resetPassword(request: ResetPasswordRequest, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        resets += request
        response(RequestState.Loading)
        response(resetResult)
    }
}
