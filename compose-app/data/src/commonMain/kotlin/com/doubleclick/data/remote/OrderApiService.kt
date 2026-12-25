package com.doubleclick.data.remote

import com.doubleclick.data.Constants
import com.doubleclick.data.postApiResponseSync
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.order.CheckoutRequest
import com.doubleclick.domain.model.order.Order
import io.ktor.client.HttpClient

class OrderApiService(private val client: HttpClient) {

    suspend fun checkout(request: CheckoutRequest, response: (RequestState<ApiBaseResponse<List<Order>>>) -> Unit) {
        response(RequestState.Loading)
        response(
            client.postApiResponseSync<CheckoutRequest, ApiBaseResponse<List<Order>>>(Constants.CHECKOUT, request)
        )
    }
}
