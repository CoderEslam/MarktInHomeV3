package com.doubleclick.marktinhome.ui.user.screens.cart

import androidx.compose.ui.text.input.TextFieldValue
import com.doubleclick.domain.model.map.LatLng
import com.doubleclick.domain.model.order.Order

data class CheckoutState(
    val recipientName: TextFieldValue = TextFieldValue(),
    val phone: TextFieldValue = TextFieldValue(),
    val altPhone: TextFieldValue = TextFieldValue(),
    val address: TextFieldValue = TextFieldValue(),
    /** The picked point; sent only together (latitude and longitude), `null` sends neither. */
    val location: LatLng? = null,
    /** A checkout request is in flight: further "place order" taps are ignored. */
    val isPlacing: Boolean = false,
    /** The orders the checkout created (one per seller); not empty means the checkout succeeded. */
    val placedOrders: List<Order> = emptyList(),
    /** Resource key or ServerMessage text (also "Your cart is empty."), shown with `getErrorMessage(isError = true)`. */
    val message: String = "",
    val fieldErrors: Map<String, String> = emptyMap()
) {
    val isPlaced: Boolean get() = placedOrders.isNotEmpty()
}
