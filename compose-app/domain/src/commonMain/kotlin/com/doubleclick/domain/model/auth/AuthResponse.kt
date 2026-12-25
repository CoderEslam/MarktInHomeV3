package com.doubleclick.domain.model.auth

import com.doubleclick.domain.model.user.User
import kotlinx.serialization.Serializable

/** `data` of `auth/login` and `auth/register`: the bearer token and the signed-in account. */
@Serializable
data class AuthResponse(
    val accessToken: String = "",
    val tokenType: String = "Bearer",
    val expiresIn: Long = 0,
    val user: User = User()
)
