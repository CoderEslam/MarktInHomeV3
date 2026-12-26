package com.doubleclick.domain.model.dashboard

import kotlinx.serialization.Serializable

@Serializable
data class OrderLocation(
    val orderId: Long = 0,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val address: String? = null,
    val recipientName: String? = null
)
