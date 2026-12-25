package com.doubleclick.domain.model.auth

import kotlinx.serialization.Serializable

/** Optional body of `POST auth/logout`: [deviceToken] also stops pushes to this device. */
@Serializable
data class LogoutRequest(
    val deviceToken: String? = null
)
