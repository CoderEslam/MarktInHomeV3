package com.doubleclick.marktinhome.products

import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.PageMeta
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.model.catalog.ProductQuery
import com.doubleclick.domain.model.catalog.ProductSort
import com.doubleclick.domain.model.catalog.ProductSummary
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.home.FakeCatalogRepo
import com.doubleclick.marktinhome.ui.user.screens.products.ProductListEvent
import com.doubleclick.marktinhome.ui.user.screens.products.ProductListState
import com.doubleclick.marktinhome.ui.user.screens.products.ProductListViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ProductListViewModelTest {

    private val repo = FakeCatalogRepo()
    private val models = TestScreenModels()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() {
        models.disposeAll()
        Dispatchers.resetMain()
    }

    private fun products(ids: IntRange) = ids.map { ProductSummary(id = it.toLong(), name = "Item $it", price = it.toDouble()) }

    /** The backend serves [total] products, [perPage] at a time. */
    private fun backendWith(total: Int, perPage: Int = 20) {
        repo.productsResult = { _, page ->
            val from = (page - 1) * perPage + 1
            val to = minOf(page * perPage, total)
            val last = (total + perPage - 1) / perPage
            RequestState.Success(
                ApiPagedResponse(
                    data = if (from <= to) products(from..to) else emptyList(),
                    meta = PageMeta(currentPage = page, perPage = perPage, total = total, lastPage = last)
                )
            )
        }
    }

    private fun TestScope.viewModel(query: ProductQuery = ProductQuery()) =
        models.create { ProductListViewModel(CatalogUseCase(repo), query) }.also { vm ->
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        }

    @Test
    fun startsInTheLoadingStateSoTheSkeletonShowsFromTheFirstFrame() {
        assertTrue(ProductListState().isLoading)
    }

    @Test
    fun loadsThePageOneOnEntry() = runTest {
        backendWith(25)
        val vm = viewModel(ProductQuery(query = "item"))

        assertEquals(listOf(ProductQuery(query = "item") to 1), repo.productRequests)
        assertEquals(20, vm.state.value.items.size)
        assertEquals(25, vm.state.value.total)
        assertEquals(2, vm.state.value.lastPage)
        assertFalse(vm.state.value.isLoading)
    }

    @Test
    fun productListStopsAtLastPageWithoutDuplicates() = runTest {
        backendWith(25)
        val vm = viewModel()

        vm.onEvent(ProductListEvent.LoadMore)
        vm.onEvent(ProductListEvent.LoadMore)
        vm.onEvent(ProductListEvent.LoadMore)

        assertEquals(listOf(1, 2), repo.productRequests.map { it.second })
        assertEquals(25, vm.state.value.items.size)
        assertEquals(25, vm.state.value.items.map { it.id }.toSet().size)
        assertEquals(2, vm.state.value.page)
    }

    @Test
    fun loadMoreTwiceBeforeTheAnswerSendsOneRequest() = runTest {
        backendWith(45)
        val vm = viewModel()
        val gate = CompletableDeferred<Unit>()
        repo.productsGate = gate

        vm.onEvent(ProductListEvent.LoadMore)
        vm.onEvent(ProductListEvent.LoadMore)
        assertTrue(vm.state.value.isLoadingMore)
        assertEquals(listOf(1, 2), repo.productRequests.map { it.second })

        gate.complete(Unit)
        assertFalse(vm.state.value.isLoadingMore)
        assertEquals(40, vm.state.value.items.size)
    }

    @Test
    fun changeSortReloadsFromFirstPage() = runTest {
        backendWith(45)
        val vm = viewModel()
        vm.onEvent(ProductListEvent.LoadMore)
        assertEquals(40, vm.state.value.items.size)

        backendWith(3)
        vm.onEvent(ProductListEvent.ChangeSort(ProductSort.PRICE_ASC))

        val (query, page) = repo.productRequests.last()
        assertEquals(1, page)
        assertEquals(ProductSort.PRICE_ASC, query.sort)
        assertEquals(ProductSort.PRICE_ASC, vm.state.value.sort)
        assertEquals(listOf(1L, 2L, 3L), vm.state.value.items.map { it.id })
    }

    @Test
    fun theSameSortDoesNotReload() = runTest {
        backendWith(5)
        val vm = viewModel()
        vm.onEvent(ProductListEvent.ChangeSort(ProductSort.NEWEST))
        assertEquals(1, repo.productRequests.size)
    }

    @Test
    fun aFailedFirstPageShowsTheErrorAndRetryRecovers() = runTest {
        repo.productsResult = { _, _ -> RequestState.Error("boom") }
        val vm = viewModel()
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.error)
        assertFalse(vm.state.value.isLoading)

        backendWith(5)
        vm.onEvent(ProductListEvent.Retry)
        assertEquals("", vm.state.value.error)
        assertEquals(5, vm.state.value.items.size)
    }

    @Test
    fun aFailedNextPageKeepsTheRowsAndLoadMoreRetriesIt() = runTest {
        backendWith(45)
        val vm = viewModel()
        repo.productsResult = { _, _ -> RequestState.Error(ServerMessage.wrap("Down")) }
        vm.onEvent(ProductListEvent.LoadMore)
        assertEquals(20, vm.state.value.items.size)
        assertEquals(ServerMessage.wrap("Down"), vm.state.value.loadMoreError)
        assertEquals("", vm.state.value.error)

        backendWith(45)
        vm.onEvent(ProductListEvent.LoadMore)
        assertEquals("", vm.state.value.loadMoreError)
        assertEquals(40, vm.state.value.items.size)
        assertEquals(listOf(1, 2, 2), repo.productRequests.map { it.second })
    }

    @Test
    fun refreshKeepsTheRowsUnderTheSpinnerAndReloadsPageOne() = runTest {
        backendWith(45)
        val vm = viewModel()
        vm.onEvent(ProductListEvent.LoadMore)
        val gate = CompletableDeferred<Unit>()
        repo.productsGate = gate

        vm.onEvent(ProductListEvent.Refresh)
        assertTrue(vm.state.value.isLoading)
        assertEquals(40, vm.state.value.items.size)

        gate.complete(Unit)
        assertFalse(vm.state.value.isLoading)
        assertEquals(20, vm.state.value.items.size)
        assertEquals(listOf(1, 2, 1), repo.productRequests.map { it.second })
    }

    @Test
    fun aFailedRefreshKeepsTheRowsAndShowsAMessage() = runTest {
        backendWith(5)
        val vm = viewModel()
        repo.productsResult = { _, _ -> RequestState.Error("boom") }

        vm.onEvent(ProductListEvent.Refresh)
        assertEquals(5, vm.state.value.items.size)
        assertEquals("", vm.state.value.error)
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.message)

        vm.onEvent(ProductListEvent.ClearMessage)
        assertEquals("", vm.state.value.message)
    }

    /** Page 2 repeats some rows of page 1 (the list shifted between requests): no id is shown twice. */
    @Test
    fun overlappingPagesDoNotRepeatRows() = runTest {
        repo.productsResult = { _, page ->
            RequestState.Success(
                ApiPagedResponse(
                    data = if (page == 1) products(1..20) else products(16..25),
                    meta = PageMeta(currentPage = page, perPage = 20, total = 25, lastPage = 2)
                )
            )
        }
        val vm = viewModel()
        vm.onEvent(ProductListEvent.LoadMore)

        val ids = vm.state.value.items.map { it.id }
        assertEquals(ids.toSet().size, ids.size)
        assertEquals((1L..25L).toList(), ids)
    }

    /** The first sort's response arrives after the sort was changed: its rows never land. */
    @Test
    fun aSupersededResponseNeverReplacesTheNewSortsRows() = runTest {
        val oldGate = CompletableDeferred<Unit>()
        repo.productsResult = { query, _ ->
            val ids = if (query.sort == ProductSort.NEWEST) 1..3 else 101..102
            RequestState.Success(
                ApiPagedResponse(data = products(ids), meta = PageMeta(currentPage = 1, perPage = 20, total = ids.count(), lastPage = 1))
            )
        }
        repo.productsGateFor = { query, _ -> if (query.sort == ProductSort.NEWEST) oldGate else null }
        val vm = viewModel()
        assertTrue(vm.state.value.isLoading)

        vm.onEvent(ProductListEvent.ChangeSort(ProductSort.PRICE_ASC))
        assertEquals(listOf(101L, 102L), vm.state.value.items.map { it.id })

        oldGate.complete(Unit)
        assertEquals(listOf(101L, 102L), vm.state.value.items.map { it.id })
        assertEquals(ProductSort.PRICE_ASC, vm.state.value.sort)
        assertEquals(2, vm.state.value.total)
    }
}
