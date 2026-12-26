package com.doubleclick.marktinhome.ui.user.screens.selling.mine

import com.doubleclick.domain.model.catalog.MyProduct
import com.doubleclick.domain.model.catalog.ProductDetail

data class MyProductsState(
    val items: List<MyProduct> = emptyList(),
    val page: Int = 0,
    val lastPage: Int = 1,
    val total: Int = 0,
    // True from the start: the skeleton only shows when loading is true from the first composition.
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val error: String = "",
    val loadMoreError: String = "",
    /** The product waiting for the seller's yes in "Delete this product?". */
    val pendingDelete: Long? = null,
    /** The delete request is running. */
    val isDeleting: Boolean = false,
    val message: String = "",
    /** The product of an Edit is loading. */
    val isOpeningEditor: Boolean = false,
    /** Loaded for Edit: the screen opens the editor with it, then sends `EditorOpened`. */
    val editorProduct: ProductDetail? = null
) {
    val hasMore: Boolean get() = page in 1 until lastPage
    val showSkeleton: Boolean get() = isLoading && items.isEmpty()
    val isRefreshing: Boolean get() = isLoading && items.isNotEmpty()
}
