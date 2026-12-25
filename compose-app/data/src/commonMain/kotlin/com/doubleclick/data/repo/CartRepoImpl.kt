package com.doubleclick.data.repo

import com.doubleclick.data.remote.CartApiService
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.cart.AddToCartRequest
import com.doubleclick.domain.model.cart.Cart
import com.doubleclick.domain.repo.CartRepo

class CartRepoImpl(private val apiService: CartApiService) : CartRepo {

    override suspend fun add(request: AddToCartRequest, response: (RequestState<ApiBaseResponse<Cart>>) -> Unit) =
        apiService.add(request, response)
}
