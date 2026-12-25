package com.doubleclick.marktinhome.ui.user.screens.cart

import androidx.compose.ui.text.input.TextFieldValue
import com.doubleclick.domain.model.map.LatLng

sealed interface CheckoutEvent {
    data class RecipientName(val value: TextFieldValue) : CheckoutEvent
    data class Phone(val value: TextFieldValue) : CheckoutEvent
    data class AltPhone(val value: TextFieldValue) : CheckoutEvent
    data class Address(val value: TextFieldValue) : CheckoutEvent

    /** The picker moved the pin (or cleared it with `null`). */
    data class Location(val value: LatLng?) : CheckoutEvent
    data object PlaceOrder : CheckoutEvent
    data class Message(val message: String) : CheckoutEvent
}
