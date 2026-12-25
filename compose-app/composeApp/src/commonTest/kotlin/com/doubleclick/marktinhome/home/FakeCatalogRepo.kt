package com.doubleclick.marktinhome.home

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.catalog.Comment
import com.doubleclick.domain.model.catalog.Home
import com.doubleclick.domain.model.catalog.ParentCategory
import com.doubleclick.domain.model.catalog.ProductDetail
import com.doubleclick.domain.model.catalog.ProductQuery
import com.doubleclick.domain.model.catalog.ProductSummary
import com.doubleclick.domain.model.catalog.Rating
import com.doubleclick.domain.repo.CatalogRepo
import kotlinx.coroutines.CompletableDeferred

/** Answers every call with the preset result (Loading first, like the real service). */
class FakeCatalogRepo : CatalogRepo {
    var homeResult: RequestState<ApiBaseResponse<Home>> = RequestState.Success(ApiBaseResponse(data = Home.Sample))
    var homeCalls = 0

    /** When set, getHome waits here (after Loading) so a test can look at the in-flight state. */
    var homeGate: CompletableDeferred<Unit>? = null
    var categoriesResult: RequestState<ApiBaseResponse<List<ParentCategory>>> =
        RequestState.Success(ApiBaseResponse(data = Home.Sample.categories))
    var categoriesCalls = 0

    override suspend fun getHome(response: (RequestState<ApiBaseResponse<Home>>) -> Unit) {
        homeCalls++
        response(RequestState.Loading)
        homeGate?.await()
        response(homeResult)
    }

    override suspend fun getCategories(response: (RequestState<ApiBaseResponse<List<ParentCategory>>>) -> Unit) {
        categoriesCalls++
        response(RequestState.Loading)
        response(categoriesResult)
    }

    /** Every getProducts call, in order. */
    val productRequests = mutableListOf<Pair<ProductQuery, Int>>()
    var productsResult: (ProductQuery, Int) -> RequestState<ApiPagedResponse<ProductSummary>> =
        { _, _ -> RequestState.Success(ApiPagedResponse()) }

    /** When set, getProducts waits here (after Loading) so a test can hold a request open. */
    var productsGate: CompletableDeferred<Unit>? = null

    /** Per-request gate: a test holds one request open and releases it later (after Loading). */
    var productsGateFor: (ProductQuery, Int) -> CompletableDeferred<Unit>? = { _, _ -> null }

    override suspend fun getProducts(query: ProductQuery, page: Int, response: (RequestState<ApiPagedResponse<ProductSummary>>) -> Unit) {
        productRequests += query to page
        response(RequestState.Loading)
        productsGate?.await()
        productsGateFor(query, page)?.await()
        response(productsResult(query, page))
    }

    override suspend fun getProduct(id: String, response: (RequestState<ApiBaseResponse<ProductDetail>>) -> Unit) {
        response(RequestState.Success(ApiBaseResponse(data = ProductDetail())))
    }

    override suspend fun rate(productId: Long, stars: Int, response: (RequestState<ApiBaseResponse<Rating>>) -> Unit) {
        response(RequestState.Success(ApiBaseResponse(data = Rating())))
    }

    override suspend fun getComments(productId: Long, page: Int, response: (RequestState<ApiPagedResponse<Comment>>) -> Unit) {
        response(RequestState.Success(ApiPagedResponse()))
    }

    override suspend fun addComment(productId: Long, body: String, response: (RequestState<ApiBaseResponse<Comment>>) -> Unit) {
        response(RequestState.Success(ApiBaseResponse(data = Comment())))
    }

    override suspend fun getFavorites(response: (RequestState<ApiBaseResponse<List<ProductSummary>>>) -> Unit) {
        response(RequestState.Success(ApiBaseResponse(data = emptyList())))
    }

    override suspend fun addFavorite(productId: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        response(RequestState.Success(ApiBaseResponse()))
    }

    override suspend fun removeFavorite(productId: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        response(RequestState.Success(ApiBaseResponse()))
    }
}
