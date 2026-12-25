package com.doubleclick.marktinhome.ui.user.screens.products

import com.doubleclick.domain.model.catalog.ParentCategory

data class CategoryProductsState(
    val category: ParentCategory? = null,
    /** True from the start: the first load shows the loading view from the first frame. */
    val isLoading: Boolean = true,
    val error: String = ""
)
