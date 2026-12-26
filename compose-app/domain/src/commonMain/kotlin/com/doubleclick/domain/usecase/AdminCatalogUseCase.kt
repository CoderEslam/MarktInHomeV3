package com.doubleclick.domain.usecase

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

class AdminCatalogUseCase(private val repo: AdminCatalogRepo) {

    suspend fun createCategory(request: CategoryRequest, response: (RequestState<ApiBaseResponse<ParentCategory>>) -> Unit) =
        repo.createCategory(request, response)

    suspend fun updateCategory(id: Long, request: CategoryRequest, response: (RequestState<ApiBaseResponse<ParentCategory>>) -> Unit) =
        repo.updateCategory(id, request, response)

    suspend fun deleteCategory(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        repo.deleteCategory(id, response)

    suspend fun createChildCategory(request: ChildCategoryRequest, response: (RequestState<ApiBaseResponse<ChildCategory>>) -> Unit) =
        repo.createChildCategory(request, response)

    suspend fun updateChildCategory(id: Long, request: ChildCategoryRequest, response: (RequestState<ApiBaseResponse<ChildCategory>>) -> Unit) =
        repo.updateChildCategory(id, request, response)

    suspend fun deleteChildCategory(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        repo.deleteChildCategory(id, response)

    suspend fun createTrademark(request: TrademarkRequest, response: (RequestState<ApiBaseResponse<Trademark>>) -> Unit) =
        repo.createTrademark(request, response)

    suspend fun updateTrademark(id: Long, request: TrademarkRequest, response: (RequestState<ApiBaseResponse<Trademark>>) -> Unit) =
        repo.updateTrademark(id, request, response)

    suspend fun deleteTrademark(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        repo.deleteTrademark(id, response)

    suspend fun createAd(request: AdRequest, response: (RequestState<ApiBaseResponse<Ad>>) -> Unit) =
        repo.createAd(request, response)

    suspend fun updateAd(id: Long, request: AdRequest, response: (RequestState<ApiBaseResponse<Ad>>) -> Unit) =
        repo.updateAd(id, request, response)

    suspend fun deleteAd(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit) =
        repo.deleteAd(id, response)
}
