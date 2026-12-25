package com.doubleclick.domain.model.order

/** The states of an [Order]; [apiValue] is what the backend sends and accepts (`?status=`). */
enum class OrderStatus(val apiValue: String) {
    PENDING("PENDING"),
    ACCEPTED("ACCEPTED"),
    CANCELLED("CANCELLED"),

    /** A status this app does not know: shown as its raw text, never decidable. */
    UNKNOWN("");

    companion object {
        /** The known status for [value]; null for anything else (never [UNKNOWN]). */
        fun fromApi(value: String?): OrderStatus? = entries.firstOrNull { it != UNKNOWN && it.apiValue == value }
    }
}

/** [Order.status] as an [OrderStatus]; an unknown value is [OrderStatus.UNKNOWN]. */
val Order.orderStatus: OrderStatus get() = OrderStatus.fromApi(status) ?: OrderStatus.UNKNOWN
