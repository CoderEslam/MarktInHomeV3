package com.doubleclick.marktinhome.home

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

    var trademarksResult: RequestState<ApiBaseResponse<List<Trademark>>> =
        RequestState.Success(ApiBaseResponse(data = Home.Sample.trademarks))
    var adsResult: RequestState<ApiBaseResponse<List<Ad>>> = RequestState.Success(ApiBaseResponse(data = Home.Sample.ads))

    override suspend fun getTrademarks(response: (RequestState<ApiBaseResponse<List<Trademark>>>) -> Unit) {
        response(RequestState.Loading)
        response(trademarksResult)
    }

    override suspend fun getAds(response: (RequestState<ApiBaseResponse<List<Ad>>>) -> Unit) {
        response(RequestState.Loading)
        response(adsResult)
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

    // ---- product page, comments, favorites ----

    var productResult: RequestState<ApiBaseResponse<ProductDetail>> =
        RequestState.Success(ApiBaseResponse(data = ProductDetail()))
    val productDetailRequests = mutableListOf<String>()

    override suspend fun getProduct(id: String, response: (RequestState<ApiBaseResponse<ProductDetail>>) -> Unit) {
        productDetailRequests += id
        response(RequestState.Loading)
        response(productResult)
    }

    var rateResult: RequestState<ApiBaseResponse<Rating>> = RequestState.Success(ApiBaseResponse(data = Rating()))
    val rateCalls = mutableListOf<Pair<Long, Int>>()
    var rateGate: CompletableDeferred<Unit>? = null

    override suspend fun rate(productId: Long, stars: Int, response: (RequestState<ApiBaseResponse<Rating>>) -> Unit) {
        rateCalls += productId to stars
        response(RequestState.Loading)
        rateGate?.await()
        response(rateResult)
    }

    var commentsResult: (Long, Int) -> RequestState<ApiPagedResponse<Comment>> = { _, _ -> RequestState.Success(ApiPagedResponse()) }
    val commentRequests = mutableListOf<Pair<Long, Int>>()
    var commentsGate: CompletableDeferred<Unit>? = null

    override suspend fun getComments(productId: Long, page: Int, response: (RequestState<ApiPagedResponse<Comment>>) -> Unit) {
        commentRequests += productId to page
        response(RequestState.Loading)
        commentsGate?.await()
        response(commentsResult(productId, page))
    }

    var addCommentResult: RequestState<ApiBaseResponse<Comment>> = RequestState.Success(ApiBaseResponse(data = Comment()))
    val addedComments = mutableListOf<String>()

    override suspend fun addComment(productId: Long, body: String, response: (RequestState<ApiBaseResponse<Comment>>) -> Unit) {
        addedComments += body
        response(RequestState.Loading)
        response(addCommentResult)
    }

    var favoritesResult: RequestState<ApiBaseResponse<List<ProductSummary>>> =
        RequestState.Success(ApiBaseResponse(data = emptyList()))
    var favoritesCalls = 0
    var favoritesGate: CompletableDeferred<Unit>? = null

    override suspend fun getFavorites(response: (RequestState<ApiBaseResponse<List<ProductSummary>>>) -> Unit) {
        favoritesCalls++
        val snapshot = favoritesResult // what the server knows when the request arrives
        response(RequestState.Loading)
        favoritesGate?.await()
        response(snapshot)
    }

    var addFavoriteResult: RequestState<ApiBaseResponse<Unit?>> = RequestState.Success(ApiBaseResponse())
    var removeFavoriteResult: RequestState<ApiBaseResponse<Unit?>> = RequestState.Success(ApiBaseResponse())
    var favoriteGate: CompletableDeferred<Unit>? = null
    val favoriteCalls = mutableListOf<String>()

    override suspend fun addFavorite(productId: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        favoriteCalls += "add:$productId"
        response(RequestState.Loading)
        favoriteGate?.await()
        response(addFavoriteResult)
    }

    override suspend fun removeFavorite(productId: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        favoriteCalls += "remove:$productId"
        response(RequestState.Loading)
        favoriteGate?.await()
        response(removeFavoriteResult)
    }
}
