package com.doubleclick.domain.repo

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

/** Admin-only catalog writes (a non-admin gets a 403). The lists are read through [CatalogRepo]. */
interface AdminCatalogRepo {
    suspend fun createCategory(request: CategoryRequest, response: (RequestState<ApiBaseResponse<ParentCategory>>) -> Unit)
    suspend fun updateCategory(id: Long, request: CategoryRequest, response: (RequestState<ApiBaseResponse<ParentCategory>>) -> Unit)

    /** A category that still has sub-categories or products answers 409. */
    suspend fun deleteCategory(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit)

    suspend fun createChildCategory(request: ChildCategoryRequest, response: (RequestState<ApiBaseResponse<ChildCategory>>) -> Unit)
    suspend fun updateChildCategory(id: Long, request: ChildCategoryRequest, response: (RequestState<ApiBaseResponse<ChildCategory>>) -> Unit)
    suspend fun deleteChildCategory(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit)

    suspend fun createTrademark(request: TrademarkRequest, response: (RequestState<ApiBaseResponse<Trademark>>) -> Unit)
    suspend fun updateTrademark(id: Long, request: TrademarkRequest, response: (RequestState<ApiBaseResponse<Trademark>>) -> Unit)
    suspend fun deleteTrademark(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit)

    suspend fun createAd(request: AdRequest, response: (RequestState<ApiBaseResponse<Ad>>) -> Unit)
    suspend fun updateAd(id: Long, request: AdRequest, response: (RequestState<ApiBaseResponse<Ad>>) -> Unit)
    suspend fun deleteAd(id: Long, response: (RequestState<ApiBaseResponse<Unit?>>) -> Unit)
}
