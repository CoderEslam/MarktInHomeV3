package com.doubleclick.data.repo

import com.doubleclick.data.remote.AdminCatalogApiService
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

class AdminCatalogRepoImpl(private val apiService: AdminCatalogApiService) : AdminCatalogRepo {

    override suspend fun createCategory(request: CategoryRequest, response: (RequestState<ApiBaseResponse<ParentCategory>>) -> Unit) =
        apiService.createCategory(request, response)

    override suspend fun updateCategory(id: Long, request: CategoryRequest, response: (RequestState<ApiBaseResponse<ParentCategory>>) -> Unit) =
        apiService.updateCategory(id, request, response)

    override suspend fun deleteCategory(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        apiService.deleteCategory(id, response)

    override suspend fun createChildCategory(request: ChildCategoryRequest, response: (RequestState<ApiBaseResponse<ChildCategory>>) -> Unit) =
        apiService.createChildCategory(request, response)

    override suspend fun updateChildCategory(id: Long, request: ChildCategoryRequest, response: (RequestState<ApiBaseResponse<ChildCategory>>) -> Unit) =
        apiService.updateChildCategory(id, request, response)

    override suspend fun deleteChildCategory(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        apiService.deleteChildCategory(id, response)

    override suspend fun createTrademark(request: TrademarkRequest, response: (RequestState<ApiBaseResponse<Trademark>>) -> Unit) =
        apiService.createTrademark(request, response)

    override suspend fun updateTrademark(id: Long, request: TrademarkRequest, response: (RequestState<ApiBaseResponse<Trademark>>) -> Unit) =
        apiService.updateTrademark(id, request, response)

    override suspend fun deleteTrademark(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        apiService.deleteTrademark(id, response)

    override suspend fun createAd(request: AdRequest, response: (RequestState<ApiBaseResponse<Ad>>) -> Unit) =
        apiService.createAd(request, response)

    override suspend fun updateAd(id: Long, request: AdRequest, response: (RequestState<ApiBaseResponse<Ad>>) -> Unit) =
        apiService.updateAd(id, request, response)

    override suspend fun deleteAd(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        apiService.deleteAd(id, response)
}
