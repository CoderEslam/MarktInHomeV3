package com.doubleclick.marktinhome.ui.user.screens.cart

import androidx.compose.ui.text.input.TextFieldValue
import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.order.CheckoutRequest
import com.doubleclick.domain.usecase.OrderUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.GENERIC_ERROR_KEY
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.core.extension.toErrorDisplay
import kotlinx.coroutines.launch

/** The checkout form of the cart: prefilled from the saved user, one request turns the cart into orders. */
class CheckoutViewModel(
    private val orderUseCase: OrderUseCase,
    settingsManager: SettingsManager
) : BaseViewModel<CheckoutState, CheckoutEvent>(prefilled(settingsManager)) {

    // Set before `launch`: a second tap right behind the first one must see it (Voyager's
    // screenModelScope is not immediate), and it keeps one request per checkout.
    private var placing = false

    override fun onEvent(event: CheckoutEvent) {
        when (event) {
            is CheckoutEvent.RecipientName ->
                updateState { it.copy(recipientName = event.value, fieldErrors = it.fieldErrors - "recipientName") }
            is CheckoutEvent.Phone -> updateState { it.copy(phone = event.value, fieldErrors = it.fieldErrors - "phone") }
            is CheckoutEvent.AltPhone ->
                updateState { it.copy(altPhone = event.value, fieldErrors = it.fieldErrors - "altPhone") }
            is CheckoutEvent.Address -> updateState { it.copy(address = event.value, fieldErrors = it.fieldErrors - "address") }
            is CheckoutEvent.Location ->
                updateState { it.copy(location = event.value, fieldErrors = it.fieldErrors - "latitude") }
            CheckoutEvent.PlaceOrder -> placeOrder()
            is CheckoutEvent.Message -> updateState { it.copy(message = event.message) }
        }
    }

    private fun placeOrder() {
        if (placing || currentState.isPlaced) return
        placing = true
        val form = currentState
        val request = CheckoutRequest(
            recipientName = form.recipientName.text.trim(),
            phone = form.phone.text.trim(),
            altPhone = form.altPhone.text.trim().ifEmpty { null },
            address = form.address.text.trim(),
            latitude = form.location?.lat,
            longitude = form.location?.lng
        )
        updateState { it.copy(isPlacing = true, message = "", fieldErrors = emptyMap()) }
        screenModelScope.launch {
            try {
                orderUseCase.checkout(request) { response ->
                    when (response) {
                        is RequestState.Success -> {
                            val orders = response.data.data.orEmpty()
                            if (orders.isEmpty()) {
                                updateState { it.copy(message = GENERIC_ERROR_KEY) }
                            } else {
                                // The cart is empty on the server now: the badge reloads.
                                CartBadgeUpdates.invalidate()
                                updateState { it.copy(placedOrders = orders) }
                            }
                        }
                        is RequestState.Error -> {
                            // "Your cart is empty." (422): the badge still shows items that are gone.
                            if ("cart" in response.fieldErrors) CartBadgeUpdates.invalidate()
                            updateState {
                                val display = response.toErrorDisplay(FORM_FIELDS)
                                it.copy(
                                    message = display.message.takeIf { m -> m.isNotEmpty() }?.screenErrorKey().orEmpty(),
                                    fieldErrors = display.fieldErrors
                                )
                            }
                        }
                        else -> Unit
                    }
                }
            } finally {
                placing = false
                updateState { it.copy(isPlacing = false) }
            }
        }
    }

    private companion object {
        val FORM_FIELDS = setOf("recipientName", "phone", "altPhone", "address", "latitude")

        fun prefilled(settingsManager: SettingsManager): CheckoutState {
            val user = settingsManager.getUser()
            return CheckoutState(
                recipientName = TextFieldValue(user.name),
                phone = TextFieldValue(user.phone.orEmpty()),
                address = TextFieldValue(user.address.orEmpty())
            )
        }
    }
}
