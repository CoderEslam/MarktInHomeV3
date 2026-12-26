package com.doubleclick.marktinhome.admin

import com.doubleclick.data.json
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.catalog.Ad
import com.doubleclick.domain.model.catalog.AdRequest
import com.doubleclick.domain.model.catalog.CategoryRequest
import com.doubleclick.domain.model.catalog.ChildCategory
import com.doubleclick.domain.model.catalog.ChildCategoryRequest
import com.doubleclick.domain.model.catalog.ParentCategory
import com.doubleclick.domain.model.catalog.Trademark
import com.doubleclick.domain.model.catalog.TrademarkRequest
import com.doubleclick.domain.usecase.AdminCatalogUseCase
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.domain.usecase.UploadUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.core.image.PickedImage
import com.doubleclick.marktinhome.home.FakeCatalogRepo
import com.doubleclick.marktinhome.profile.FakeUploadRepo
import com.doubleclick.marktinhome.ui.user.screens.admin.AdminCatalogUpdates
import com.doubleclick.marktinhome.ui.user.screens.admin.form.AdminItemFormEvent
import com.doubleclick.marktinhome.ui.user.screens.admin.form.AdminItemFormViewModel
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
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AdminItemFormViewModelTest {

    private val catalog = FakeCatalogRepo()
    private val admin = FakeAdminCatalogRepo()
    private val uploads = FakeUploadRepo()
    private val models = TestScreenModels()
    private val picked = PickedImage(ByteArray(10), "pic.jpg", "image/jpeg")

    @BeforeTest
    fun noScreenIsStillListening() {
        assertEquals(0, AdminCatalogUpdates.subscriptionCount.value, "an AdminCatalogUpdates subscriber leaked from an earlier test")
    }

    @AfterTest
    fun tearDown() {
        models.tearDown()
    }

    private fun TestScope.open(kind: String, item: Any? = null, parentId: Long? = null): AdminItemFormViewModel {
        val itemJson = when (item) {
            null -> null
            is ParentCategory -> json().encodeToString(item)
            is ChildCategory -> json().encodeToString(item)
            is Trademark -> json().encodeToString(item)
            is Ad -> json().encodeToString(item)
            else -> error("unknown item")
        }
        // A non-immediate main dispatcher, like Voyager's `screenModelScope` on a device.
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val vm = models.create {
            AdminItemFormViewModel(CatalogUseCase(catalog), AdminCatalogUseCase(admin), UploadUseCase(uploads), kind, itemJson, parentId)
        }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        runCurrent()
        return vm
    }

    @Test
    fun formUploadsImageThenSaves() = runTest {
        val vm = open("CATEGORY")
        val changes = mutableListOf<Unit>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { AdminCatalogUpdates.events.collect { changes += it } }
        vm.onEvent(AdminItemFormEvent.NameChanged("  Toys "))
        vm.onEvent(AdminItemFormEvent.SortOrderChanged("3"))
        vm.onEvent(AdminItemFormEvent.PickImage(picked))
        vm.onEvent(AdminItemFormEvent.Save)
        runCurrent()

        assertEquals(listOf(Triple(10, "pic.jpg", "image/jpeg")), uploads.uploads)
        assertEquals(listOf(CategoryRequest("Toys", "/files/2026/12/a.png", 3)), admin.createdCategories)
        assertTrue(vm.state.value.saved)
        assertEquals(1, changes.size)
    }

    @Test
    fun aFailedUploadSavesNothing() = runTest {
        uploads.result = RequestState.Error(
            ServerMessage.wrap("This file type isn't allowed."), StatusCode.UnProcessableEntity,
            fieldErrors = mapOf("file" to listOf("This file type isn't allowed."))
        )
        val vm = open("TRADEMARK")
        vm.onEvent(AdminItemFormEvent.NameChanged("Acme"))
        vm.onEvent(AdminItemFormEvent.PickImage(picked))
        vm.onEvent(AdminItemFormEvent.Save)
        runCurrent()

        assertTrue(admin.createdTrademarks.isEmpty())
        assertEquals(ServerMessage.wrap("This file type isn't allowed."), vm.state.value.message)
        assertFalse(vm.state.value.saved)
        assertFalse(vm.state.value.isSaving)
    }

    @Test
    fun aFailedSaveKeepsTheUploadedUrlAndDoesNotUploadAgain() = runTest {
        val vm = open("TRADEMARK")
        val served = admin.trademarkResult
        admin.trademarkResult = RequestState.Error("boom", StatusCode.InternalServerError)
        vm.onEvent(AdminItemFormEvent.NameChanged("Acme"))
        vm.onEvent(AdminItemFormEvent.PickImage(picked))
        vm.onEvent(AdminItemFormEvent.Save)
        runCurrent()
        assertEquals(null, vm.state.value.newImage)
        assertEquals("/files/2026/12/a.png", vm.state.value.imageUrl)

        admin.trademarkResult = served
        vm.onEvent(AdminItemFormEvent.Save)
        runCurrent()
        assertEquals(1, uploads.uploads.size)
        assertEquals(TrademarkRequest("Acme", "/files/2026/12/a.png"), admin.createdTrademarks.last())
        assertTrue(vm.state.value.saved)
    }

    @Test
    fun duplicateTrademarkShowsOnName() = runTest {
        val vm = open("TRADEMARK")
        val text = "A trademark with this name already exists."
        admin.trademarkResult = RequestState.Error(ServerMessage.wrap(text), StatusCode.Conflict)
        vm.onEvent(AdminItemFormEvent.NameChanged("Acme"))
        vm.onEvent(AdminItemFormEvent.Save)
        runCurrent()

        assertEquals(text, vm.state.value.fieldErrors["name"])
        assertEquals("", vm.state.value.message)
        assertFalse(vm.state.value.saved)

        // Typing in the field clears its error.
        vm.onEvent(AdminItemFormEvent.NameChanged("Acme 2"))
        runCurrent()
        assertTrue(vm.state.value.fieldErrors.isEmpty())
    }

    @Test
    fun anAdConflictShowsAsTheMessage() = runTest {
        // The AD form has no name field, so a 409 there must reach the message.
        val vm = open("AD", Ad(id = 5, text = "Old", imageUrl = "/files/old.png"))
        val text = "That conflicts with a recent change. Please try again."
        admin.adResult = RequestState.Error(ServerMessage.wrap(text), StatusCode.Conflict)
        vm.onEvent(AdminItemFormEvent.TextChanged("New"))
        vm.onEvent(AdminItemFormEvent.Save)
        runCurrent()

        assertEquals(ServerMessage.wrap(text), vm.state.value.message)
        assertTrue(vm.state.value.fieldErrors.isEmpty())
        assertFalse(vm.state.value.saved)
    }

    @Test
    fun childFormNeedsParent() = runTest {
        catalog.categoriesResult = RequestState.Success(
            ApiBaseResponse(data = listOf(ParentCategory(id = 1, name = "Toys"), ParentCategory(id = 2, name = "Books")))
        )
        val vm = open("CHILD")
        assertEquals(listOf("Toys", "Books"), vm.state.value.parents.map { it.name })

        vm.onEvent(AdminItemFormEvent.NameChanged("Lego"))
        vm.onEvent(AdminItemFormEvent.Save)
        runCurrent()
        assertEquals("admin_parent_required", vm.state.value.fieldErrors["parentId"])
        assertTrue(admin.createdChildren.isEmpty())

        vm.onEvent(AdminItemFormEvent.ParentChosen(2))
        runCurrent()
        assertTrue(vm.state.value.fieldErrors.isEmpty())
        vm.onEvent(AdminItemFormEvent.Save)
        runCurrent()
        assertEquals(listOf(ChildCategoryRequest(2, "Lego", null)), admin.createdChildren)
        assertTrue(vm.state.value.saved)
    }

    @Test
    fun addSubCategoryStartsWithItsParent() = runTest {
        val vm = open("CHILD", parentId = 1)
        assertEquals(1L, vm.state.value.parentId)
        vm.onEvent(AdminItemFormEvent.NameChanged("Lego"))
        vm.onEvent(AdminItemFormEvent.Save)
        runCurrent()
        assertEquals(listOf(ChildCategoryRequest(1, "Lego", null)), admin.createdChildren)
    }

    @Test
    fun adNeedsImage() = runTest {
        val vm = open("AD")
        vm.onEvent(AdminItemFormEvent.TextChanged("Big sale"))
        vm.onEvent(AdminItemFormEvent.Save)
        runCurrent()
        assertEquals("admin_ad_image_required", vm.state.value.fieldErrors["imageUrl"])
        assertTrue(admin.createdAds.isEmpty())
        assertTrue(uploads.uploads.isEmpty())

        vm.onEvent(AdminItemFormEvent.PickImage(picked))
        vm.onEvent(AdminItemFormEvent.Save)
        runCurrent()
        assertEquals(listOf(AdRequest("Big sale", "/files/2026/12/a.png")), admin.createdAds)
        assertTrue(vm.state.value.saved)
    }

    @Test
    fun anAdsTextIsOptional() = runTest {
        val vm = open("AD", Ad(id = 5, text = "Old", imageUrl = "/files/old.png"))
        vm.onEvent(AdminItemFormEvent.TextChanged("  "))
        vm.onEvent(AdminItemFormEvent.Save)
        runCurrent()
        assertEquals(listOf(5L to AdRequest(null, "/files/old.png")), admin.updatedAds)
    }

    @Test
    fun editingStartsFromTheItemAndUpdatesIt() = runTest {
        val vm = open("CATEGORY", ParentCategory(id = 7, name = "Toys", imageUrl = "/files/t.png", sortOrder = 4))
        with(vm.state.value) {
            assertEquals("Toys", name)
            assertEquals("4", sortOrder)
            assertEquals("/files/t.png", imageUrl)
            assertEquals(7L, itemId)
            assertFalse(hasDraft)
        }
        vm.onEvent(AdminItemFormEvent.NameChanged("Toys & Games"))
        runCurrent()
        assertTrue(vm.state.value.hasDraft)
        vm.onEvent(AdminItemFormEvent.Save)
        runCurrent()
        assertEquals(listOf(7L to CategoryRequest("Toys & Games", "/files/t.png", 4)), admin.updatedCategories)
        assertTrue(admin.createdCategories.isEmpty())
    }

    @Test
    fun editingAChildKeepsItsParent() = runTest {
        val vm = open("CHILD", ChildCategory(id = 3, parentId = 1, name = "Lego", imageUrl = null))
        vm.onEvent(AdminItemFormEvent.ParentChosen(2))
        vm.onEvent(AdminItemFormEvent.Save)
        runCurrent()
        assertEquals(listOf(3L to ChildCategoryRequest(2, "Lego", null)), admin.updatedChildren)
    }

    @Test
    fun renamingATrademark() = runTest {
        val vm = open("TRADEMARK", Trademark(id = 4, name = "Acme", imageUrl = "/files/x.png"))
        vm.onEvent(AdminItemFormEvent.NameChanged("Acme Co"))
        vm.onEvent(AdminItemFormEvent.RemoveImage)
        vm.onEvent(AdminItemFormEvent.Save)
        runCurrent()
        assertEquals(listOf(4L to TrademarkRequest("Acme Co", null)), admin.updatedTrademarks)
    }

    @Test
    fun blankNameAndBadSortOrderAreRefusedBeforeSending() = runTest {
        val vm = open("CATEGORY")
        vm.onEvent(AdminItemFormEvent.SortOrderChanged("x"))
        vm.onEvent(AdminItemFormEvent.Save)
        runCurrent()
        assertEquals("admin_name_empty", vm.state.value.fieldErrors["name"])
        assertEquals("admin_sort_invalid", vm.state.value.fieldErrors["sortOrder"])
        assertTrue(admin.createdCategories.isEmpty())
    }

    @Test
    fun serverFieldErrorsShowUnderTheirFields() = runTest {
        val vm = open("CATEGORY")
        admin.categoryResult = RequestState.Error(
            ServerMessage.wrap("The name must not be blank."), StatusCode.UnProcessableEntity,
            fieldErrors = mapOf("name" to listOf("The name must not be blank."), "imageUrl" to listOf("Use one of your own uploads."))
        )
        vm.onEvent(AdminItemFormEvent.NameChanged("Toys"))
        vm.onEvent(AdminItemFormEvent.Save)
        runCurrent()
        assertEquals("The name must not be blank.", vm.state.value.fieldErrors["name"])
        assertEquals("Use one of your own uploads.", vm.state.value.fieldErrors["imageUrl"])
        assertEquals("", vm.state.value.message)
    }

    @Test
    fun forbiddenSaveShowsServerMessage() = runTest {
        val vm = open("CATEGORY")
        admin.categoryResult = RequestState.Error(ServerMessage.wrap("Only admins can do this."), StatusCode.Forbidden)
        vm.onEvent(AdminItemFormEvent.NameChanged("Toys"))
        vm.onEvent(AdminItemFormEvent.Save)
        runCurrent()
        assertEquals(ServerMessage.wrap("Only admins can do this."), vm.state.value.message)
        assertFalse(vm.state.value.saved)
        assertFalse(vm.state.value.isSaving)
    }

    @Test
    fun saveSendsOnce() = runTest {
        val vm = open("CATEGORY")
        admin.writeGate = CompletableDeferred()
        vm.onEvent(AdminItemFormEvent.NameChanged("Toys"))
        vm.onEvent(AdminItemFormEvent.Save)
        vm.onEvent(AdminItemFormEvent.Save)
        runCurrent()
        assertEquals(1, admin.createdCategories.size)
        admin.writeGate!!.complete(Unit)
        runCurrent()
        assertTrue(vm.state.value.saved)
        vm.onEvent(AdminItemFormEvent.Save)
        runCurrent()
        assertEquals(1, admin.createdCategories.size)
    }
}
