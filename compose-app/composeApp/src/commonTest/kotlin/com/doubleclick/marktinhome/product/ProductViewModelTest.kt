package com.doubleclick.marktinhome.product

import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.catalog.ColorOption
import com.doubleclick.domain.model.catalog.ProductDetail
import com.doubleclick.domain.model.catalog.Rating
import com.doubleclick.domain.model.user.User
import com.doubleclick.domain.model.user.UserRef
import com.doubleclick.domain.usecase.CartUseCase
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.domain.usecase.SellerUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.russhwolf.settings.MapSettings
import com.doubleclick.marktinhome.home.FakeCatalogRepo
import com.doubleclick.marktinhome.selling.FakeSellerRepo
import com.doubleclick.marktinhome.ui.user.screens.selling.ProductChange
import com.doubleclick.marktinhome.ui.user.screens.selling.ProductUpdates
import com.doubleclick.marktinhome.ui.user.screens.product.ProductEvent
import com.doubleclick.marktinhome.ui.user.screens.product.ProductState
import com.doubleclick.marktinhome.ui.user.screens.product.ProductViewModel
import kotlinx.coroutines.CompletableDeferred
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ProductViewModelTest {

    private val catalog = FakeCatalogRepo()
    private val cart = FakeCartRepo()
    private val seller = FakeSellerRepo()
    // Signed in as user 5.
    private val settings = SettingsManager(MapSettings()).apply { saveSession("tok", User(id = 5, name = "Me")) }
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

    private fun product(
        colors: List<String> = emptyList(),
        sizes: List<String> = emptyList(),
        favorite: Boolean = false
    ) = ProductDetail(
        id = 7,
        name = "Lamp",
        price = 80.0,
        colors = colors.map { ColorOption(it) },
        sizes = sizes,
        isFavorite = favorite,
        avgRating = 3.0,
        ratingCount = 2
    )


    private fun TestScope.open(detail: ProductDetail = product()): ProductViewModel {
        catalog.productResult = RequestState.Success(ApiBaseResponse(data = detail))
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val vm = models.create { ProductViewModel(CatalogUseCase(catalog), CartUseCase(cart), SellerUseCase(seller), settings, "7") }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        return vm
    }

    @Test
    fun startsInTheLoadingStateSoTheSkeletonShowsFromTheFirstFrame() {
        assertTrue(ProductState().isLoading)
    }

    @Test
    fun loadsTheProductByIdOnStart() = runTest {
        val vm = open()
        assertEquals(listOf("7"), catalog.productDetailRequests)
        assertEquals("Lamp", vm.state.value.product?.name)
        assertFalse(vm.state.value.isLoading)
    }

    @Test
    fun aMissingProductShowsTheServerMessageWithoutRetry() = runTest {
        catalog.productResult = RequestState.Error(
            ServerMessage.wrap("Product not found."), code = StatusCode.NotFound
        )
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val vm = models.create { ProductViewModel(CatalogUseCase(catalog), CartUseCase(cart), SellerUseCase(seller), settings, "999") }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

        assertEquals(ServerMessage.wrap("Product not found."), vm.state.value.error)
        assertTrue(vm.state.value.notFound)
        assertFalse(vm.state.value.isLoading)
        assertNull(vm.state.value.product)
    }

    @Test
    fun aNetworkFailureShowsTheGenericKeyAndRetryRecovers() = runTest {
        catalog.productResult = RequestState.Error("Network error: timeout")
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val vm = models.create { ProductViewModel(CatalogUseCase(catalog), CartUseCase(cart), SellerUseCase(seller), settings, "7") }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.error)
        assertFalse(vm.state.value.notFound)

        catalog.productResult = RequestState.Success(ApiBaseResponse(data = product()))
        vm.onEvent(ProductEvent.Retry)
        assertEquals("", vm.state.value.error)
        assertNotNull(vm.state.value.product)
    }

    @Test
    fun favoriteToggleIsOptimisticAndRollsBack() = runTest {
        val vm = open(product(favorite = false))
        catalog.addFavoriteResult = RequestState.Error("Network error: timeout")
        val gate = CompletableDeferred<Unit>()
        catalog.favoriteGate = gate

        vm.onEvent(ProductEvent.ToggleFavorite)
        // Flipped at once, before the server answered.
        assertTrue(vm.state.value.product!!.isFavorite)
        assertEquals(listOf("add:7"), catalog.favoriteCalls)

        gate.complete(Unit)
        assertFalse(vm.state.value.product!!.isFavorite)
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.message)
    }

    @Test
    fun unfavoritingCallsRemoveAndKeepsTheNewValueOnSuccess() = runTest {
        val vm = open(product(favorite = true))
        vm.onEvent(ProductEvent.ToggleFavorite)
        assertEquals(listOf("remove:7"), catalog.favoriteCalls)
        assertFalse(vm.state.value.product!!.isFavorite)
        assertEquals("", vm.state.value.message)
    }

    @Test
    fun aSecondTapWhileTheFavoriteRequestRunsIsIgnored() = runTest {
        val vm = open(product(favorite = false))
        catalog.favoriteGate = CompletableDeferred()
        vm.onEvent(ProductEvent.ToggleFavorite)
        vm.onEvent(ProductEvent.ToggleFavorite)
        assertEquals(listOf("add:7"), catalog.favoriteCalls)
        assertTrue(vm.state.value.product!!.isFavorite)
    }

    @Test
    fun addToCartNeedsColorAndSizeWhenOffered() = runTest {
        val vm = open(product(colors = listOf("Red"), sizes = listOf("M")))
        assertFalse(vm.state.value.canAddToCart)

        vm.onEvent(ProductEvent.SelectColor("Red"))
        assertFalse(vm.state.value.canAddToCart)

        vm.onEvent(ProductEvent.SelectSize("M"))
        assertTrue(vm.state.value.canAddToCart)

        // Adding without a selection never reaches the server.
        vm.onEvent(ProductEvent.SelectSize("M")) // toggles the size off
        assertFalse(vm.state.value.canAddToCart)
        vm.onEvent(ProductEvent.AddToCart)
        assertTrue(cart.added.isEmpty())
    }

    @Test
    fun aProductWithoutOptionsCanBeAddedAtOnce() = runTest {
        val vm = open(product())
        assertTrue(vm.state.value.canAddToCart)
    }

    @Test
    fun addToCartSendsTheSelectionAndShowsTheSnackbarMessage() = runTest {
        val vm = open(product(colors = listOf("Red"), sizes = listOf("M")))
        vm.onEvent(ProductEvent.SelectColor("Red"))
        vm.onEvent(ProductEvent.SelectSize("M"))
        vm.onEvent(ProductEvent.Increase)
        vm.onEvent(ProductEvent.AddToCart)

        val sent = cart.added.single()
        assertEquals(7L, sent.productId)
        assertEquals(2, sent.quantity)
        assertEquals("Red", sent.color)
        assertEquals("M", sent.size)
        assertEquals("added_to_cart", vm.state.value.message)
        assertFalse(vm.state.value.isAddingToCart)
    }

    @Test
    fun noOptionsMeansNullColorAndSize() = runTest {
        val vm = open(product())
        vm.onEvent(ProductEvent.AddToCart)
        val sent = cart.added.single()
        assertNull(sent.color)
        assertNull(sent.size)
        assertEquals(1, sent.quantity)
    }

    @Test
    fun quantityStaysBetween1And99() = runTest {
        val vm = open()
        vm.onEvent(ProductEvent.Decrease)
        assertEquals(1, vm.state.value.quantity)
        repeat(120) { vm.onEvent(ProductEvent.Increase) }
        assertEquals(99, vm.state.value.quantity)
    }

    @Test
    fun addToCartFieldErrorOfYourOwnProductShowsTheServerText() = runTest {
        val vm = open()
        cart.addResult = RequestState.Error(
            ServerMessage.wrap("You can't buy your own product."),
            code = StatusCode.UnProcessableEntity,
            fieldErrors = mapOf("productId" to listOf("You can't buy your own product."))
        )
        vm.onEvent(ProductEvent.AddToCart)

        assertEquals(ServerMessage.wrap("You can't buy your own product."), vm.state.value.message)
        assertFalse(vm.state.value.isAddingToCart)
    }

    @Test
    fun ratingUpdatesFromResponse() = runTest {
        val vm = open()
        catalog.rateResult = RequestState.Success(ApiBaseResponse(data = Rating(avgRating = 4.5, ratingCount = 3, myRating = 5)))
        vm.onEvent(ProductEvent.Rate(5))

        assertEquals(listOf(7L to 5), catalog.rateCalls)
        val shown = vm.state.value.product!!
        assertEquals(4.5, shown.avgRating)
        assertEquals(3, shown.ratingCount)
        assertEquals(5, shown.myRating)
        assertFalse(vm.state.value.isRating)
    }

    @Test
    fun ratingYourOwnProductShowsTheServerMessageAndKeepsTheRating() = runTest {
        val vm = open()
        catalog.rateResult = RequestState.Error(
            ServerMessage.wrap("You can't rate your own product."), code = StatusCode.Forbidden
        )
        vm.onEvent(ProductEvent.Rate(4))

        assertEquals(ServerMessage.wrap("You can't rate your own product."), vm.state.value.message)
        assertEquals(3.0, vm.state.value.product!!.avgRating)
        assertNull(vm.state.value.product!!.myRating)
    }

    @Test
    fun clearMessageEmptiesTheMessage() = runTest {
        val vm = open()
        vm.onEvent(ProductEvent.AddToCart)
        vm.onEvent(ProductEvent.ClearMessage)
        assertEquals("", vm.state.value.message)
    }

    @Test
    fun aSecondAddToCartWhileTheFirstIsInFlightSendsOneRequest() = runTest {
        val vm = open()
        val gate = CompletableDeferred<Unit>()
        cart.addGate = gate
        vm.onEvent(ProductEvent.AddToCart)
        assertTrue(vm.state.value.isAddingToCart)
        vm.onEvent(ProductEvent.AddToCart)
        assertEquals(1, cart.added.size)

        gate.complete(Unit)
        assertFalse(vm.state.value.isAddingToCart)
        assertEquals("added_to_cart", vm.state.value.message)
    }

    @Test
    fun aSecondRateWhileTheFirstIsInFlightSendsOneRequest() = runTest {
        val vm = open()
        val gate = CompletableDeferred<Unit>()
        catalog.rateGate = gate
        vm.onEvent(ProductEvent.Rate(5))
        assertTrue(vm.state.value.isRating)
        vm.onEvent(ProductEvent.Rate(2))
        assertEquals(listOf(7L to 5), catalog.rateCalls)

        gate.complete(Unit)
        assertFalse(vm.state.value.isRating)
        // Free again after the answer.
        vm.onEvent(ProductEvent.Rate(3))
        assertEquals(listOf(7L to 5, 7L to 3), catalog.rateCalls)
    }

    @Test
    fun messageSellerIsOfferedOnlyOnSomeoneElsesProduct() = runTest {
        assertTrue(open(product().copy(seller = UserRef(id = 9, name = "Seller"))).state.value.canMessageSeller)
        models.disposeAll()
        assertFalse(open(product().copy(seller = UserRef(id = 5, name = "Me"))).state.value.canMessageSeller)
        models.disposeAll()
        assertFalse(open(product().copy(seller = UserRef())).state.value.canMessageSeller)
    }

    @Test
    fun openProductPageReactsToDelete() = runTest {
        val vm = open(product().copy(seller = UserRef(id = 9, name = "Seller")))

        // Another product's changes are not this page's.
        ProductUpdates.deleted(8)
        ProductUpdates.saved(product().copy(id = 8, name = "Other"), isNew = false)
        assertFalse(vm.state.value.isGone)
        assertEquals("Lamp", vm.state.value.product?.name)

        // An edit of this one is shown at once.
        ProductUpdates.saved(product().copy(name = "Desk lamp", price = 70.0), isNew = false)
        assertEquals("Desk lamp", vm.state.value.product?.name)
        assertEquals(70.0, vm.state.value.product?.price)

        ProductUpdates.deleted(7)
        assertTrue(vm.state.value.isGone)
        assertEquals("product_gone", vm.state.value.message)
    }

    @Test
    fun aSavedEditKeepsMyHeartAndStarsAndDropsAGoneChoice() = runTest {
        val vm = open(product(colors = listOf("Red", "Blue"), sizes = listOf("M", "L"), favorite = true).copy(myRating = 4))
        vm.onEvent(ProductEvent.SelectColor("Red"))
        vm.onEvent(ProductEvent.SelectSize("L"))

        // The seller's editor hands back the product as the seller sees it: no heart, no stars of mine.
        ProductUpdates.saved(
            product(colors = listOf("Blue"), sizes = listOf("M", "L")).copy(name = "Desk lamp", isFavorite = false, myRating = null),
            isNew = false
        )
        val state = vm.state.value
        assertEquals("Desk lamp", state.product?.name)
        assertEquals(true, state.product?.isFavorite)
        assertEquals(4, state.product?.myRating)
        // Red is no longer offered; L still is.
        assertEquals("", state.selectedColor)
        assertEquals("L", state.selectedSize)

        ProductUpdates.saved(product(colors = listOf("Blue"), sizes = listOf("M")), isNew = false)
        assertEquals("", vm.state.value.selectedSize)
    }

    @Test
    fun deleteFromProductPagePublishes() = runTest {
        val handedBack = mutableListOf<ProductChange>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { ProductUpdates.events.collect { handedBack += it } }
        val vm = open(product().copy(seller = UserRef(id = 5, name = "Me")))
        assertTrue(vm.state.value.canEdit)

        vm.onEvent(ProductEvent.AskDelete)
        assertTrue(vm.state.value.confirmDelete)
        assertTrue(seller.deleted.isEmpty())
        vm.onEvent(ProductEvent.DismissDelete)
        assertFalse(vm.state.value.confirmDelete)

        seller.writeGate = CompletableDeferred()
        vm.onEvent(ProductEvent.AskDelete)
        vm.onEvent(ProductEvent.ConfirmDelete)
        vm.onEvent(ProductEvent.ConfirmDelete)
        assertTrue(vm.state.value.isDeleting)
        assertEquals(listOf(7L), seller.deleted)

        seller.writeGate!!.complete(Unit)
        assertEquals(listOf<ProductChange>(ProductChange.Deleted(7)), handedBack)
        assertTrue(vm.state.value.isGone)
        assertFalse(vm.state.value.isDeleting)
    }

    @Test
    fun aFailedDeleteKeepsThePage() = runTest {
        seller.deleteResult = RequestState.Error(ServerMessage.wrap("Not allowed."), StatusCode.Forbidden)
        val vm = open(product().copy(seller = UserRef(id = 5, name = "Me")))
        vm.onEvent(ProductEvent.AskDelete)
        vm.onEvent(ProductEvent.ConfirmDelete)
        assertFalse(vm.state.value.isGone)
        assertFalse(vm.state.value.confirmDelete)
        assertEquals(ServerMessage.wrap("Not allowed."), vm.state.value.message)
    }

    @Test
    fun editAndDeleteOnlyForMyProduct() = runTest {
        val other = open(product().copy(seller = UserRef(id = 9, name = "Seller")))
        assertFalse(other.state.value.canEdit)
        other.onEvent(ProductEvent.AskDelete)
        other.onEvent(ProductEvent.ConfirmDelete)
        assertFalse(other.state.value.confirmDelete)
        assertTrue(seller.deleted.isEmpty())
        models.disposeAll()

        assertTrue(open(product().copy(seller = UserRef(id = 5, name = "Me"))).state.value.canEdit)
        models.disposeAll()
        // Not before the product is there.
        assertFalse(ProductState(myId = 5).canEdit)
    }
}
