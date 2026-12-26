package com.doubleclick.marktinhome.selling

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.catalog.ChildCategory
import com.doubleclick.domain.model.catalog.ColorOption
import com.doubleclick.domain.model.catalog.ColorRequest
import com.doubleclick.domain.model.catalog.NamedRef
import com.doubleclick.domain.model.catalog.ParentCategory
import com.doubleclick.domain.model.catalog.ProductDetail
import com.doubleclick.domain.model.catalog.ProductRequest
import com.doubleclick.domain.model.catalog.Trademark
import com.doubleclick.domain.model.upload.Upload
import com.doubleclick.domain.model.user.UserRef
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.domain.usecase.SellerUseCase
import com.doubleclick.domain.usecase.UploadUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.core.image.PickedImage
import com.doubleclick.marktinhome.home.FakeCatalogRepo
import com.doubleclick.marktinhome.profile.FakeUploadRepo
import com.doubleclick.marktinhome.ui.user.screens.admin.AdminCatalogUpdates
import com.doubleclick.marktinhome.ui.user.screens.groups.post.EditorMedia
import com.doubleclick.marktinhome.ui.user.screens.selling.ProductChange
import com.doubleclick.marktinhome.ui.user.screens.selling.ProductUpdates
import com.doubleclick.marktinhome.ui.user.screens.selling.editor.ProductEditorEvent
import com.doubleclick.marktinhome.ui.user.screens.selling.editor.ProductEditorViewModel
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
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
class ProductEditorViewModelTest {

    private val saved = ProductDetail(id = 70, name = "Lamp")
    private val seller = FakeSellerRepo().apply { saveResult = RequestState.Success(ApiBaseResponse(data = saved)) }
    private val catalog = FakeCatalogRepo().apply {
        categoriesResult = RequestState.Success(
            ApiBaseResponse(
                data = listOf(
                    ParentCategory(1, "Home", children = listOf(ChildCategory(2, 1, "Lights"), ChildCategory(3, 1, "Chairs"))),
                    ParentCategory(4, "Fashion", children = listOf(ChildCategory(5, 4, "Shoes")))
                )
            )
        )
        trademarksResult = RequestState.Success(ApiBaseResponse(data = listOf(Trademark(6, "Ikea"))))
    }
    private val uploads = FakeUploadRepo().apply {
        resultFor = { name -> RequestState.Success(ApiBaseResponse(data = Upload(id = 1, url = "/files/$name"))) }
    }
    private val models = TestScreenModels()

    private val edited = ProductDetail(
        id = 9,
        name = "Lamp",
        descriptionHtml = "<p><b>Nice</b></p>",
        price = 10.5,
        lastPrice = 12.0,
        condition = "USED",
        images = listOf("/files/a.jpg", "/files/b.jpg"),
        colors = listOf(ColorOption("Red", "#FF0000"), ColorOption("Plain")),
        sizes = listOf("M", "L"),
        keywords = "lamp, light",
        trademark = Trademark(6, "Ikea"),
        parentCategory = NamedRef(1, "Home"),
        childCategory = NamedRef(2, "Lights"),
        seller = UserRef(5, "Me")
    )

    /** A screen left listening by an earlier test would make ProductUpdates drop events. */
    @BeforeTest
    fun noScreenIsStillListening() {
        assertEquals(0, ProductUpdates.subscriptionCount.value, "a ProductUpdates subscriber leaked from an earlier test")
        assertEquals(0, AdminCatalogUpdates.subscriptionCount.value, "an AdminCatalogUpdates subscriber leaked from an earlier test")
    }

    @AfterTest
    fun tearDown() {
        models.tearDown()
    }

    private fun photo(name: String) = PickedImage(ByteArray(10), name, "image/jpeg")

