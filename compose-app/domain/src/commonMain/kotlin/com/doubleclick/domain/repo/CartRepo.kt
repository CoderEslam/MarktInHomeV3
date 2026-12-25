package com.doubleclick.domain.repo

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.cart.AddToCartRequest
import com.doubleclick.domain.model.cart.Cart

/** Every call answers with the whole cart as it is now. */
interface CartRepo {
    suspend fun getCart(response: (RequestState<ApiBaseResponse<Cart>>) -> Unit)
    suspend fun add(request: AddToCartRequest, response: (RequestState<ApiBaseResponse<Cart>>) -> Unit)
    suspend fun update(itemId: Long, quantity: Int, response: (RequestState<ApiBaseResponse<Cart>>) -> Unit)
    suspend fun remove(itemId: Long, response: (RequestState<ApiBaseResponse<Cart>>) -> Unit)
}
