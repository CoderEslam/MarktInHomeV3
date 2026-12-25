package com.doubleclick.marktinhome.cart

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.cart.Cart
import com.doubleclick.domain.model.cart.CartItem
import com.doubleclick.domain.model.catalog.ProductSummary
import com.doubleclick.domain.usecase.CartUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.product.FakeCartRepo
import com.doubleclick.marktinhome.ui.user.screens.cart.CartBadgeUpdates
import com.doubleclick.marktinhome.ui.user.screens.cart.CartEvent
import com.doubleclick.marktinhome.ui.user.screens.cart.CartViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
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
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CartViewModelTest {

    private val repo = FakeCartRepo()
    private val models = TestScreenModels()

    @AfterTest
    fun tearDown() {
        models.disposeAll()
        Dispatchers.resetMain()
    }

    private fun item(id: Long, quantity: Int = 1, unit: Double = 10.0) = CartItem(
        id = id,
        product = ProductSummary(id = id + 100, name = "Product $id", price = unit),
        quantity = quantity,
        lineTotal = unit * quantity
    )

    private fun cart(vararg items: CartItem) =
        Cart(items = items.toList(), total = items.sumOf { it.lineTotal }, count = items.sumOf { it.quantity })

    private fun ok(cart: Cart): RequestState<ApiBaseResponse<Cart>> = RequestState.Success(ApiBaseResponse(data = cart))

    /**
     * Opens the screen model with a non-immediate main dispatcher (like Voyager's
     * `screenModelScope` on a device) and collects its state so the first load runs.
     */
    private fun TestScope.open(): CartViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val vm = models.create { CartViewModel(CartUseCase(repo)) }
        backgroundScope.launch { vm.state.collect {} }
        runCurrent()
        return vm
    }

    @Test
    fun startsInTheLoadingStateSoTheSkeletonShowsFromTheFirstFrame() {
        assertTrue(com.doubleclick.marktinhome.ui.user.screens.cart.CartState().isLoading)
    }

    @Test
    fun loadsTheCartOnStart() = runTest {
        repo.getResult = ok(cart(item(1, 2), item(2)))
        val vm = open()

        assertFalse(vm.state.value.isLoading)
        assertEquals(2, vm.state.value.cart.items.size)
        assertEquals(30.0, vm.state.value.cart.total)
    }

    @Test
    fun everyAnsweredLoadReloadsTheBadge() = runTest {
        repo.getResult = ok(cart(item(1, 2)))
        val start = CartBadgeUpdates.changes.value
        val vm = open()
        assertEquals(start + 1, CartBadgeUpdates.changes.value)

        vm.onEvent(CartEvent.Refresh)
        runCurrent()
        assertEquals(start + 2, CartBadgeUpdates.changes.value)

        vm.onEvent(CartEvent.Resume)
        runCurrent()
        assertEquals(start + 3, CartBadgeUpdates.changes.value)
    }

    @Test
    fun quantityChangeReplacesCartFromResponse() = runTest {
        repo.getResult = ok(cart(item(1, 1), item(2, 1)))
        val vm = open()
        // The server's answer differs from what a local +1 would give (a price change meanwhile).
        val answered = cart(item(1, 2, unit = 12.5), item(2, 1))
        repo.updateResult = ok(answered)

        vm.onEvent(CartEvent.Increase(1))
        runCurrent()

        assertEquals(listOf(1L to 2), repo.updated)
        assertEquals(answered, vm.state.value.cart)
        assertTrue(vm.state.value.busyItemIds.isEmpty())
    }

    @Test
    fun theRowIsBusyWhileItsUpdateRuns() = runTest {
        repo.getResult = ok(cart(item(1, 1), item(2, 1)))
        val vm = open()
        repo.updateGate = CompletableDeferred()

        vm.onEvent(CartEvent.Increase(1))
        runCurrent()

        assertEquals(setOf(1L), vm.state.value.busyItemIds)
        repo.updateGate!!.complete(Unit)
        runCurrent()
        assertTrue(vm.state.value.busyItemIds.isEmpty())
    }

    @Test
    fun aSecondTapOnTheSameRowWhileItsUpdateRunsSendsOneRequest() = runTest {
        repo.getResult = ok(cart(item(1, 1)))
        val vm = open()
        repo.updateGate = CompletableDeferred()

        // Both taps arrive before the dispatcher runs the first launch.
        vm.onEvent(CartEvent.Increase(1))
        vm.onEvent(CartEvent.Increase(1))
        runCurrent()
        repo.updateGate!!.complete(Unit)
        runCurrent()

        assertEquals(1, repo.updated.size)
    }

    @Test
    fun aSecondRemoveOfTheSameRowWhileItRunsSendsOneRequest() = runTest {
        repo.getResult = ok(cart(item(1, 1), item(2, 1)))
        val vm = open()
        repo.removeGate = CompletableDeferred()

        vm.onEvent(CartEvent.Remove(1))
        vm.onEvent(CartEvent.Remove(1))
        runCurrent()
        repo.removeGate!!.complete(Unit)
        runCurrent()

        assertEquals(1, repo.removed.size)
    }

    @Test
    fun decreasingAtOneDoesNothing() = runTest {
        repo.getResult = ok(cart(item(1, 1)))
        val vm = open()

        vm.onEvent(CartEvent.Decrease(1))
        runCurrent()

        assertTrue(repo.updated.isEmpty())
    }

    @Test
    fun increasingAtNinetyNineDoesNothing() = runTest {
        repo.getResult = ok(cart(item(1, 99)))
        val vm = open()

        vm.onEvent(CartEvent.Increase(1))
        runCurrent()

        assertTrue(repo.updated.isEmpty())
    }

    @Test
    fun removingLastItemShowsEmptyState() = runTest {
        repo.getResult = ok(cart(item(1, 2)))
        val vm = open()
        repo.removeResult = ok(Cart())

        vm.onEvent(CartEvent.Remove(1))
        runCurrent()

        assertEquals(listOf(1L), repo.removed)
        assertTrue(vm.state.value.cart.items.isEmpty())
        assertEquals(0.0, vm.state.value.cart.total)
        assertFalse(vm.state.value.isLoading)
        assertEquals("", vm.state.value.error)
    }

    @Test
    fun aFailedUpdateKeepsTheCartAndShowsTheServerText() = runTest {
        val before = cart(item(1, 1))
        repo.getResult = ok(before)
        val vm = open()
        repo.updateResult = RequestState.Error(ServerMessage.wrap("Not enough stock."), StatusCode.UnProcessableEntity)

        vm.onEvent(CartEvent.Increase(1))
        runCurrent()

        assertEquals(before, vm.state.value.cart)
        assertEquals(ServerMessage.wrap("Not enough stock."), vm.state.value.message)
        assertTrue(vm.state.value.busyItemIds.isEmpty())
    }

    @Test
    fun aFailedLoadShowsTheErrorAndRetryRecovers() = runTest {
        repo.getResult = RequestState.Error("boom", StatusCode.Unknown)
        val vm = open()
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.error)
        assertFalse(vm.state.value.isLoading)

        repo.getResult = ok(cart(item(1)))
        vm.onEvent(CartEvent.Retry)
        runCurrent()

        assertEquals("", vm.state.value.error)
        assertEquals(1, vm.state.value.cart.items.size)
    }

    @Test
    fun resumeBeforeTheFirstLoadAnswersDoesNotLoadAgain() = runTest {
        repo.getGate = CompletableDeferred()
        val vm = open()
        assertEquals(1, repo.getCalls)

        vm.onEvent(CartEvent.Resume)
        runCurrent()

        assertEquals(1, repo.getCalls)
        repo.getGate!!.complete(Unit)
        runCurrent()
    }

    @Test
    fun resumeAfterTheFirstLoadReloadsQuietly() = runTest {
        repo.getResult = ok(cart(item(1)))
        val vm = open()
        repo.getGate = CompletableDeferred()
        repo.getResult = ok(Cart())

        vm.onEvent(CartEvent.Resume)
        runCurrent()

        // Quiet: the rows stay and no skeleton or spinner shows while it runs.
        assertEquals(2, repo.getCalls)
        assertFalse(vm.state.value.isLoading)
        assertFalse(vm.state.value.isRefreshing)
        assertEquals(1, vm.state.value.cart.items.size)
        repo.getGate!!.complete(Unit)
        runCurrent()
        assertTrue(vm.state.value.cart.items.isEmpty())
    }
}
