package com.doubleclick.data.remote

import com.doubleclick.data.Constants
import com.doubleclick.data.deleteApiResponseSync
import com.doubleclick.data.getApiResponseSync
import com.doubleclick.data.postApiResponseSync
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.catalog.Ad
import com.doubleclick.domain.model.catalog.Comment
import com.doubleclick.domain.model.catalog.CommentRequest
import com.doubleclick.domain.model.catalog.Home
import com.doubleclick.domain.model.catalog.ParentCategory
import com.doubleclick.domain.model.catalog.ProductDetail
import com.doubleclick.domain.model.catalog.ProductQuery
import com.doubleclick.domain.model.catalog.ProductSummary
import com.doubleclick.domain.model.catalog.RateRequest
import com.doubleclick.domain.model.catalog.Rating
import com.doubleclick.domain.model.catalog.Trademark
import io.ktor.client.HttpClient
import io.ktor.client.request.parameter

private const val PER_PAGE = 20

class CatalogApiService(private val client: HttpClient) {

    suspend fun getHome(response: (RequestState<ApiBaseResponse<Home>>) -> Unit) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiBaseResponse<Home>>(Constants.HOME))
    }

    suspend fun getCategories(response: (RequestState<ApiBaseResponse<List<ParentCategory>>>) -> Unit) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiBaseResponse<List<ParentCategory>>>(Constants.CATEGORIES))
    }

    suspend fun getTrademarks(response: (RequestState<ApiBaseResponse<List<Trademark>>>) -> Unit) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiBaseResponse<List<Trademark>>>(Constants.TRADEMARKS))
    }

    suspend fun getAds(response: (RequestState<ApiBaseResponse<List<Ad>>>) -> Unit) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiBaseResponse<List<Ad>>>(Constants.ADS))
    }

    suspend fun getProducts(
        query: ProductQuery,
        page: Int,
        response: (RequestState<ApiPagedResponse<ProductSummary>>) -> Unit
    ) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiPagedResponse<ProductSummary>>(Constants.PRODUCTS) {
            // parameter() skips nulls, so unset filters are not sent.
            parameter("query", query.query?.takeIf { it.isNotBlank() })
            parameter("parentCategoryId", query.parentCategoryId)
            parameter("childCategoryId", query.childCategoryId)
            parameter("trademarkId", query.trademarkId)
            parameter("sort", query.sort.apiValue)
            parameter("page", page)
            parameter("perPage", PER_PAGE)
        })
    }

    suspend fun getProduct(id: String, response: (RequestState<ApiBaseResponse<ProductDetail>>) -> Unit) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiBaseResponse<ProductDetail>>("${Constants.PRODUCTS}/$id"))
    }

    suspend fun rate(productId: Long, stars: Int, response: (RequestState<ApiBaseResponse<Rating>>) -> Unit) {
        response(RequestState.Loading)
        response(
            client.postApiResponseSync<RateRequest, ApiBaseResponse<Rating>>(
                "${Constants.PRODUCTS}/$productId/rating", RateRequest(stars)
            )
        )
    }

    suspend fun getComments(
        productId: Long,
        page: Int,
        response: (RequestState<ApiPagedResponse<Comment>>) -> Unit
    ) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiPagedResponse<Comment>>("${Constants.PRODUCTS}/$productId/comments") {
            parameter("page", page)
            parameter("perPage", PER_PAGE)
        })
    }

    suspend fun addComment(productId: Long, body: String, response: (RequestState<ApiBaseResponse<Comment>>) -> Unit) {
        response(RequestState.Loading)
        response(
            client.postApiResponseSync<CommentRequest, ApiBaseResponse<Comment>>(
                "${Constants.PRODUCTS}/$productId/comments", CommentRequest(body)
            )
        )
    }

    suspend fun getFavorites(response: (RequestState<ApiBaseResponse<List<ProductSummary>>>) -> Unit) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiBaseResponse<List<ProductSummary>>>(Constants.FAVORITES))
    }

    suspend fun addFavorite(productId: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        response(RequestState.Loading)
        response(client.postApiResponseSync<ApiBaseResponse<Unit?>>("${Constants.FAVORITES}/$productId"))
    }

    suspend fun removeFavorite(productId: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        response(RequestState.Loading)
        response(client.deleteApiResponseSync<ApiBaseResponse<Unit?>>("${Constants.FAVORITES}/$productId"))
    }
}
