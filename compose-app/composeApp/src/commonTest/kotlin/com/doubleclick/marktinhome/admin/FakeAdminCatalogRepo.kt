package com.doubleclick.marktinhome.admin

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.catalog.Ad
import com.doubleclick.domain.model.catalog.AdRequest
import com.doubleclick.domain.model.catalog.CategoryRequest
import com.doubleclick.domain.model.catalog.ChildCategory
import com.doubleclick.domain.model.catalog.ChildCategoryRequest
import com.doubleclick.domain.model.catalog.ParentCategory
import com.doubleclick.domain.model.catalog.Trademark
import com.doubleclick.domain.model.catalog.TrademarkRequest
import com.doubleclick.domain.repo.AdminCatalogRepo
import kotlinx.coroutines.CompletableDeferred

/** Answers every call with the preset result (Loading first, like the real service) and records what it was sent. */
class FakeAdminCatalogRepo : AdminCatalogRepo {
    var categoryResult: RequestState<ApiBaseResponse<ParentCategory>> =
        RequestState.Success(ApiBaseResponse(data = ParentCategory(id = 9, name = "Toys")))
    var childResult: RequestState<ApiBaseResponse<ChildCategory>> =
        RequestState.Success(ApiBaseResponse(data = ChildCategory(id = 19, parentId = 1, name = "Lego")))
    var trademarkResult: RequestState<ApiBaseResponse<Trademark>> =
        RequestState.Success(ApiBaseResponse(data = Trademark(id = 29, name = "Acme")))
    var adResult: RequestState<ApiBaseResponse<Ad>> =
        RequestState.Success(ApiBaseResponse(data = Ad(id = 39, text = "Sale", imageUrl = "/files/a.png")))
    var deleteResult: RequestState<ApiBaseResponse<Unit?>> = RequestState.Success(ApiBaseResponse())

    /** When set, every write waits here (after Loading) so a test can hold one open. */
    var writeGate: CompletableDeferred<Unit>? = null

    val createdCategories = mutableListOf<CategoryRequest>()
    val updatedCategories = mutableListOf<Pair<Long, CategoryRequest>>()
    val createdChildren = mutableListOf<ChildCategoryRequest>()
    val updatedChildren = mutableListOf<Pair<Long, ChildCategoryRequest>>()
    val createdTrademarks = mutableListOf<TrademarkRequest>()
    val updatedTrademarks = mutableListOf<Pair<Long, TrademarkRequest>>()
    val createdAds = mutableListOf<AdRequest>()
    val updatedAds = mutableListOf<Pair<Long, AdRequest>>()

    /** "category:5", "child:6", "trademark:7", "ad:8". */
    val deleted = mutableListOf<String>()

    private suspend fun <T> answer(result: RequestState<T>, response: (RequestState<T>) -> Unit) {
        response(RequestState.Loading)
        writeGate?.await()
        response(result)
    }

    override suspend fun createCategory(request: CategoryRequest, response: (RequestState<ApiBaseResponse<ParentCategory>>) -> Unit) {
        createdCategories += request
        answer(categoryResult, response)
    }

    override suspend fun updateCategory(id: Long, request: CategoryRequest, response: (RequestState<ApiBaseResponse<ParentCategory>>) -> Unit) {
        updatedCategories += id to request
        answer(categoryResult, response)
    }

    override suspend fun deleteCategory(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        deleted += "category:$id"
        answer(deleteResult, response)
    }

    override suspend fun createChildCategory(request: ChildCategoryRequest, response: (RequestState<ApiBaseResponse<ChildCategory>>) -> Unit) {
        createdChildren += request
        answer(childResult, response)
    }

    override suspend fun updateChildCategory(id: Long, request: ChildCategoryRequest, response: (RequestState<ApiBaseResponse<ChildCategory>>) -> Unit) {
        updatedChildren += id to request
        answer(childResult, response)
    }

    override suspend fun deleteChildCategory(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        deleted += "child:$id"
        answer(deleteResult, response)
    }

    override suspend fun createTrademark(request: TrademarkRequest, response: (RequestState<ApiBaseResponse<Trademark>>) -> Unit) {
        createdTrademarks += request
        answer(trademarkResult, response)
    }

    override suspend fun updateTrademark(id: Long, request: TrademarkRequest, response: (RequestState<ApiBaseResponse<Trademark>>) -> Unit) {
        updatedTrademarks += id to request
        answer(trademarkResult, response)
    }

    override suspend fun deleteTrademark(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        deleted += "trademark:$id"
        answer(deleteResult, response)
    }

    override suspend fun createAd(request: AdRequest, response: (RequestState<ApiBaseResponse<Ad>>) -> Unit) {
        createdAds += request
        answer(adResult, response)
    }

    override suspend fun updateAd(id: Long, request: AdRequest, response: (RequestState<ApiBaseResponse<Ad>>) -> Unit) {
        updatedAds += id to request
        answer(adResult, response)
    }

    override suspend fun deleteAd(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        deleted += "ad:$id"
        answer(deleteResult, response)
    }
}
