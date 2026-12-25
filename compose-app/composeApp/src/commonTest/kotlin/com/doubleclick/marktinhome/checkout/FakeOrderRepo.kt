package com.doubleclick.marktinhome.checkout

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.order.CheckoutRequest
import com.doubleclick.domain.model.order.Order
import com.doubleclick.domain.repo.OrderRepo
import kotlinx.coroutines.CompletableDeferred

/** Answers `checkout` with the preset result (Loading first, like the real service). */
class FakeOrderRepo : OrderRepo {
    var checkoutResult: RequestState<ApiBaseResponse<List<Order>>> =
        RequestState.Success(ApiBaseResponse(data = listOf(Order(id = 1), Order(id = 2))))
    val requests = mutableListOf<CheckoutRequest>()
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun checkout(request: CheckoutRequest, response: (RequestState<ApiBaseResponse<List<Order>>>) -> Unit) {
        requests += request
        response(RequestState.Loading)
        gate?.await()
        response(checkoutResult)
    }
}
