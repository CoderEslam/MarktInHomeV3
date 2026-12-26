package com.doubleclick.domain.usecase

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.catalog.MyProduct
import com.doubleclick.domain.model.catalog.ProductDetail
import com.doubleclick.domain.model.catalog.ProductRequest
import com.doubleclick.domain.repo.SellerRepo

class SellerUseCase(private val repo: SellerRepo) {

    suspend fun createProduct(request: ProductRequest, response: (RequestState<ApiBaseResponse<ProductDetail>>) -> Unit) =
        repo.createProduct(request, response)

    suspend fun updateProduct(id: Long, request: ProductRequest, response: (RequestState<ApiBaseResponse<ProductDetail>>) -> Unit) =
        repo.updateProduct(id, request, response)

    suspend fun deleteProduct(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        repo.deleteProduct(id, response)

    suspend fun getMyProducts(page: Int, perPage: Int, response: (RequestState<ApiPagedResponse<MyProduct>>) -> Unit) =
        repo.getMyProducts(page, perPage, response)
}
