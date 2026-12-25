package com.doubleclick.domain.repo

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.cart.AddToCartRequest
import com.doubleclick.domain.model.cart.Cart

interface CartRepo {
    // Task 7 adds the rest (get, update quantity, remove, clear).
    suspend fun add(request: AddToCartRequest, response: (RequestState<ApiBaseResponse<Cart>>) -> Unit)
}
