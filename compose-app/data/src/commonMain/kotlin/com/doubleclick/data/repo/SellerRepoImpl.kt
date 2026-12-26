package com.doubleclick.data.repo

import com.doubleclick.data.remote.SellerApiService
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.catalog.MyProduct
import com.doubleclick.domain.model.catalog.ProductDetail
import com.doubleclick.domain.model.catalog.ProductRequest
import com.doubleclick.domain.repo.SellerRepo

class SellerRepoImpl(private val apiService: SellerApiService) : SellerRepo {

    override suspend fun createProduct(request: ProductRequest, response: (RequestState<ApiBaseResponse<ProductDetail>>) -> Unit) =
        apiService.createProduct(request, response)

    override suspend fun updateProduct(id: Long, request: ProductRequest, response: (RequestState<ApiBaseResponse<ProductDetail>>) -> Unit) =
        apiService.updateProduct(id, request, response)

    override suspend fun deleteProduct(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        apiService.deleteProduct(id, response)

    override suspend fun getMyProducts(page: Int, perPage: Int, response: (RequestState<ApiPagedResponse<MyProduct>>) -> Unit) =
        apiService.getMyProducts(page, perPage, response)
}
