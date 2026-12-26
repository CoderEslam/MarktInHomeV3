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
    val message: String = "",
    /** The signed-in user, to tell my own products from others'. */
    val myId: Long = 0,
    /** "Delete this product?" is open. */
    val confirmDelete: Boolean = false,
    /** The delete request is running. */
    val isDeleting: Boolean = false,
    /** Deleted (here or on another screen): the page shows "This product is no longer for sale." and goes back. */
    val isGone: Boolean = false
) {
    /** Edit and Delete in the top bar: only on my own product. */
    val canEdit: Boolean
        get() {
            val sellerId = product?.seller?.id ?: return false
            return myId > 0 && sellerId == myId
        }

    /** "Message seller" is offered on someone else's product only. */
    val canMessageSeller: Boolean
        get() {
            val sellerId = product?.seller?.id ?: return false
            return sellerId > 0 && sellerId != myId
        }

    /** A product that offers colors or sizes needs one of each chosen before it can be added. */
    val canAddToCart: Boolean
        get() {
            val item = product ?: return false
            return !isLoading && !isAddingToCart &&
                    (item.colors.isEmpty() || selectedColor.isNotEmpty()) &&
                    (item.sizes.isEmpty() || selectedSize.isNotEmpty())
        }
}
