package com.doubleclick.data.remote

import com.doubleclick.data.Constants
import com.doubleclick.data.deleteApiResponseSync
import com.doubleclick.data.getApiResponseSync
import com.doubleclick.data.postApiResponseSync
import com.doubleclick.data.putApiResponseSync
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.cart.AddToCartRequest
import com.doubleclick.domain.model.cart.Cart
import com.doubleclick.domain.model.cart.UpdateCartRequest
import io.ktor.client.HttpClient

class CartApiService(private val client: HttpClient) {

    suspend fun getCart(response: (RequestState<ApiBaseResponse<Cart>>) -> Unit) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiBaseResponse<Cart>>(Constants.CART))
    }

    suspend fun add(request: AddToCartRequest, response: (RequestState<ApiBaseResponse<Cart>>) -> Unit) {
        response(RequestState.Loading)
        response(client.postApiResponseSync<AddToCartRequest, ApiBaseResponse<Cart>>(Constants.CART, request))
    }

    suspend fun update(itemId: Long, quantity: Int, response: (RequestState<ApiBaseResponse<Cart>>) -> Unit) {
        response(RequestState.Loading)
        response(
            client.putApiResponseSync<UpdateCartRequest, ApiBaseResponse<Cart>>(
                "${Constants.CART}/$itemId",
                UpdateCartRequest(quantity)
            )
        )
    }

    suspend fun remove(itemId: Long, response: (RequestState<ApiBaseResponse<Cart>>) -> Unit) {
        response(RequestState.Loading)
        response(client.deleteApiResponseSync<ApiBaseResponse<Cart>>("${Constants.CART}/$itemId"))
    }
}
