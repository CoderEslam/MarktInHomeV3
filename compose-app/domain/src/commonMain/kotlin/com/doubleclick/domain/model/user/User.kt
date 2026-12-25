package com.doubleclick.domain.model.user

import kotlinx.serialization.Serializable

/**
 * The signed-in account as the backend's `UserDto` sends it. The backend sends explicit nulls for
 * absent phone/address/imageUrl; `coerceInputValues = true` turns those into the "" defaults.
 */
@Serializable
data class User(
    val id: Long = 0,
    val name: String = "",
    val email: String = "",
    val phone: String = "",
    val address: String = "",
    val imageUrl: String = "",
    val role: String = "USER"
)
