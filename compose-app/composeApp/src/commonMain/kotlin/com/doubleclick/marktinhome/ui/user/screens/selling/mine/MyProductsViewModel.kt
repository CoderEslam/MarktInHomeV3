package com.doubleclick.marktinhome.ui.user.screens.selling.mine

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.catalog.MyProduct
import com.doubleclick.domain.model.catalog.ProductDetail
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.domain.usecase.MyProductsPager
import com.doubleclick.domain.usecase.Pager
import com.doubleclick.domain.usecase.SellerUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.ui.user.screens.selling.PRODUCT_GONE_KEY
import com.doubleclick.marktinhome.ui.user.screens.selling.ProductChange
import com.doubleclick.marktinhome.ui.user.screens.selling.ProductUpdates
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Clock

/**
 * The signed-in user's products, the newest first, paged by [MyProductsPager]. A product saved in
 * the editor comes in through [ProductUpdates] (a new one at the top, an edit in its row), and a
 * deleted one leaves, wherever it was deleted.
 */
class MyProductsViewModel(
    private val sellerUseCase: SellerUseCase,
    private val catalogUseCase: CatalogUseCase
) : BaseViewModel<MyProductsState, MyProductsEvent>(MyProductsState()) {

    private val pager = MyProductsPager(sellerUseCase)
    private var loadJob: Job? = null
    private var started = false

    // Set before `launch`: a second tap right behind the first one must see it (Voyager's
    // screenModelScope is not immediate).
    private var deleting = false
    private var openingEditor = false

    override val state = stateOnStart {
        if (!started) {
            started = true
            load()
        }
    }

    init {
        screenModelScope.launch {
            pager.state.collect { paged -> updateState { it.withPage(paged) } }
        }
        screenModelScope.launch {
            ProductUpdates.events.collect { change ->
                when (change) {
                    is ProductChange.Saved -> applySaved(change.product, change.isNew)
                    is ProductChange.Deleted -> pager.mutate { rows -> rows.filterNot { it.id == change.id } }
                }
            }
        }
    }

    override fun onEvent(event: MyProductsEvent) {
        when (event) {
            MyProductsEvent.LoadMore -> screenModelScope.launch { pager.loadMore() }
            MyProductsEvent.Retry -> load()
            MyProductsEvent.Refresh -> load(keepVisibleItems = true)
            is MyProductsEvent.AskDelete -> if (!deleting) updateState { it.copy(pendingDelete = event.productId) }
            MyProductsEvent.DismissDelete -> if (!deleting) updateState { it.copy(pendingDelete = null) }
            MyProductsEvent.ConfirmDelete -> delete()
            MyProductsEvent.ClearMessage -> updateState { it.copy(message = "") }
            is MyProductsEvent.Edit -> openEditor(event.productId)
            MyProductsEvent.EditorOpened -> updateState { it.copy(editorProduct = null) }
        }
    }

    /** Loads the whole product for the editor (a row has only its summary). */
    private fun openEditor(productId: Long) {
        if (openingEditor) return
        openingEditor = true
        updateState { it.copy(isOpeningEditor = true) }
        screenModelScope.launch {
            try {
                catalogUseCase.getProduct(productId.toString()) { response ->
                    when (response) {
                        is RequestState.Success -> response.data.data?.let { product ->
                            updateState { it.copy(editorProduct = product) }
                        }
                        is RequestState.Error -> {
                            if (response.code == StatusCode.NotFound) ProductUpdates.deleted(productId)
                            updateState {
                                it.copy(message = if (response.code == StatusCode.NotFound) PRODUCT_GONE_KEY else response.message.screenErrorKey())
                            }
                        }
                        else -> Unit
                    }
                }
            } finally {
                openingEditor = false
                updateState { it.copy(isOpeningEditor = false) }
            }
        }
    }

    private fun load(keepVisibleItems: Boolean = false) {
        loadJob?.cancel()
        loadJob = screenModelScope.launch { pager.load(Unit, keepVisibleItems) }
    }

    /** Deletes the asked product; the row leaves when [ProductUpdates] says so (on every screen at once). */
    private fun delete() {
        val productId = currentState.pendingDelete ?: return
        if (deleting) return
        deleting = true
        updateState { it.copy(isDeleting = true) }
        screenModelScope.launch {
            try {
                // Leaving the screen does not cancel a delete the user confirmed.
                withContext(NonCancellable) {
                    sellerUseCase.deleteProduct(productId) { response ->
                        when (response) {
                            is RequestState.Success -> ProductUpdates.deleted(productId)
                            is RequestState.Error -> {
                                // Already deleted elsewhere: it leaves all the same, with the product page's message.
                                val gone = response.code == StatusCode.NotFound
                                if (gone) ProductUpdates.deleted(productId)
                                updateState { it.copy(message = if (gone) PRODUCT_GONE_KEY else response.message.screenErrorKey()) }
                            }
                            else -> Unit
                        }
                    }
                }
            } finally {
                deleting = false
                updateState { it.copy(pendingDelete = null, isDeleting = false) }
            }
        }
    }

    /** A new product goes first (once); an edited one changes in its row, keeping its place. */
    private fun applySaved(product: ProductDetail, isNew: Boolean) {
        pager.mutate { rows ->
            val existing = rows.firstOrNull { it.id == product.id }
            val row = product.toRow(createdAt = existing?.createdAt)
            when {
                existing != null -> rows.map { if (it.id == product.id) row else it }
                isNew -> listOf(row) + rows
                // An edit of a product on a page not loaded yet: it comes with that page.
                else -> rows
            }
        }
    }

    private fun ProductDetail.toRow(createdAt: String?): MyProduct {
        val now = Clock.System.now().toString()
        return MyProduct(
            id = id,
            name = name,
            price = price,
            lastPrice = lastPrice,
            discount = discount,
            imageUrl = images.firstOrNull(),
            condition = condition,
            createdAt = createdAt ?: now,
            updatedAt = now
        )
    }

    private fun MyProductsState.withPage(paged: Pager.State<Unit, MyProduct>): MyProductsState {
        val failure = paged.error.takeIf { it.isNotEmpty() }?.screenErrorKey().orEmpty()
        return copy(
            items = paged.items,
            page = paged.page,
            lastPage = paged.lastPage,
            total = paged.total,
            isLoading = paged.isLoading,
            isLoadingMore = paged.isLoadingMore,
            error = if (paged.items.isEmpty()) failure else "",
            message = if (paged.items.isNotEmpty() && failure.isNotEmpty()) failure else message,
            loadMoreError = paged.loadMoreError.takeIf { it.isNotEmpty() }?.screenErrorKey().orEmpty()
        )
    }
}
