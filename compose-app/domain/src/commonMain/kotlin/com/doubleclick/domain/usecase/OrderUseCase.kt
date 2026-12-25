package com.doubleclick.domain.usecase

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.order.CheckoutRequest
import com.doubleclick.domain.model.order.Order
import com.doubleclick.domain.model.order.OrderStatus
import com.doubleclick.domain.repo.OrderRepo

class OrderUseCase(private val repo: OrderRepo) {

    suspend fun checkout(request: CheckoutRequest, response: (RequestState<ApiBaseResponse<List<Order>>>) -> Unit) =
        repo.checkout(request, response)

    suspend fun getMyOrders(page: Int, response: (RequestState<ApiPagedResponse<Order>>) -> Unit) =
        repo.getMyOrders(page, response)

    suspend fun getIncoming(status: OrderStatus?, page: Int, response: (RequestState<ApiPagedResponse<Order>>) -> Unit) =
        repo.getIncoming(status, page, response)

    suspend fun accept(orderId: Long, response: (RequestState<ApiBaseResponse<Order>>) -> Unit) =
        repo.accept(orderId, response)

    suspend fun cancel(orderId: Long, response: (RequestState<ApiBaseResponse<Order>>) -> Unit) =
        repo.cancel(orderId, response)
}
