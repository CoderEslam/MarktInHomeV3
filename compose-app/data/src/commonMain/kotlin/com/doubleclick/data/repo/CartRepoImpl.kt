package com.doubleclick.data.repo

import com.doubleclick.data.remote.CartApiService
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.cart.AddToCartRequest
import com.doubleclick.domain.model.cart.Cart
import com.doubleclick.domain.repo.CartRepo

class CartRepoImpl(private val apiService: CartApiService) : CartRepo {

    override suspend fun getCart(response: (RequestState<ApiBaseResponse<Cart>>) -> Unit) =
        apiService.getCart(response)

    override suspend fun add(request: AddToCartRequest, response: (RequestState<ApiBaseResponse<Cart>>) -> Unit) =
        apiService.add(request, response)

    override suspend fun update(itemId: Long, quantity: Int, response: (RequestState<ApiBaseResponse<Cart>>) -> Unit) =
        apiService.update(itemId, quantity, response)

    override suspend fun remove(itemId: Long, response: (RequestState<ApiBaseResponse<Cart>>) -> Unit) =
        apiService.remove(itemId, response)
}
