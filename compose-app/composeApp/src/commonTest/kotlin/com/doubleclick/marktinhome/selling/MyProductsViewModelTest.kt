package com.doubleclick.marktinhome.selling

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.PageMeta
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.catalog.MyProduct
import com.doubleclick.domain.model.catalog.ProductDetail
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.domain.usecase.SellerUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.home.FakeCatalogRepo
import com.doubleclick.marktinhome.ui.user.screens.selling.ProductUpdates
import com.doubleclick.marktinhome.ui.user.screens.selling.mine.MyProductsEvent
import com.doubleclick.marktinhome.ui.user.screens.selling.mine.MyProductsState
import com.doubleclick.marktinhome.ui.user.screens.selling.mine.MyProductsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class MyProductsViewModelTest {

    private val repo = FakeSellerRepo()
    private val catalog = FakeCatalogRepo()
    private val models = TestScreenModels()

    /** A screen left listening by an earlier test would make ProductUpdates drop events. */
    @BeforeTest
    fun noScreenIsStillListening() {
        assertEquals(0, ProductUpdates.subscriptionCount.value, "a ProductUpdates subscriber leaked from an earlier test")
    }

    @AfterTest
    fun tearDown() {
        models.tearDown()
    }

    private fun row(id: Long) = MyProduct(id = id, name = "P$id", price = 10.0, updatedAt = "2026-12-20T10:00:00.000Z")

    private fun page(vararg ids: Long) = RequestState.Success(
        ApiPagedResponse(data = ids.map { row(it) }, meta = PageMeta(1, 20, ids.size, 1))
    )

    private fun TestScope.open(): MyProductsViewModel {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val vm = models.create { MyProductsViewModel(SellerUseCase(repo), CatalogUseCase(catalog)) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        return vm
    }

    @Test
    fun startsLoadingSoTheSkeletonShowsFromTheFirstFrame() {
        assertTrue(MyProductsState().showSkeleton)
    }

    @Test
    fun firstPageThenNext() = runTest {
        repo.myProductsResult = { p ->
            val ids = if (p == 1) (1L..20L) else (21L..25L)
            RequestState.Success(ApiPagedResponse(data = ids.map { row(it) }, meta = PageMeta(p, 20, 25, 2)))
        }
        val vm = open()
        assertEquals(20, vm.state.value.items.size)
        assertTrue(vm.state.value.hasMore)
        assertFalse(vm.state.value.isLoading)

        vm.onEvent(MyProductsEvent.LoadMore)
        assertEquals((1L..25L).toList(), vm.state.value.items.map { it.id })
        assertFalse(vm.state.value.hasMore)
        assertEquals(listOf(1, 2), repo.myProductsPages)
    }

    @Test
    fun anEmptyListAndAFailureShowTheirStates() = runTest {
        repo.myProductsResult = { RequestState.Error("Network error: timeout") }
        val vm = open()
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.error)

        repo.myProductsResult = { page() }
        vm.onEvent(MyProductsEvent.Retry)
        assertEquals("", vm.state.value.error)
        assertTrue(vm.state.value.items.isEmpty())
        assertFalse(vm.state.value.isLoading)
    }

    @Test
    fun newSavedProductAppearsOnceAtTop() = runTest {
        repo.myProductsResult = { page(1, 2) }
        val vm = open()
        val created = ProductDetail(id = 3, name = "New", price = 5.0, lastPrice = 8.0, discount = 37.5, images = listOf("/files/n.jpg"))

        ProductUpdates.saved(created, isNew = true)
        ProductUpdates.saved(created, isNew = true)
        assertEquals(listOf(3L, 1L, 2L), vm.state.value.items.map { it.id })
        assertEquals(3, vm.state.value.total)
        val top = vm.state.value.items.first()
        assertEquals("New", top.name)
        assertEquals(5.0, top.price)
        assertEquals(8.0, top.lastPrice)
        assertEquals("/files/n.jpg", top.imageUrl)

        // An edit changes its row where it is.
        ProductUpdates.saved(ProductDetail(id = 1, name = "Renamed", price = 11.0), isNew = false)
        assertEquals(listOf(3L, 1L, 2L), vm.state.value.items.map { it.id })
        assertEquals("Renamed", vm.state.value.items[1].name)
        assertEquals(11.0, vm.state.value.items[1].price)
    }

    @Test
    fun deletedProductLeavesMyProducts() = runTest {
        repo.myProductsResult = { page(1, 2, 3) }
        val vm = open()

        // Deleted on its own page.
        ProductUpdates.deleted(2)
        assertEquals(listOf(1L, 3L), vm.state.value.items.map { it.id })
        assertEquals(2, vm.state.value.total)

        // Deleted here: asked first, then gone once (the screen's own change comes back to it too).
        vm.onEvent(MyProductsEvent.AskDelete(3))
        assertEquals(3L, vm.state.value.pendingDelete)
        vm.onEvent(MyProductsEvent.ConfirmDelete)
        assertEquals(listOf(3L), repo.deleted)
        assertEquals(listOf(1L), vm.state.value.items.map { it.id })
        assertEquals(1, vm.state.value.total)
        assertNull(vm.state.value.pendingDelete)
        assertFalse(vm.state.value.isDeleting)

        // An id that is not in the list changes nothing.
        ProductUpdates.deleted(99)
        assertEquals(listOf(1L), vm.state.value.items.map { it.id })
        assertEquals(1, vm.state.value.total)
    }

    @Test
    fun deleteFailureKeepsRowWithMessage() = runTest {
        repo.myProductsResult = { page(1, 2) }
        repo.deleteResult = RequestState.Error(ServerMessage.wrap("You can only delete your own products."), StatusCode.Forbidden)
        val vm = open()
        vm.onEvent(MyProductsEvent.AskDelete(2))
        vm.onEvent(MyProductsEvent.ConfirmDelete)
        assertEquals(listOf(1L, 2L), vm.state.value.items.map { it.id })
        assertEquals(ServerMessage.wrap("You can only delete your own products."), vm.state.value.message)
        assertNull(vm.state.value.pendingDelete)
        assertFalse(vm.state.value.isDeleting)

        // Dismissing the question sends nothing.
        vm.onEvent(MyProductsEvent.AskDelete(1))
        vm.onEvent(MyProductsEvent.DismissDelete)
        assertNull(vm.state.value.pendingDelete)
        assertEquals(listOf(2L), repo.deleted)
    }

    @Test
    fun deletingAProductAlreadyGoneSaysSoAndDropsTheRow() = runTest {
        repo.myProductsResult = { page(1, 2) }
        repo.deleteResult = RequestState.Error(ServerMessage.wrap("Product not found."), StatusCode.NotFound)
        val vm = open()
        vm.onEvent(MyProductsEvent.AskDelete(2))
        vm.onEvent(MyProductsEvent.ConfirmDelete)
        assertEquals(listOf(1L), vm.state.value.items.map { it.id })
        assertEquals("product_gone", vm.state.value.message)
        assertNull(vm.state.value.pendingDelete)
        assertFalse(vm.state.value.isDeleting)
    }

    @Test
    fun editLoadsTheWholeProductFirst() = runTest {
        repo.myProductsResult = { page(1, 2) }
        val full = ProductDetail(id = 2, name = "P2", sizes = listOf("M"), descriptionHtml = "<p>Hi</p>")
        catalog.productResult = RequestState.Success(ApiBaseResponse(data = full))
        val vm = open()
        vm.onEvent(MyProductsEvent.Edit(2))
        assertEquals(listOf("2"), catalog.productDetailRequests)
        assertEquals(full, vm.state.value.editorProduct)
        vm.onEvent(MyProductsEvent.EditorOpened)
        assertNull(vm.state.value.editorProduct)

        // Deleted meanwhile: it leaves, with the message.
        catalog.productResult = RequestState.Error(ServerMessage.wrap("Product not found."), StatusCode.NotFound)
        vm.onEvent(MyProductsEvent.Edit(2))
        assertNull(vm.state.value.editorProduct)
        assertEquals("product_gone", vm.state.value.message)
        assertEquals(listOf(1L), vm.state.value.items.map { it.id })
    }
}
