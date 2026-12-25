package com.doubleclick.domain.model.order

import com.doubleclick.domain.model.user.UserRef
import kotlinx.serialization.Serializable

/** One order of a checkout: the items of one seller. [status] is PENDING, ACCEPTED or CANCELLED. */
@Serializable
data class Order(
    val id: Long = 0,
    val status: String = "PENDING",
    val buyer: UserRef = UserRef(),
    val seller: UserRef = UserRef(),
    val recipientName: String = "",
    val phone: String = "",
    val altPhone: String? = null,
    val address: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val total: Double = 0.0,
    /** `yyyy-MM-ddTHH:mm:ss.SSSZ`. */
    val createdAt: String = "",
    val decidedAt: String? = null,
    val items: List<OrderItem> = emptyList()
)
