package com.doubleclick.domain.model.device

import kotlinx.serialization.Serializable

/** Body of `POST me/devices`: this device's push token. */
@Serializable
data class DeviceRequest(
    val token: String,
    val platform: String? = null
)
