package com.doubleclick.data.repo

import com.doubleclick.data.remote.CatalogApiService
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
import com.doubleclick.domain.repo.CatalogRepo

class CatalogRepoImpl(private val apiService: CatalogApiService) : CatalogRepo {

    override suspend fun getHome(response: (RequestState<ApiBaseResponse<Home>>) -> Unit) =
        apiService.getHome(response)

    override suspend fun getCategories(response: (RequestState<ApiBaseResponse<List<ParentCategory>>>) -> Unit) =
        apiService.getCategories(response)

    override suspend fun getTrademarks(response: (RequestState<ApiBaseResponse<List<Trademark>>>) -> Unit) =
        apiService.getTrademarks(response)

    override suspend fun getAds(response: (RequestState<ApiBaseResponse<List<Ad>>>) -> Unit) =
        apiService.getAds(response)

    override suspend fun getProducts(
        query: ProductQuery,
        page: Int,
        response: (RequestState<ApiPagedResponse<ProductSummary>>) -> Unit
    ) = apiService.getProducts(query, page, response)

    override suspend fun getProduct(id: String, response: (RequestState<ApiBaseResponse<ProductDetail>>) -> Unit) =
        apiService.getProduct(id, response)

    override suspend fun rate(productId: Long, stars: Int, response: (RequestState<ApiBaseResponse<Rating>>) -> Unit) =
        apiService.rate(productId, stars, response)

    override suspend fun getComments(
        productId: Long,
        page: Int,
        response: (RequestState<ApiPagedResponse<Comment>>) -> Unit
    ) = apiService.getComments(productId, page, response)

    override suspend fun addComment(
        productId: Long,
        body: String,
        response: (RequestState<ApiBaseResponse<Comment>>) -> Unit
    ) = apiService.addComment(productId, body, response)

    override suspend fun getFavorites(response: (RequestState<ApiBaseResponse<List<ProductSummary>>>) -> Unit) =
        apiService.getFavorites(response)

    override suspend fun addFavorite(productId: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        apiService.addFavorite(productId, response)

    override suspend fun removeFavorite(productId: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        apiService.removeFavorite(productId, response)
}
