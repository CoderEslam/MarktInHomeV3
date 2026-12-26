package com.doubleclick.data.remote

import com.doubleclick.data.Constants
import com.doubleclick.data.deleteApiResponseSync
import com.doubleclick.data.getApiResponseSync
import com.doubleclick.data.postApiResponseSync
import com.doubleclick.data.putApiResponseSync
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.catalog.MyProduct
import com.doubleclick.domain.model.catalog.ProductDetail
import com.doubleclick.domain.model.catalog.ProductRequest
import io.ktor.client.HttpClient
import io.ktor.client.request.parameter

class SellerApiService(private val client: HttpClient) {

    suspend fun createProduct(request: ProductRequest, response: (RequestState<ApiBaseResponse<ProductDetail>>) -> Unit) {
        response(RequestState.Loading)
        response(client.postApiResponseSync<ProductRequest, ApiBaseResponse<ProductDetail>>(Constants.PRODUCTS, request))
    }

    suspend fun updateProduct(id: Long, request: ProductRequest, response: (RequestState<ApiBaseResponse<ProductDetail>>) -> Unit) {
        response(RequestState.Loading)
        response(client.putApiResponseSync<ProductRequest, ApiBaseResponse<ProductDetail>>("${Constants.PRODUCTS}/$id", request))
    }

    suspend fun deleteProduct(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        response(RequestState.Loading)
        response(client.deleteApiResponseSync<ApiBaseResponse<Unit?>>("${Constants.PRODUCTS}/$id"))
    }

    suspend fun getMyProducts(page: Int, perPage: Int, response: (RequestState<ApiPagedResponse<MyProduct>>) -> Unit) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiPagedResponse<MyProduct>>(Constants.MY_PRODUCTS) {
            parameter("page", page)
            parameter("perPage", perPage)
        })
    }
}
