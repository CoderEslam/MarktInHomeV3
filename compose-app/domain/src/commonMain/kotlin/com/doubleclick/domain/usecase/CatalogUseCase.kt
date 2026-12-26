package com.doubleclick.domain.usecase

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

class CatalogUseCase(private val repo: CatalogRepo) {

    suspend fun getHome(response: (RequestState<ApiBaseResponse<Home>>) -> Unit) =
        repo.getHome(response)

    suspend fun getCategories(response: (RequestState<ApiBaseResponse<List<ParentCategory>>>) -> Unit) =
        repo.getCategories(response)

    suspend fun getTrademarks(response: (RequestState<ApiBaseResponse<List<Trademark>>>) -> Unit) =
        repo.getTrademarks(response)

    suspend fun getAds(response: (RequestState<ApiBaseResponse<List<Ad>>>) -> Unit) =
        repo.getAds(response)

    suspend fun getProducts(query: ProductQuery, page: Int, response: (RequestState<ApiPagedResponse<ProductSummary>>) -> Unit) =
        repo.getProducts(query, page, response)

    suspend fun getProduct(id: String, response: (RequestState<ApiBaseResponse<ProductDetail>>) -> Unit) =
        repo.getProduct(id, response)

    suspend fun rate(productId: Long, stars: Int, response: (RequestState<ApiBaseResponse<Rating>>) -> Unit) =
        repo.rate(productId, stars, response)

    suspend fun getComments(productId: Long, page: Int, response: (RequestState<ApiPagedResponse<Comment>>) -> Unit) =
        repo.getComments(productId, page, response)

    suspend fun addComment(productId: Long, body: String, response: (RequestState<ApiBaseResponse<Comment>>) -> Unit) =
        repo.addComment(productId, body, response)

    suspend fun getFavorites(response: (RequestState<ApiBaseResponse<List<ProductSummary>>>) -> Unit) =
        repo.getFavorites(response)

    suspend fun addFavorite(productId: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        repo.addFavorite(productId, response)

    suspend fun removeFavorite(productId: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        repo.removeFavorite(productId, response)
}
