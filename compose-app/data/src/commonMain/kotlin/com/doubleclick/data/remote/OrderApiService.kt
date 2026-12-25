package com.doubleclick.data.remote

import com.doubleclick.data.Constants
import com.doubleclick.data.getApiResponseSync
import com.doubleclick.data.postApiResponseSync
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.order.CheckoutRequest
import com.doubleclick.domain.model.order.Order
import com.doubleclick.domain.model.order.OrderStatus
import io.ktor.client.HttpClient
import io.ktor.client.request.parameter

private const val PER_PAGE = 20

class OrderApiService(private val client: HttpClient) {

    suspend fun checkout(request: CheckoutRequest, response: (RequestState<ApiBaseResponse<List<Order>>>) -> Unit) {
        response(RequestState.Loading)
        response(
            client.postApiResponseSync<CheckoutRequest, ApiBaseResponse<List<Order>>>(Constants.CHECKOUT, request)
        )
    }

    suspend fun getMyOrders(page: Int, response: (RequestState<ApiPagedResponse<Order>>) -> Unit) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiPagedResponse<Order>>(Constants.MY_ORDERS) {
            parameter("page", page)
            parameter("perPage", PER_PAGE)
        })
    }

    suspend fun getIncoming(status: OrderStatus?, page: Int, response: (RequestState<ApiPagedResponse<Order>>) -> Unit) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiPagedResponse<Order>>(Constants.INCOMING_ORDERS) {
            // parameter() skips nulls: no status means every status.
            parameter("status", status?.apiValue)
            parameter("page", page)
            parameter("perPage", PER_PAGE)
        })
    }

    suspend fun accept(orderId: Long, response: (RequestState<ApiBaseResponse<Order>>) -> Unit) {
        response(RequestState.Loading)
        response(client.postApiResponseSync<ApiBaseResponse<Order>>("${Constants.ORDERS}/$orderId/accept"))
    }

    suspend fun cancel(orderId: Long, response: (RequestState<ApiBaseResponse<Order>>) -> Unit) {
        response(RequestState.Loading)
        response(client.postApiResponseSync<ApiBaseResponse<Order>>("${Constants.ORDERS}/$orderId/cancel"))
    }
}
