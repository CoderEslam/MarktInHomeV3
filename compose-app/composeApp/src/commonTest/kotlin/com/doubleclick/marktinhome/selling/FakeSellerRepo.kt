package com.doubleclick.marktinhome.selling

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.catalog.MyProduct
import com.doubleclick.domain.model.catalog.ProductDetail
import com.doubleclick.domain.model.catalog.ProductRequest
import com.doubleclick.domain.repo.SellerRepo
import kotlinx.coroutines.CompletableDeferred

/** Answers every call with the preset result (Loading first, like the real service). */
class FakeSellerRepo : SellerRepo {
    var saveResult: RequestState<ApiBaseResponse<ProductDetail>> =
        RequestState.Success(ApiBaseResponse(data = ProductDetail(id = 70, name = "Lamp")))
    val createRequests = mutableListOf<ProductRequest>()
    val updateRequests = mutableListOf<Pair<Long, ProductRequest>>()

    /** When set, create, update and delete wait here (after Loading) so a test can hold a write open. */
    var writeGate: CompletableDeferred<Unit>? = null

    override suspend fun createProduct(request: ProductRequest, response: (RequestState<ApiBaseResponse<ProductDetail>>) -> Unit) {
        createRequests += request
        response(RequestState.Loading)
        writeGate?.await()
        response(saveResult)
    }

    override suspend fun updateProduct(id: Long, request: ProductRequest, response: (RequestState<ApiBaseResponse<ProductDetail>>) -> Unit) {
        updateRequests += id to request
        response(RequestState.Loading)
        writeGate?.await()
        response(saveResult)
    }

    var deleteResult: RequestState<ApiBaseResponse<Unit?>> = RequestState.Success(ApiBaseResponse())
    val deleted = mutableListOf<Long>()

    override suspend fun deleteProduct(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        deleted += id
        response(RequestState.Loading)
        writeGate?.await()
        response(deleteResult)
    }

    var myProductsResult: (page: Int) -> RequestState<ApiPagedResponse<MyProduct>> = { RequestState.Success(ApiPagedResponse()) }
    val myProductsPages = mutableListOf<Int>()

    override suspend fun getMyProducts(page: Int, perPage: Int, response: (RequestState<ApiPagedResponse<MyProduct>>) -> Unit) {
        myProductsPages += page
        response(RequestState.Loading)
        response(myProductsResult(page))
    }
}
