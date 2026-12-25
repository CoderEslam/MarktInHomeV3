package com.doubleclick.data.remote

import com.doubleclick.data.Constants
import com.doubleclick.data.postApiResponseSync
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.cart.AddToCartRequest
import com.doubleclick.domain.model.cart.Cart
import io.ktor.client.HttpClient

class CartApiService(private val client: HttpClient) {

    suspend fun add(request: AddToCartRequest, response: (RequestState<ApiBaseResponse<Cart>>) -> Unit) {
        response(RequestState.Loading)
        response(client.postApiResponseSync<AddToCartRequest, ApiBaseResponse<Cart>>(Constants.CART, request))
    }
}
