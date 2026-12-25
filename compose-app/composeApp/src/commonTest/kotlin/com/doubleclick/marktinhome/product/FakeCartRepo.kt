package com.doubleclick.marktinhome.product

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.cart.AddToCartRequest
import com.doubleclick.domain.model.cart.Cart
import com.doubleclick.domain.repo.CartRepo
import kotlinx.coroutines.CompletableDeferred

/** Answers `add` with the preset result (Loading first, like the real service). */
class FakeCartRepo : CartRepo {
    var addResult: RequestState<ApiBaseResponse<Cart>> = RequestState.Success(ApiBaseResponse(data = Cart(count = 1)))
    val added = mutableListOf<AddToCartRequest>()
    var addGate: CompletableDeferred<Unit>? = null

    override suspend fun add(request: AddToCartRequest, response: (RequestState<ApiBaseResponse<Cart>>) -> Unit) {
        added += request
        response(RequestState.Loading)
        addGate?.await()
        response(addResult)
    }
}
