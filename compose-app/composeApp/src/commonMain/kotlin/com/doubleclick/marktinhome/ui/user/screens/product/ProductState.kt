package com.doubleclick.marktinhome.ui.user.screens.product

import com.doubleclick.domain.model.catalog.ProductDetail

data class ProductState(
    val product: ProductDetail? = null,
    // True from the start: Glint's AutoSkeleton only draws the skeleton when loading is true from
    // the first composition.
    val isLoading: Boolean = true,
    /** String-resource key or ServerMessage-marked text; show with `getErrorMessage(isError = true)`. */
    val error: String = "",
    /** The product does not exist (404): the error screen offers Back instead of Retry. */
    val notFound: Boolean = false,
    val selectedColor: String = "",
    val selectedSize: String = "",
    val quantity: Int = 1,
    val isRating: Boolean = false,
    val isAddingToCart: Boolean = false,
    /** One-shot snackbar text (resource key or ServerMessage text), cleared with `ClearMessage`. */
    val message: String = ""
) {
    /** A product that offers colors or sizes needs one of each chosen before it can be added. */
    val canAddToCart: Boolean
        get() {
            val item = product ?: return false
            return !isLoading && !isAddingToCart &&
                    (item.colors.isEmpty() || selectedColor.isNotEmpty()) &&
                    (item.sizes.isEmpty() || selectedSize.isNotEmpty())
        }
}
