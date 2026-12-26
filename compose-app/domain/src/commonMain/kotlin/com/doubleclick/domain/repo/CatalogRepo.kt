package com.doubleclick.domain.repo

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.catalog.Ad
import com.doubleclick.domain.model.catalog.Comment
import com.doubleclick.domain.model.catalog.Home
import com.doubleclick.domain.model.catalog.ParentCategory
import com.doubleclick.domain.model.catalog.ProductDetail
import com.doubleclick.domain.model.catalog.ProductQuery
import com.doubleclick.domain.model.catalog.ProductSummary
import com.doubleclick.domain.model.catalog.Rating
import com.doubleclick.domain.model.catalog.Trademark

interface CatalogRepo {
    suspend fun getHome(response: (RequestState<ApiBaseResponse<Home>>) -> Unit)

    suspend fun getCategories(response: (RequestState<ApiBaseResponse<List<ParentCategory>>>) -> Unit)

    suspend fun getTrademarks(response: (RequestState<ApiBaseResponse<List<Trademark>>>) -> Unit)

    suspend fun getAds(response: (RequestState<ApiBaseResponse<List<Ad>>>) -> Unit)

    suspend fun getProducts(query: ProductQuery, page: Int, response: (RequestState<ApiPagedResponse<ProductSummary>>) -> Unit)

    suspend fun getProduct(id: String, response: (RequestState<ApiBaseResponse<ProductDetail>>) -> Unit)

    suspend fun rate(productId: Long, stars: Int, response: (RequestState<ApiBaseResponse<Rating>>) -> Unit)

    suspend fun getComments(productId: Long, page: Int, response: (RequestState<ApiPagedResponse<Comment>>) -> Unit)

    suspend fun addComment(productId: Long, body: String, response: (RequestState<ApiBaseResponse<Comment>>) -> Unit)

    suspend fun getFavorites(response: (RequestState<ApiBaseResponse<List<ProductSummary>>>) -> Unit)

    suspend fun addFavorite(productId: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit)

    suspend fun removeFavorite(productId: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit)
}
