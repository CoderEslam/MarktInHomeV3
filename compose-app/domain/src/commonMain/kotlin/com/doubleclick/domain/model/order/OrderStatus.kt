package com.doubleclick.domain.model.order

/** The states of an [Order]; [apiValue] is what the backend sends and accepts (`?status=`). */
enum class OrderStatus(val apiValue: String) {
    PENDING("PENDING"),
    ACCEPTED("ACCEPTED"),
    CANCELLED("CANCELLED");

    companion object {
        fun fromApi(value: String?): OrderStatus? = entries.firstOrNull { it.apiValue == value }
    }
}

/** [Order.status] as an [OrderStatus]; an unknown value counts as pending. */
val Order.orderStatus: OrderStatus get() = OrderStatus.fromApi(status) ?: OrderStatus.PENDING
