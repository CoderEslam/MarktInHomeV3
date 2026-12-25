package com.doubleclick.marktinhome.ui.user.screens.favorites

import com.doubleclick.domain.model.catalog.ProductSummary

data class FavoritesState(
    val items: List<ProductSummary> = emptyList(),
    // True from the start: the skeleton only shows when loading is true from the first composition.
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String = "",
    val message: String = ""
)
