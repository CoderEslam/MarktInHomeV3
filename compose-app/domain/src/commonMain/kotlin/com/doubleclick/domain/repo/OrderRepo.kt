package com.doubleclick.domain.repo

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.order.CheckoutRequest
import com.doubleclick.domain.model.order.Order

interface OrderRepo {
    // Task 8 adds the order lists, details and the seller's accept/cancel.
    /** Turns the cart into one order per seller and empties the cart. */
    suspend fun checkout(request: CheckoutRequest, response: (RequestState<ApiBaseResponse<List<Order>>>) -> Unit)
}
