package com.doubleclick.marktinhome.checkout

import androidx.compose.ui.text.input.TextFieldValue
import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.map.LatLng
import com.doubleclick.domain.model.order.Order
import com.doubleclick.domain.model.user.User
import com.doubleclick.domain.usecase.OrderUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.ui.user.screens.cart.CartBadgeUpdates
import com.doubleclick.marktinhome.ui.user.screens.cart.CheckoutEvent
import com.doubleclick.marktinhome.ui.user.screens.cart.CheckoutViewModel
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CheckoutViewModelTest {

    private val repo = FakeOrderRepo()
    private val settings = SettingsManager(MapSettings())
    private val models = TestScreenModels()

    @AfterTest
    fun tearDown() {
        models.disposeAll()
        Dispatchers.resetMain()
    }

    /** A non-immediate main dispatcher, like Voyager's `screenModelScope` on a device. */
    private fun TestScope.open(): CheckoutViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        return models.create { CheckoutViewModel(OrderUseCase(repo), settings) }
    }

    private fun CheckoutViewModel.fill() {
        onEvent(CheckoutEvent.RecipientName(TextFieldValue("Ana")))
        onEvent(CheckoutEvent.Phone(TextFieldValue("0100")))
        onEvent(CheckoutEvent.Address(TextFieldValue("1 Main St")))
    }

    @Test
    fun prefillsFromSavedUser() = runTest {
        settings.saveUser(User(id = 5, name = "Ana", phone = "0100", address = "1 Main St"))
        val vm = open()

        assertEquals("Ana", vm.state.value.recipientName.text)
        assertEquals("0100", vm.state.value.phone.text)
        assertEquals("1 Main St", vm.state.value.address.text)
        assertEquals("", vm.state.value.altPhone.text)
    }

    @Test
    fun prefillsEmptyWhenTheUserHasNoPhoneOrAddress() = runTest {
        settings.saveUser(User(id = 5, name = "Ana", phone = null, address = null))
        val vm = open()

        assertEquals("Ana", vm.state.value.recipientName.text)
        assertEquals("", vm.state.value.phone.text)
        assertEquals("", vm.state.value.address.text)
    }

    @Test
    fun placeOrderIgnoresSecondTapWhileRunning() = runTest {
        val vm = open()
        vm.fill()
        repo.gate = CompletableDeferred()

        // Both taps arrive before the dispatcher runs the first launch: only the flag set
        // before `launch` can stop the second one.
        vm.onEvent(CheckoutEvent.PlaceOrder)
        vm.onEvent(CheckoutEvent.PlaceOrder)
        runCurrent()
        assertEquals(1, repo.requests.size)
        assertTrue(vm.state.value.isPlacing)

        repo.gate!!.complete(Unit)
        runCurrent()

        assertEquals(1, repo.requests.size)
        assertEquals(2, vm.state.value.placedOrders.size)
        assertFalse(vm.state.value.isPlacing)
    }

    @Test
    fun theRequestCarriesTheFormAndTheLocationTogether() = runTest {
        val vm = open()
        vm.fill()
        vm.onEvent(CheckoutEvent.AltPhone(TextFieldValue("  ")))
        vm.onEvent(CheckoutEvent.Location(LatLng(30.04, 31.23)))

        vm.onEvent(CheckoutEvent.PlaceOrder)
        runCurrent()

        val sent = repo.requests.single()
        assertEquals("Ana", sent.recipientName)
        assertEquals("0100", sent.phone)
        assertNull(sent.altPhone)
        assertEquals("1 Main St", sent.address)
        assertEquals(30.04, sent.latitude)
        assertEquals(31.23, sent.longitude)
    }

    @Test
    fun noLocationSendsNeitherCoordinate() = runTest {
        val vm = open()
        vm.fill()

        vm.onEvent(CheckoutEvent.PlaceOrder)
        runCurrent()

        assertNull(repo.requests.single().latitude)
        assertNull(repo.requests.single().longitude)
    }

    @Test
    fun checkoutFieldErrorsShowUnderFields() = runTest {
        repo.checkoutResult = RequestState.Error(
            ServerMessage.wrap("Phone is required."),
            StatusCode.UnProcessableEntity,
            fieldErrors = mapOf("phone" to listOf("Phone is required.", "second"))
        )
        val vm = open()
        vm.fill()

        vm.onEvent(CheckoutEvent.PlaceOrder)
        runCurrent()

        assertEquals("Phone is required.", vm.state.value.fieldErrors["phone"])
        assertEquals("", vm.state.value.message)
        assertTrue(vm.state.value.placedOrders.isEmpty())
        assertFalse(vm.state.value.isPlacing)
    }

    @Test
    fun editingAFieldClearsItsError() = runTest {
        repo.checkoutResult = RequestState.Error(
            ServerMessage.wrap("Phone is required."),
            StatusCode.UnProcessableEntity,
            fieldErrors = mapOf("phone" to listOf("Phone is required."))
        )
        val vm = open()
        vm.fill()
        vm.onEvent(CheckoutEvent.PlaceOrder)
        runCurrent()

        vm.onEvent(CheckoutEvent.Phone(TextFieldValue("0111")))

        assertFalse("phone" in vm.state.value.fieldErrors)
    }

    @Test
    fun anEmptyCartShowsAsAMessage() = runTest {
        repo.checkoutResult = RequestState.Error(
            ServerMessage.wrap("Your cart is empty."),
            StatusCode.UnProcessableEntity,
            fieldErrors = mapOf("cart" to listOf("Your cart is empty."))
        )
        val vm = open()
        vm.fill()

        vm.onEvent(CheckoutEvent.PlaceOrder)
        runCurrent()

        assertEquals(ServerMessage.wrap("Your cart is empty."), vm.state.value.message)
        assertTrue(vm.state.value.fieldErrors.isEmpty())
    }

    @Test
    fun anEmptyCartAnswerReloadsTheBadge() = runTest {
        repo.checkoutResult = RequestState.Error(
            ServerMessage.wrap("Your cart is empty."),
            StatusCode.UnProcessableEntity,
            fieldErrors = mapOf("cart" to listOf("Your cart is empty."))
        )
        val vm = open()
        vm.fill()
        val before = CartBadgeUpdates.changes.value

        vm.onEvent(CheckoutEvent.PlaceOrder)
        runCurrent()

        assertEquals(before + 1, CartBadgeUpdates.changes.value)
    }

    @Test
    fun aTransportFailureShowsTheGenericMessageAndAllowsATryAgain() = runTest {
        repo.checkoutResult = RequestState.Error("boom", StatusCode.Unknown)
        val vm = open()
        vm.fill()

        vm.onEvent(CheckoutEvent.PlaceOrder)
        runCurrent()
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.message)
        assertFalse(vm.state.value.isPlacing)

        repo.checkoutResult = RequestState.Success(ApiBaseResponse(data = listOf(Order(id = 9))))
        vm.onEvent(CheckoutEvent.PlaceOrder)
        runCurrent()

        assertEquals(2, repo.requests.size)
        assertEquals(listOf(9L), vm.state.value.placedOrders.map { it.id })
    }

    @Test
    fun onceOrdersArePlacedAnotherTapSendsNothing() = runTest {
        val vm = open()
        vm.fill()
        vm.onEvent(CheckoutEvent.PlaceOrder)
        runCurrent()

        vm.onEvent(CheckoutEvent.PlaceOrder)
        runCurrent()

        assertEquals(1, repo.requests.size)
    }
}
