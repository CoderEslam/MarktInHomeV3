package com.doubleclick.marktinhome.ui.user.screens.admin.categories

import com.doubleclick.domain.model.catalog.ParentCategory

/** A category or sub-category waiting for the "Delete?" answer. */
data class AdminCategoryDelete(val id: Long, val isChild: Boolean)

data class AdminCategoriesState(
    /** The parent categories in sortOrder, each with its sub-categories. */
    val categories: List<ParentCategory> = emptyList(),
    /** The first load. */
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    /** The first load failed: the error view with Retry. Resource key or ServerMessage text. */
    val error: String = "",
    /** The parents whose sub-categories are showing. */
    val expanded: Set<Long> = emptySet(),
    val pendingDelete: AdminCategoryDelete? = null,
    /** The delete is in flight: further taps are ignored. */
    val isDeleting: Boolean = false,
    /** Resource key or ServerMessage text, shown with `getErrorMessage(isError = true)`. */
    val message: String = ""
)
