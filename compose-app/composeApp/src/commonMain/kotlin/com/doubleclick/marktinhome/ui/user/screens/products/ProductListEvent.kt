package com.doubleclick.marktinhome.ui.user.screens.products

import com.doubleclick.domain.model.catalog.ProductSort

sealed interface ProductListEvent {
    data object LoadMore : ProductListEvent
    data object Retry : ProductListEvent
    data object Refresh : ProductListEvent
    data class ChangeSort(val sort: ProductSort) : ProductListEvent
    data object ClearMessage : ProductListEvent
}