    /** A non-immediate main dispatcher, like Voyager's `screenModelScope` on a device. */
    private fun TestScope.open(product: ProductDetail? = null): ProductEditorViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val vm = models.create {
            ProductEditorViewModel(SellerUseCase(seller), CatalogUseCase(catalog), UploadUseCase(uploads), product)
        }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        runCurrent()
        return vm
    }

    /** Everything a new product needs: [photos], a name, Home > Lights and a price. */
    private fun ProductEditorViewModel.fill(vararg photos: String = arrayOf("p1.jpg")) {
        onEvent(ProductEditorEvent.AddPhotos(photos.map { photo(it) }))
        onEvent(ProductEditorEvent.NameChanged("Desk lamp"))
        onEvent(ProductEditorEvent.SelectParentCategory(1))
        onEvent(ProductEditorEvent.SelectChildCategory(2))
        onEvent(ProductEditorEvent.PriceChanged("12.346"))
    }

    @Test
    fun newProductNeedsPhotoNameCategoryAndPrice() = runTest {
        val vm = open()
        vm.onEvent(ProductEditorEvent.Save)
        runCurrent()
        assertTrue(seller.createRequests.isEmpty())
        assertTrue(uploads.uploads.isEmpty())
        assertFalse(vm.state.value.isSaving)
        assertEquals(
            mapOf(
                "images" to "product_photos_needed",
                "name" to "product_name_needed",
                "childCategoryId" to "product_category_needed",
                "price" to "product_price_needed"
            ),
            vm.state.value.fieldErrors
        )

        // A price that is not a number is not a price.
        vm.fill()
        vm.onEvent(ProductEditorEvent.PriceChanged("12,5abc"))
        vm.onEvent(ProductEditorEvent.Save)
        runCurrent()
        assertTrue(seller.createRequests.isEmpty())
        assertEquals(mapOf("price" to "product_price_needed"), vm.state.value.fieldErrors)

        // Typed text is rounded to cents; an empty old price is no old price.
        vm.onEvent(ProductEditorEvent.PriceChanged("12.346"))
        vm.onEvent(ProductEditorEvent.Save)
        runCurrent()
        assertEquals(
            ProductRequest(
                name = "Desk lamp",
                price = 12.35,
                lastPrice = null,
                condition = "NEW",
                childCategoryId = 2,
                images = listOf("/files/p1.jpg")
            ),
            seller.createRequests.single()
        )
    }

    @Test
    fun failedUploadKeepsTheFormAndRetryResumes() = runTest {
        uploads.resultFor = { name ->
            if (name == "p2.jpg" && uploads.uploads.size == 2) RequestState.Error("boom", StatusCode.InternalServerError)
            else RequestState.Success(ApiBaseResponse(data = Upload(id = 1, url = "/files/$name")))
        }
        val vm = open()
        vm.fill("p1.jpg", "p2.jpg", "p3.jpg")
        vm.onEvent(ProductEditorEvent.AddSize("M"))
        vm.onEvent(ProductEditorEvent.Save)
        runCurrent()

        assertTrue(seller.createRequests.isEmpty())
        val after = vm.state.value
        assertEquals("server_error_or_internet_connection_problem", after.message)
        assertFalse(after.isSaving)
        assertEquals("Desk lamp", after.name)
        assertEquals("12.346", after.price)
        assertEquals(2L, after.childCategoryId)
        assertEquals(listOf("M"), after.sizes)
        assertEquals(3, after.photos.size)
        assertEquals("/files/p1.jpg", (after.photos[0] as EditorMedia.Remote).url)
        assertTrue(after.photos[1] is EditorMedia.Local)
        assertTrue(after.photos[2] is EditorMedia.Local)

        vm.onEvent(ProductEditorEvent.Save)
        runCurrent()
        assertEquals(listOf("p1.jpg", "p2.jpg", "p2.jpg", "p3.jpg"), uploads.uploads.map { it.second })
        assertEquals(listOf("/files/p1.jpg", "/files/p2.jpg", "/files/p3.jpg"), seller.createRequests.single().images)
        assertEquals(70L, vm.state.value.savedProductId)
    }

    @Test
    fun saveSendsOnce() = runTest {
        seller.writeGate = CompletableDeferred()
        val vm = open()
        vm.fill()
        vm.onEvent(ProductEditorEvent.Save)
        vm.onEvent(ProductEditorEvent.Save)
        runCurrent()
        assertTrue(vm.state.value.isSaving)
        vm.onEvent(ProductEditorEvent.Save)
        runCurrent()
        assertEquals(1, seller.createRequests.size)
        assertEquals(1, uploads.uploads.size)

        seller.writeGate!!.complete(Unit)
        runCurrent()
        assertEquals(1, seller.createRequests.size)
        assertEquals(70L, vm.state.value.savedProductId)
    }

    @Test
    fun serverFieldErrorsShowOnFields() = runTest {
        seller.saveResult = RequestState.Error(
            ServerMessage.wrap("The given data was invalid."),
            StatusCode.UnProcessableEntity,
            fieldErrors = mapOf(
                "childCategoryId" to listOf("Choose a sub-category."),
                "price" to listOf("The price must be at least 0.01."),
                "colors[1].hex" to listOf("Pick a valid color.")
            )
        )
        val vm = open()
        vm.fill()
        vm.onEvent(ProductEditorEvent.Save)
        runCurrent()
        val state = vm.state.value
        assertEquals("Choose a sub-category.", state.fieldErrors["childCategoryId"])
        assertEquals("The price must be at least 0.01.", state.fieldErrors["price"])
        // A nested key lands on its field: colors[1].hex -> colors.
        assertEquals("Pick a valid color.", state.fieldErrors["colors"])
        assertEquals("", state.message)
        assertNull(state.savedProductId)
        assertFalse(state.isSaving)
    }

    @Test
    fun editStartsFromTheProduct() = runTest {
        val vm = open(edited)
        val state = vm.state.value
        assertTrue(state.isEditing)
        assertEquals(listOf("/files/a.jpg", "/files/b.jpg"), state.photos.map { (it as EditorMedia.Remote).url })
        assertEquals("Lamp", state.name)
        assertEquals("10.5", state.price)
        assertEquals("12", state.lastPrice)
        assertEquals("USED", state.condition)
        assertEquals(1L, state.parentCategoryId)
        assertEquals(2L, state.childCategoryId)
        assertEquals(6L, state.trademarkId)
        assertEquals(listOf(ColorOption("Red", "#FF0000"), ColorOption("Plain")), state.colors)
        assertEquals(listOf("M", "L"), state.sizes)
        assertEquals(listOf("lamp", "light"), state.keywords)
        assertEquals("<p><b>Nice</b></p>", state.descriptionHtml)

        // Saved as it came: nothing uploaded, the same values sent back.
        vm.onEvent(ProductEditorEvent.Save)
        runCurrent()
        assertTrue(uploads.uploads.isEmpty())
        assertTrue(seller.createRequests.isEmpty())
        assertEquals(
            9L to ProductRequest(
                name = "Lamp",
                descriptionHtml = "<p><b>Nice</b></p>",
                price = 10.5,
                lastPrice = 12.0,
                condition = "USED",
                childCategoryId = 2,
                trademarkId = 6,
                images = listOf("/files/a.jpg", "/files/b.jpg"),
                colors = listOf(ColorRequest("Red", "#FF0000"), ColorRequest("Plain", null)),
                sizes = listOf("M", "L"),
                keywords = "lamp,light"
            ),
            seller.updateRequests.single()
        )
    }

    @Test
    fun untouchedEditHasNoDraft() = runTest {
        val vm = open(edited)
        assertFalse(vm.state.value.hasDraft)
        vm.onEvent(ProductEditorEvent.NameChanged("Lamp 2"))
        runCurrent()
        assertTrue(vm.state.value.hasDraft)
        vm.onEvent(ProductEditorEvent.NameChanged("Lamp"))
        runCurrent()
        assertFalse(vm.state.value.hasDraft)

        // The cover changed, then changed back.
        val (first, second) = vm.state.value.photos.map { it.id }
        vm.onEvent(ProductEditorEvent.MovePhotoLeft(second))
        runCurrent()
        assertEquals(listOf(second, first), vm.state.value.photos.map { it.id })
        assertTrue(vm.state.value.hasDraft)
        vm.onEvent(ProductEditorEvent.MovePhotoLeft(first))
        runCurrent()
        assertFalse(vm.state.value.hasDraft)

        // The editor hands back the original HTML while the description is untouched.
        vm.onEvent(ProductEditorEvent.DescriptionChanged("<p><b>Nice</b></p>"))
        runCurrent()
        assertFalse(vm.state.value.hasDraft)

        // A new product is a draft only once something is typed.
        models.disposeAll()
        val fresh = open()
        assertFalse(fresh.state.value.hasDraft)
        fresh.onEvent(ProductEditorEvent.AddSize("M"))
        runCurrent()
        assertTrue(fresh.state.value.hasDraft)
    }

    @Test
    fun descriptionHtmlRoundTrips() = runTest {
        val html = "<p><b>Hi</b></p><ul><li>a</li></ul>"
        val vm = open(edited.copy(descriptionHtml = html))
        assertEquals(html, vm.state.value.descriptionHtml)

        // What DescriptionEditor does: load the product's HTML into richeditor, then save its HTML.
        val rich = RichTextState()
        rich.setHtml(vm.state.value.descriptionHtml)
        vm.onEvent(ProductEditorEvent.DescriptionChanged(rich.toHtml()))
        vm.onEvent(ProductEditorEvent.Save)
        runCurrent()

        val sent = seller.updateRequests.single().second.descriptionHtml.orEmpty()
        assertTrue("<b>" in sent || "<strong>" in sent, "bold was lost: $sent")
        assertTrue("<ul>" in sent, "the list was lost: $sent")
        assertTrue("<li>" in sent, "the list item was lost: $sent")

        // An emptied description is sent as null.
        models.disposeAll()
        val cleared = open(edited)
        cleared.onEvent(ProductEditorEvent.DescriptionChanged(""))
        cleared.onEvent(ProductEditorEvent.Save)
        runCurrent()
        assertNull(seller.updateRequests.last().second.descriptionHtml)
    }

    @Test
    fun duplicateSizesAndKeywordsIgnored() = runTest {
        val vm = open()
        listOf("M", " m ", "", "L").forEach { vm.onEvent(ProductEditorEvent.AddSize(it)) }
        listOf("Lamp", "lamp", "  ", "light").forEach { vm.onEvent(ProductEditorEvent.AddKeyword(it)) }
        vm.onEvent(ProductEditorEvent.AddColor("Red", "#FF0000"))
        vm.onEvent(ProductEditorEvent.AddColor("red", null))
        vm.onEvent(ProductEditorEvent.AddColor("Plain", null))
        runCurrent()
        assertEquals(listOf("M", "L"), vm.state.value.sizes)
        assertEquals(listOf("Lamp", "light"), vm.state.value.keywords)
        assertEquals(listOf(ColorOption("Red", "#FF0000"), ColorOption("Plain")), vm.state.value.colors)

        vm.onEvent(ProductEditorEvent.RemoveSize("M"))
        vm.fill()
        vm.onEvent(ProductEditorEvent.Save)
        runCurrent()
        val sent = seller.createRequests.single()
        assertEquals(listOf("L"), sent.sizes)
        assertEquals("Lamp,light", sent.keywords)
        assertEquals(listOf(ColorRequest("Red", "#FF0000"), ColorRequest("Plain", null)), sent.colors)
    }

    @Test
    fun theSharedPickersPhotoLimitSpeaksOfAProduct() = runTest {
        val vm = open()
        // The images picker is shared with the post editor and reports the post's key.
        vm.onEvent(ProductEditorEvent.Message("post_too_many_photos"))
        runCurrent()
        assertEquals("product_too_many_photos", vm.state.value.message)

        vm.onEvent(ProductEditorEvent.Message(""))
        runCurrent()
        assertEquals("", vm.state.value.message)
    }

    @Test
    fun editorListsReloadAfterAdminChange() = runTest {
        val vm = open()
        assertEquals(listOf(6L), vm.state.value.trademarks.map { it.id })

        catalog.trademarksResult = RequestState.Success(ApiBaseResponse(data = listOf(Trademark(6, "Ikea"), Trademark(7, "Acme"))))
        catalog.categoriesResult = RequestState.Success(ApiBaseResponse(data = listOf(ParentCategory(8, "Books"))))
        AdminCatalogUpdates.changed()
        runCurrent()

        assertEquals(listOf(6L, 7L), vm.state.value.trademarks.map { it.id })
        assertEquals(listOf(8L), vm.state.value.categories.map { it.id })
        assertEquals("", vm.state.value.optionsError)
    }

    @Test
    fun commaBecomesSpace() = runTest {
        // Keywords are saved joined by ",": a chip "a,b" would come back as two, so a comma is a space.
        val vm = open()
        vm.onEvent(ProductEditorEvent.AddKeyword("desk,lamp"))
        vm.onEvent(ProductEditorEvent.AddKeyword(" , "))
        vm.onEvent(ProductEditorEvent.AddKeyword("big, red,,  fan"))
        runCurrent()
        assertEquals(listOf("desk lamp", "big red fan"), vm.state.value.keywords)

        vm.fill()
        vm.onEvent(ProductEditorEvent.Save)
        runCurrent()
        assertEquals("desk lamp,big red fan", seller.createRequests.single().keywords)
    }

    @Test
    fun savePublishesProductUpdates() = runTest {
        val handedBack = mutableListOf<ProductChange>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { ProductUpdates.events.collect { handedBack += it } }
        val vm = open()
        vm.fill()
        vm.onEvent(ProductEditorEvent.Save)
        runCurrent()
        assertEquals(listOf<ProductChange>(ProductChange.Saved(saved, isNew = true)), handedBack)
        assertEquals(70L, vm.state.value.savedProductId)

        handedBack.clear()
        models.disposeAll()
        seller.saveResult = RequestState.Success(ApiBaseResponse(data = edited))
        open(edited).onEvent(ProductEditorEvent.Save)
        runCurrent()
        assertEquals(listOf<ProductChange>(ProductChange.Saved(edited, isNew = false)), handedBack)
    }

    @Test
    fun editOfDeletedProductShowsMessage() = runTest {
        seller.saveResult = RequestState.Error(ServerMessage.wrap("Product not found."), StatusCode.NotFound)
        val handedBack = mutableListOf<ProductChange>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { ProductUpdates.events.collect { handedBack += it } }
        val vm = open(edited)
        vm.onEvent(ProductEditorEvent.Save)
        runCurrent()
        assertEquals("product_gone", vm.state.value.message)
        assertTrue(vm.state.value.isGone)
        assertNull(vm.state.value.savedProductId)
        // My products and the product page let it go too.
        assertEquals(listOf<ProductChange>(ProductChange.Deleted(9)), handedBack)
    }

    @Test
    fun categoriesLoadOnOpenAndAFailureCanBeRetried() = runTest {
        catalog.categoriesResult = RequestState.Error("Network error: timeout")
        val vm = open()
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.optionsError)

        catalog.categoriesResult = RequestState.Success(ApiBaseResponse(data = listOf(ParentCategory(1, "Home", children = listOf(ChildCategory(2, 1, "Lights"))))))
        vm.onEvent(ProductEditorEvent.RetryOptions)
        runCurrent()
        assertEquals("", vm.state.value.optionsError)
        assertEquals(listOf(1L), vm.state.value.categories.map { it.id })
        assertEquals(listOf(6L), vm.state.value.trademarks.map { it.id })

        // Another parent drops a sub-category that is not its own.
        vm.onEvent(ProductEditorEvent.SelectParentCategory(1))
        vm.onEvent(ProductEditorEvent.SelectChildCategory(2))
        vm.onEvent(ProductEditorEvent.SelectParentCategory(4))
        assertNull(vm.state.value.childCategoryId)
    }
}
