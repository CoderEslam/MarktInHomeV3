package com.doubleclick.data.repo

import com.doubleclick.data.remote.OrderApiService
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.order.CheckoutRequest
import com.doubleclick.domain.model.order.Order
import com.doubleclick.domain.repo.OrderRepo

class OrderRepoImpl(private val apiService: OrderApiService) : OrderRepo {

    override suspend fun checkout(request: CheckoutRequest, response: (RequestState<ApiBaseResponse<List<Order>>>) -> Unit) =
        apiService.checkout(request, response)
}
