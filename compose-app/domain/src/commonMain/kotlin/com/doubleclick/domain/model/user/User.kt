package com.doubleclick.domain.model.user

import kotlinx.serialization.Serializable

/**
 * The signed-in account as the backend's `UserDto` sends it. The backend sends explicit nulls for
 * absent phone/address/imageUrl, so those are nullable (`PUT me` replaces the whole profile).
 */
@Serializable
data class User(
    val id: Long = 0,
    val name: String = "",
    val email: String = "",
    val phone: String? = null,
    val address: String? = null,
    val imageUrl: String? = null,
    val role: String = "USER"
)

/** Admin screens show only for admins; the server is still the authority. */
val User.isAdmin: Boolean get() = role == "ADMIN"
