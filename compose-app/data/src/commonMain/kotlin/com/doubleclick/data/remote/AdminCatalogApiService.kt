package com.doubleclick.data.remote

import com.doubleclick.data.Constants
import com.doubleclick.data.deleteApiResponseSync
import com.doubleclick.data.postApiResponseSync
import com.doubleclick.data.putApiResponseSync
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
import io.ktor.client.HttpClient

class AdminCatalogApiService(private val client: HttpClient) {

    suspend fun createCategory(request: CategoryRequest, response: (RequestState<ApiBaseResponse<ParentCategory>>) -> Unit) {
        response(RequestState.Loading)
        response(client.postApiResponseSync<CategoryRequest, ApiBaseResponse<ParentCategory>>(Constants.ADMIN_CATEGORIES, request))
    }

    suspend fun updateCategory(id: Long, request: CategoryRequest, response: (RequestState<ApiBaseResponse<ParentCategory>>) -> Unit) {
        response(RequestState.Loading)
        response(client.putApiResponseSync<CategoryRequest, ApiBaseResponse<ParentCategory>>("${Constants.ADMIN_CATEGORIES}/$id", request))
    }

    suspend fun deleteCategory(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        response(RequestState.Loading)
        response(client.deleteApiResponseSync<ApiBaseResponse<Unit?>>("${Constants.ADMIN_CATEGORIES}/$id"))
    }

    suspend fun createChildCategory(request: ChildCategoryRequest, response: (RequestState<ApiBaseResponse<ChildCategory>>) -> Unit) {
        response(RequestState.Loading)
        response(client.postApiResponseSync<ChildCategoryRequest, ApiBaseResponse<ChildCategory>>(Constants.ADMIN_CHILD_CATEGORIES, request))
    }

    suspend fun updateChildCategory(id: Long, request: ChildCategoryRequest, response: (RequestState<ApiBaseResponse<ChildCategory>>) -> Unit) {
        response(RequestState.Loading)
        response(client.putApiResponseSync<ChildCategoryRequest, ApiBaseResponse<ChildCategory>>("${Constants.ADMIN_CHILD_CATEGORIES}/$id", request))
    }

    suspend fun deleteChildCategory(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        response(RequestState.Loading)
        response(client.deleteApiResponseSync<ApiBaseResponse<Unit?>>("${Constants.ADMIN_CHILD_CATEGORIES}/$id"))
    }

    suspend fun createTrademark(request: TrademarkRequest, response: (RequestState<ApiBaseResponse<Trademark>>) -> Unit) {
        response(RequestState.Loading)
        response(client.postApiResponseSync<TrademarkRequest, ApiBaseResponse<Trademark>>(Constants.ADMIN_TRADEMARKS, request))
    }

    suspend fun updateTrademark(id: Long, request: TrademarkRequest, response: (RequestState<ApiBaseResponse<Trademark>>) -> Unit) {
        response(RequestState.Loading)
        response(client.putApiResponseSync<TrademarkRequest, ApiBaseResponse<Trademark>>("${Constants.ADMIN_TRADEMARKS}/$id", request))
    }

    suspend fun deleteTrademark(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        response(RequestState.Loading)
        response(client.deleteApiResponseSync<ApiBaseResponse<Unit?>>("${Constants.ADMIN_TRADEMARKS}/$id"))
    }

    suspend fun createAd(request: AdRequest, response: (RequestState<ApiBaseResponse<Ad>>) -> Unit) {
        response(RequestState.Loading)
        response(client.postApiResponseSync<AdRequest, ApiBaseResponse<Ad>>(Constants.ADMIN_ADS, request))
    }

    suspend fun updateAd(id: Long, request: AdRequest, response: (RequestState<ApiBaseResponse<Ad>>) -> Unit) {
        response(RequestState.Loading)
        response(client.putApiResponseSync<AdRequest, ApiBaseResponse<Ad>>("${Constants.ADMIN_ADS}/$id", request))
    }

    suspend fun deleteAd(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) {
        response(RequestState.Loading)
        response(client.deleteApiResponseSync<ApiBaseResponse<Unit?>>("${Constants.ADMIN_ADS}/$id"))
    }
}
