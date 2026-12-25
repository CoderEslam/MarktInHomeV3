package com.doubleclick.domain.usecase

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.cart.AddToCartRequest
import com.doubleclick.domain.model.cart.Cart
import com.doubleclick.domain.repo.CartRepo

class CartUseCase(private val repo: CartRepo) {

    suspend fun add(request: AddToCartRequest, response: (RequestState<ApiBaseResponse<Cart>>) -> Unit) =
        repo.add(request, response)
}
