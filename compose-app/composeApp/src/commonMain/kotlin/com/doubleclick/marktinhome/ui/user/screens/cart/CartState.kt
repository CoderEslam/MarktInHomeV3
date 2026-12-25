package com.doubleclick.marktinhome.ui.user.screens.cart

import com.doubleclick.domain.model.cart.Cart
import com.doubleclick.domain.model.cart.CartItem
import com.doubleclick.domain.model.catalog.ProductSummary

data class CartState(
    val cart: Cart = Cart(),
    // True from the start: Glint's AutoSkeleton only draws the skeleton when loading is true from
    // the first composition.
    val isLoading: Boolean = true,
    /** A pull-to-refresh reload is running; shown by the pull indicator, not [isLoading]. */
    val isRefreshing: Boolean = false,
    /** Items whose quantity change or removal is in flight: their controls are disabled. */
    val busyItemIds: Set<Long> = emptySet(),
    /** String-resource key or ServerMessage-marked text; show with `getErrorMessage(isError = true)`. */
    val error: String = "",
    /** One-shot snackbar text (resource key or ServerMessage text), cleared with `ClearMessage`. */
    val message: String = ""
) {
    /** The cart's own total may not be changed while a row is still being updated. */
    val canCheckout: Boolean get() = !isLoading && cart.items.isNotEmpty() && busyItemIds.isEmpty()

    companion object {
        /** Stand-in rows for the loading skeleton. */
        val Sample = Cart(
            items = List(3) {
                CartItem(
                    id = -(it + 1).toLong(),
                    product = ProductSummary(id = -(it + 1).toLong(), name = "Product name", price = 25.0),
                    quantity = 1,
                    size = "M",
                    lineTotal = 25.0
                )
            },
            total = 75.0,
            count = 3
        )
    }
}
