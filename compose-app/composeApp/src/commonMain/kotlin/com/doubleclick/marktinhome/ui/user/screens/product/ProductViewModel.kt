package com.doubleclick.marktinhome.ui.user.screens.product

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.cart.AddToCartRequest
import com.doubleclick.domain.usecase.CartUseCase
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.domain.usecase.SellerUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.core.extension.toErrorDisplay
import com.doubleclick.marktinhome.ui.user.screens.cart.CartBadgeUpdates
import com.doubleclick.marktinhome.ui.user.screens.selling.PRODUCT_GONE_KEY
import com.doubleclick.marktinhome.ui.user.screens.selling.ProductChange
import com.doubleclick.marktinhome.ui.user.screens.selling.ProductUpdates
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val MAX_QUANTITY = 99

/**
 * The product page for [productId] (a numeric or legacy id, as the backend accepts both). On my own
 * product it offers Edit and Delete; an edit or a delete made anywhere reaches it through [ProductUpdates].
 */
class ProductViewModel(
    private val catalogUseCase: CatalogUseCase,
    private val cartUseCase: CartUseCase,
    private val sellerUseCase: SellerUseCase,
    settingsManager: SettingsManager,
    private val productId: String
) : BaseViewModel<ProductState, ProductEvent>(ProductState(myId = settingsManager.getUser().id)) {

    private var loading = false
    private var favoriteInFlight = false
    private var ratingInFlight = false
    private var addInFlight = false
    private var deleting = false

    override val state = stateOnStart {
        if (currentState.product == null && currentState.error.isEmpty()) load()
    }

    init {
        screenModelScope.launch {
            ProductUpdates.events.collect { change ->
                val shownId = currentState.product?.id ?: productId.toLongOrNull()
                when (change) {
                    // Changes of other products are not this page's.
                    // The editor's answer is the seller's view: my heart and stars stay mine, and a
                    // colour or size no longer offered is no longer chosen.
                    is ProductChange.Saved -> if (change.product.id == shownId) {
                        updateState {
                            val old = it.product
                            val product = if (old == null) change.product
                            else change.product.copy(isFavorite = old.isFavorite, myRating = old.myRating)
                            it.copy(
                                product = product,
                                selectedColor = it.selectedColor.takeIf { c -> product.colors.any { o -> o.name == c } }.orEmpty(),
                                selectedSize = it.selectedSize.takeIf { s -> s in product.sizes }.orEmpty()
                            )
                        }
                    }
                    is ProductChange.Deleted -> if (change.id == shownId) {
                        updateState { it.copy(isGone = true, confirmDelete = false, message = PRODUCT_GONE_KEY) }
                    }
                }
            }
        }
    }

    override fun onEvent(event: ProductEvent) {
        when (event) {
            ProductEvent.Retry -> load()
            ProductEvent.ToggleFavorite -> toggleFavorite()
            is ProductEvent.Rate -> rate(event.stars)
            is ProductEvent.SelectColor -> updateState {
                it.copy(selectedColor = if (it.selectedColor == event.name) "" else event.name)
            }
            is ProductEvent.SelectSize -> updateState {
                it.copy(selectedSize = if (it.selectedSize == event.size) "" else event.size)
            }
            ProductEvent.Increase -> updateState { it.copy(quantity = (it.quantity + 1).coerceAtMost(MAX_QUANTITY)) }
            ProductEvent.Decrease -> updateState { it.copy(quantity = (it.quantity - 1).coerceAtLeast(1)) }
            ProductEvent.AddToCart -> addToCart()
            ProductEvent.ClearMessage -> updateState { it.copy(message = "") }
            ProductEvent.AskDelete -> if (currentState.canEdit && !deleting) updateState { it.copy(confirmDelete = true) }
            ProductEvent.DismissDelete -> if (!deleting) updateState { it.copy(confirmDelete = false) }
            ProductEvent.ConfirmDelete -> delete()
        }
    }

    /** Deletes my product; every open screen hears it through [ProductUpdates] (this page too: it goes back). */
    private fun delete() {
        val product = currentState.product ?: return
        if (deleting || !currentState.confirmDelete || !currentState.canEdit) return
        // Set before launch: a second tap right behind this one must see it.
        deleting = true
        updateState { it.copy(isDeleting = true) }
        screenModelScope.launch {
            try {
                // Leaving the page does not cancel a delete the user confirmed.
                withContext(NonCancellable) {
                    sellerUseCase.deleteProduct(product.id) { response ->
                        when (response) {
                            is RequestState.Success -> {
                                updateState { it.copy(confirmDelete = false, isDeleting = false) }
                                ProductUpdates.deleted(product.id)
                            }
                            is RequestState.Error -> if (response.code == StatusCode.NotFound) {
                                // Already gone: the other screens let it go too.
                                ProductUpdates.deleted(product.id)
                            } else {
                                updateState {
                                    it.copy(confirmDelete = false, isDeleting = false, message = response.message.screenErrorKey())
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            } finally {
                deleting = false
                updateState { it.copy(isDeleting = false, confirmDelete = false) }
            }
        }
    }

    private fun load() {
        if (loading) return
        loading = true
        screenModelScope.launch {
            try {
                catalogUseCase.getProduct(productId) { response ->
                    when (response) {
                        is RequestState.Loading -> updateState { it.copy(isLoading = true, error = "", notFound = false) }
                        is RequestState.Success -> updateState {
                            it.copy(product = response.data.data, isLoading = false, error = "", notFound = false)
                        }
                        is RequestState.Error -> updateState {
                            it.copy(
                                isLoading = false,
                                error = response.message.screenErrorKey(),
                                notFound = response.code == StatusCode.NotFound
                            )
                        }
                        RequestState.Idle -> Unit
                    }
                }
            } finally {
                loading = false
            }
        }
    }

    /** Flips the heart at once; if the server refuses, flips it back and tells the user. */
    private fun toggleFavorite() {
        val product = currentState.product ?: return
        if (favoriteInFlight) return
        favoriteInFlight = true
        val wanted = !product.isFavorite
        setFavorite(wanted)
        screenModelScope.launch {
            try {
                val answer: (RequestState<*>) -> Unit = { response ->
                    if (response is RequestState.Error) {
                        setFavorite(!wanted)
                        updateState { it.copy(message = response.message.screenErrorKey()) }
                    }
                }
                if (wanted) catalogUseCase.addFavorite(product.id) { answer(it) }
                else catalogUseCase.removeFavorite(product.id) { answer(it) }
            } finally {
                favoriteInFlight = false
            }
        }
    }

    private fun setFavorite(value: Boolean) =
        updateState { it.copy(product = it.product?.copy(isFavorite = value)) }

    private fun rate(stars: Int) {
        val product = currentState.product ?: return
        if (ratingInFlight || stars !in 1..5) return
        // Set before launch: a second tap right behind this one must see it.
        ratingInFlight = true
        updateState { it.copy(isRating = true) }
        screenModelScope.launch {
            try {
                catalogUseCase.rate(product.id, stars) { response ->
                    when (response) {
                        is RequestState.Success -> {
                            val rating = response.data.data
                            updateState {
                                it.copy(
                                    isRating = false,
                                    product = if (rating == null) it.product else it.product?.copy(
                                        avgRating = rating.avgRating,
                                        ratingCount = rating.ratingCount,
                                        myRating = rating.myRating
                                    )
                                )
                            }
                        }
                        is RequestState.Error -> updateState {
                            it.copy(isRating = false, message = response.message.screenErrorKey())
                        }
                        else -> Unit
                    }
                }
            } finally {
                ratingInFlight = false
                updateState { it.copy(isRating = false) }
            }
        }
    }

    private fun addToCart() {
        val product = currentState.product ?: return
        if (addInFlight || !currentState.canAddToCart) return
        val request = AddToCartRequest(
            productId = product.id,
            quantity = currentState.quantity,
            color = currentState.selectedColor.ifEmpty { null },
            size = currentState.selectedSize.ifEmpty { null }
        )
        // Set before launch: a second tap right behind this one must see it.
        addInFlight = true
        updateState { it.copy(isAddingToCart = true) }
        screenModelScope.launch {
            try {
                cartUseCase.add(request) { response ->
                    when (response) {
                        is RequestState.Success -> {
                            CartBadgeUpdates.invalidate()
                            updateState { it.copy(isAddingToCart = false, message = "added_to_cart") }
                        }
                        // A 422 (your own product, a color or size the product does not offer) shows its text.
                        is RequestState.Error -> updateState {
                            val display = response.toErrorDisplay(displayedFields = emptySet())
                            it.copy(isAddingToCart = false, message = display.message.screenErrorKey())
                        }
                        else -> Unit
                    }
                }
            } finally {
                addInFlight = false
                updateState { it.copy(isAddingToCart = false) }
            }
        }
    }
}
