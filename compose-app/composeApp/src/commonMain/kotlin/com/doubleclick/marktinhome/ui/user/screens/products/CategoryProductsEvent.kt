package com.doubleclick.marktinhome.ui.user.screens.products

sealed interface CategoryProductsEvent {
    data object Retry : CategoryProductsEvent
}
