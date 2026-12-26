package com.doubleclick.domain.repo

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.catalog.MyProduct
import com.doubleclick.domain.model.catalog.ProductDetail
import com.doubleclick.domain.model.catalog.ProductRequest

/** Selling: create, edit and delete my own products, and list them. */
interface SellerRepo {
    suspend fun createProduct(request: ProductRequest, response: (RequestState<ApiBaseResponse<ProductDetail>>) -> Unit)

    /** Only the seller. */
    suspend fun updateProduct(id: Long, request: ProductRequest, response: (RequestState<ApiBaseResponse<ProductDetail>>) -> Unit)

    /** Only the seller. */
    suspend fun deleteProduct(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit)

    /** My products, the newest first. */
    suspend fun getMyProducts(page: Int, perPage: Int, response: (RequestState<ApiPagedResponse<MyProduct>>) -> Unit)
}
