package com.doubleclick.marktinhome.product

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.cart.AddToCartRequest
import com.doubleclick.domain.model.cart.Cart
import com.doubleclick.domain.repo.CartRepo
import kotlinx.coroutines.CompletableDeferred

/** Answers every call with the preset result (Loading first, like the real service). */
class FakeCartRepo : CartRepo {
    var addResult: RequestState<ApiBaseResponse<Cart>> = RequestState.Success(ApiBaseResponse(data = Cart(count = 1)))
    val added = mutableListOf<AddToCartRequest>()
    var addGate: CompletableDeferred<Unit>? = null

    var getResult: RequestState<ApiBaseResponse<Cart>> = RequestState.Success(ApiBaseResponse(data = Cart()))
    var getCalls = 0
    var getGate: CompletableDeferred<Unit>? = null

    var updateResult: RequestState<ApiBaseResponse<Cart>> = RequestState.Success(ApiBaseResponse(data = Cart()))
    val updated = mutableListOf<Pair<Long, Int>>()
    var updateGate: CompletableDeferred<Unit>? = null

    var removeResult: RequestState<ApiBaseResponse<Cart>> = RequestState.Success(ApiBaseResponse(data = Cart()))
    val removed = mutableListOf<Long>()
    var removeGate: CompletableDeferred<Unit>? = null

    override suspend fun getCart(response: (RequestState<ApiBaseResponse<Cart>>) -> Unit) {
        getCalls++
        response(RequestState.Loading)
        getGate?.await()
        response(getResult)
    }

    override suspend fun add(request: AddToCartRequest, response: (RequestState<ApiBaseResponse<Cart>>) -> Unit) {
        added += request
        response(RequestState.Loading)
        addGate?.await()
        response(addResult)
    }

    override suspend fun update(itemId: Long, quantity: Int, response: (RequestState<ApiBaseResponse<Cart>>) -> Unit) {
        updated += itemId to quantity
        response(RequestState.Loading)
        updateGate?.await()
        response(updateResult)
    }

    override suspend fun remove(itemId: Long, response: (RequestState<ApiBaseResponse<Cart>>) -> Unit) {
        removed += itemId
        response(RequestState.Loading)
        removeGate?.await()
        response(removeResult)
    }
}
