package com.doubleclick.domain.repo

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.order.CheckoutRequest
import com.doubleclick.domain.model.order.Order
import com.doubleclick.domain.model.order.OrderStatus

interface OrderRepo {
    /** Turns the cart into one order per seller and empties the cart. */
    suspend fun checkout(request: CheckoutRequest, response: (RequestState<ApiBaseResponse<List<Order>>>) -> Unit)

    /** The orders the signed-in user placed, newest first. */
    suspend fun getMyOrders(page: Int, response: (RequestState<ApiPagedResponse<Order>>) -> Unit)

    /** The orders placed with the signed-in seller; every status when [status] is null. */
    suspend fun getIncoming(status: OrderStatus?, page: Int, response: (RequestState<ApiPagedResponse<Order>>) -> Unit)

    /** Seller only: a pending order becomes ACCEPTED. 409 when it was already handled. */
    suspend fun accept(orderId: Long, response: (RequestState<ApiBaseResponse<Order>>) -> Unit)

    /** Seller only: a pending order becomes CANCELLED. 409 when it was already handled. */
    suspend fun cancel(orderId: Long, response: (RequestState<ApiBaseResponse<Order>>) -> Unit)
}
