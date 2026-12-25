package com.doubleclick.domain.model.order

import kotlinx.serialization.Serializable

/**
 * Body of `POST orders/checkout`. [latitude] and [longitude] go together or not at all; the
 * backend answers 422 on `latitude` otherwise.
 */
@Serializable
data class CheckoutRequest(
    val recipientName: String,
    val phone: String,
    val altPhone: String? = null,
    val address: String,
    val latitude: Double? = null,
    val longitude: Double? = null
)
