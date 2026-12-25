package com.doubleclick.data.repo

import com.doubleclick.data.remote.OrderApiService
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.order.CheckoutRequest
import com.doubleclick.domain.model.order.Order
import com.doubleclick.domain.model.order.OrderStatus
import com.doubleclick.domain.repo.OrderRepo

class OrderRepoImpl(private val apiService: OrderApiService) : OrderRepo {

    override suspend fun checkout(request: CheckoutRequest, response: (RequestState<ApiBaseResponse<List<Order>>>) -> Unit) =
        apiService.checkout(request, response)

    override suspend fun getMyOrders(page: Int, response: (RequestState<ApiPagedResponse<Order>>) -> Unit) =
        apiService.getMyOrders(page, response)

    override suspend fun getIncoming(status: OrderStatus?, page: Int, response: (RequestState<ApiPagedResponse<Order>>) -> Unit) =
        apiService.getIncoming(status, page, response)

    override suspend fun accept(orderId: Long, response: (RequestState<ApiBaseResponse<Order>>) -> Unit) =
        apiService.accept(orderId, response)

    override suspend fun cancel(orderId: Long, response: (RequestState<ApiBaseResponse<Order>>) -> Unit) =
        apiService.cancel(orderId, response)
}
