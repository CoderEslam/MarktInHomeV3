package com.doubleclick.marktinhome.products

import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.PageMeta
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.catalog.ProductQuery
import com.doubleclick.domain.model.catalog.ProductSort
import com.doubleclick.domain.model.catalog.ProductSummary
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.domain.usecase.ProductPager
import com.doubleclick.marktinhome.home.FakeCatalogRepo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** The pager's own guards, without the ViewModel's job cancellation in front of them. */
@OptIn(ExperimentalCoroutinesApi::class)
class ProductPagerTest {

    private val repo = FakeCatalogRepo()

    private fun page(ids: IntRange) = RequestState.Success(
        ApiPagedResponse(
            data = ids.map { ProductSummary(id = it.toLong()) },
            meta = PageMeta(currentPage = 1, perPage = 20, total = ids.count(), lastPage = 1)
        )
    )

    @Test
    fun aSlowOldQueryCannotOverwriteTheNewerOne() = runTest {
        val oldGate = CompletableDeferred<Unit>()
        repo.productsResult = { query, _ -> if (query.sort == ProductSort.NEWEST) page(1..3) else page(101..102) }
        repo.productsGateFor = { query, _ -> if (query.sort == ProductSort.NEWEST) oldGate else null }
        val pager = ProductPager(CatalogUseCase(repo))

        // Not cancelled: both loads run to the end, the old one answers last.
        launch(UnconfinedTestDispatcher(testScheduler)) { pager.load(ProductQuery(sort = ProductSort.NEWEST)) }
        launch(UnconfinedTestDispatcher(testScheduler)) { pager.load(ProductQuery(sort = ProductSort.PRICE_ASC)) }
        oldGate.complete(Unit)

        assertEquals(listOf(101L, 102L), pager.state.value.items.map { it.id })
        assertEquals(ProductSort.PRICE_ASC, pager.state.value.query?.sort)
    }

    @Test
    fun rowsSharedByTwoPagesAreKeptOnce() = runTest {
        repo.productsResult = { _, p ->
            RequestState.Success(
                ApiPagedResponse(
                    data = (if (p == 1) 1..20 else 16..25).map { ProductSummary(id = it.toLong()) },
                    meta = PageMeta(currentPage = p, perPage = 20, total = 25, lastPage = 2)
                )
            )
        }
        val pager = ProductPager(CatalogUseCase(repo))
        pager.load(ProductQuery())
        pager.loadMore()
        assertEquals((1L..25L).toList(), pager.state.value.items.map { it.id })
    }
}
