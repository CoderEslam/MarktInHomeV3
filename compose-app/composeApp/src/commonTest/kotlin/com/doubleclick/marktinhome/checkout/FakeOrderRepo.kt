package com.doubleclick.marktinhome.checkout

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.order.CheckoutRequest
import com.doubleclick.domain.model.order.Order
import com.doubleclick.domain.model.order.OrderStatus
import com.doubleclick.domain.repo.OrderRepo
import kotlinx.coroutines.CompletableDeferred

/** Answers every call with the preset result (Loading first, like the real service). */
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

    // The order lists.
    var myOrdersResult: (page: Int) -> RequestState<ApiPagedResponse<Order>> =
        { RequestState.Success(ApiPagedResponse()) }
    val myOrdersRequests = mutableListOf<Int>()
    var myOrdersGate: (page: Int) -> CompletableDeferred<Unit>? = { null }

    override suspend fun getMyOrders(page: Int, response: (RequestState<ApiPagedResponse<Order>>) -> Unit) {
        myOrdersRequests += page
        response(RequestState.Loading)
        myOrdersGate(page)?.await()
        response(myOrdersResult(page))
    }

    var incomingResult: (status: OrderStatus?, page: Int) -> RequestState<ApiPagedResponse<Order>> =
        { _, _ -> RequestState.Success(ApiPagedResponse()) }
    val incomingRequests = mutableListOf<Pair<OrderStatus?, Int>>()

    override suspend fun getIncoming(status: OrderStatus?, page: Int, response: (RequestState<ApiPagedResponse<Order>>) -> Unit) {
        incomingRequests += status to page
        response(RequestState.Loading)
        response(incomingResult(status, page))
    }

    // accept and cancel.
    var decisionResult: RequestState<ApiBaseResponse<Order>> = RequestState.Success(ApiBaseResponse())
    val accepted = mutableListOf<Long>()
    val cancelled = mutableListOf<Long>()
    var decisionGate: CompletableDeferred<Unit>? = null

    override suspend fun accept(orderId: Long, response: (RequestState<ApiBaseResponse<Order>>) -> Unit) {
        accepted += orderId
        response(RequestState.Loading)
        decisionGate?.await()
        response(decisionResult)
    }

    override suspend fun cancel(orderId: Long, response: (RequestState<ApiBaseResponse<Order>>) -> Unit) {
        cancelled += orderId
        response(RequestState.Loading)
        decisionGate?.await()
        response(decisionResult)
    }
}
