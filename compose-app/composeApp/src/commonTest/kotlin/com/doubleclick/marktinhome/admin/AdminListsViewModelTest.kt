package com.doubleclick.marktinhome.admin

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.catalog.Ad
import com.doubleclick.domain.model.catalog.ChildCategory
import com.doubleclick.domain.model.catalog.ParentCategory
import com.doubleclick.domain.model.catalog.Trademark
import com.doubleclick.domain.usecase.AdminCatalogUseCase
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.home.FakeCatalogRepo
import com.doubleclick.marktinhome.ui.user.screens.admin.AdminCatalogUpdates
import com.doubleclick.marktinhome.ui.user.screens.admin.ads.AdminAdsEvent
import com.doubleclick.marktinhome.ui.user.screens.admin.ads.AdminAdsViewModel
import com.doubleclick.marktinhome.ui.user.screens.admin.categories.AdminCategoriesEvent
import com.doubleclick.marktinhome.ui.user.screens.admin.categories.AdminCategoriesViewModel
import com.doubleclick.marktinhome.ui.user.screens.admin.trademarks.AdminTrademarksEvent
import com.doubleclick.marktinhome.ui.user.screens.admin.trademarks.AdminTrademarksViewModel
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
class AdminListsViewModelTest {

    private val catalog = FakeCatalogRepo()
    private val admin = FakeAdminCatalogRepo()
    private val models = TestScreenModels()

    private val lego = ChildCategory(id = 11, parentId = 1, name = "Lego")
    private val cars = ChildCategory(id = 12, parentId = 1, name = "Cars")
    private val toys = ParentCategory(id = 1, name = "Toys", sortOrder = 2, children = listOf(lego, cars))
    private val electronics = ParentCategory(id = 2, name = "Electronics", sortOrder = 1)

    @BeforeTest
    fun noScreenIsStillListening() {
        assertEquals(0, AdminCatalogUpdates.subscriptionCount.value, "an AdminCatalogUpdates subscriber leaked from an earlier test")
    }

    @AfterTest
    fun tearDown() {
        models.tearDown()
    }

    private fun TestScope.categories(): AdminCategoriesViewModel {
        catalog.categoriesResult = RequestState.Success(ApiBaseResponse(data = listOf(toys, electronics)))
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val vm = models.create { AdminCategoriesViewModel(CatalogUseCase(catalog), AdminCatalogUseCase(admin)) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        runCurrent()
        return vm
    }

    @Test
    fun categoriesLoadWithChildren() = runTest {
        val vm = categories()
        with(vm.state.value) {
            assertFalse(isLoading)
            // In sortOrder, whatever order the server sent.
            assertEquals(listOf("Electronics", "Toys"), categories.map { it.name })
            assertEquals(listOf("Lego", "Cars"), categories.last().children.map { it.name })
            assertTrue(expanded.isEmpty())
        }
        vm.onEvent(AdminCategoriesEvent.ToggleExpanded(1))
        runCurrent()
        assertEquals(setOf(1L), vm.state.value.expanded)
        vm.onEvent(AdminCategoriesEvent.ToggleExpanded(1))
        runCurrent()
        assertTrue(vm.state.value.expanded.isEmpty())
    }

    @Test
    fun aFailedLoadShowsTheErrorAndRetryRecovers() = runTest {
        catalog.categoriesResult = RequestState.Error("boom", StatusCode.Unknown)
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val vm = models.create { AdminCategoriesViewModel(CatalogUseCase(catalog), AdminCatalogUseCase(admin)) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        runCurrent()
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.error)

        catalog.categoriesResult = RequestState.Success(ApiBaseResponse(data = listOf(toys)))
        vm.onEvent(AdminCategoriesEvent.Retry)
        runCurrent()
        assertEquals("", vm.state.value.error)
        assertEquals(1, vm.state.value.categories.size)
    }

    @Test
    fun categoryInUseShowsServerMessage() = runTest {
        val vm = categories()
        val text = "Move or delete this category's products first."
        admin.deleteResult = RequestState.Error(ServerMessage.wrap(text), StatusCode.Conflict)

        vm.onEvent(AdminCategoriesEvent.AskDelete(id = 2, isChild = false))
        runCurrent()
        assertEquals(2L, vm.state.value.pendingDelete?.id)
        vm.onEvent(AdminCategoriesEvent.ConfirmDelete)
        runCurrent()

        assertEquals(listOf("category:2"), admin.deleted)
        assertEquals(ServerMessage.wrap(text), vm.state.value.message)
        // The row stays.
        assertEquals(listOf("Electronics", "Toys"), vm.state.value.categories.map { it.name })
        assertNull(vm.state.value.pendingDelete)
        assertFalse(vm.state.value.isDeleting)
    }

    @Test
    fun forbiddenShowsServerMessage() = runTest {
        val vm = categories()
        admin.deleteResult = RequestState.Error(ServerMessage.wrap("Only admins can do this."), StatusCode.Forbidden)

        vm.onEvent(AdminCategoriesEvent.AskDelete(id = 11, isChild = true))
        vm.onEvent(AdminCategoriesEvent.ConfirmDelete)
        runCurrent()

        assertEquals(ServerMessage.wrap("Only admins can do this."), vm.state.value.message)
        assertEquals(listOf("Lego", "Cars"), vm.state.value.categories.last().children.map { it.name })
    }

    @Test
    fun deletedParentAndChildLeaveTheList() = runTest {
        val vm = categories()
        vm.onEvent(AdminCategoriesEvent.AskDelete(id = 12, isChild = true))
        vm.onEvent(AdminCategoriesEvent.ConfirmDelete)
        runCurrent()
        assertEquals(listOf("child:12"), admin.deleted)
        assertEquals(listOf("Lego"), vm.state.value.categories.last().children.map { it.name })

        vm.onEvent(AdminCategoriesEvent.AskDelete(id = 2, isChild = false))
        vm.onEvent(AdminCategoriesEvent.ConfirmDelete)
        runCurrent()
        assertEquals(listOf("Toys"), vm.state.value.categories.map { it.name })
        assertEquals("", vm.state.value.message)
    }

    @Test
    fun deleteAsksFirstAndSendsOnce() = runTest {
        val vm = categories()
        vm.onEvent(AdminCategoriesEvent.AskDelete(id = 2, isChild = false))
        vm.onEvent(AdminCategoriesEvent.DismissDelete)
        vm.onEvent(AdminCategoriesEvent.ConfirmDelete)
        runCurrent()
        assertTrue(admin.deleted.isEmpty())

        admin.writeGate = CompletableDeferred()
        vm.onEvent(AdminCategoriesEvent.AskDelete(id = 2, isChild = false))
        vm.onEvent(AdminCategoriesEvent.ConfirmDelete)
        vm.onEvent(AdminCategoriesEvent.ConfirmDelete)
        runCurrent()
        assertEquals(1, admin.deleted.size)
        assertTrue(vm.state.value.isDeleting)
        admin.writeGate!!.complete(Unit)
        runCurrent()
        assertEquals(1, admin.deleted.size)
        assertFalse(vm.state.value.isDeleting)
    }

    @Test
    fun aSavedFormReloadsTheList() = runTest {
        val vm = categories()
        assertEquals(1, catalog.categoriesCalls)
        catalog.categoriesResult = RequestState.Success(ApiBaseResponse(data = listOf(toys, electronics, ParentCategory(id = 3, name = "Books", sortOrder = 3))))
        AdminCatalogUpdates.changed()
        runCurrent()
        assertEquals(2, catalog.categoriesCalls)
        assertEquals(3, vm.state.value.categories.size)
    }

    // ---- trademarks and ads ----

    private fun TestScope.trademarks(): AdminTrademarksViewModel {
        catalog.trademarksResult = RequestState.Success(ApiBaseResponse(data = listOf(Trademark(1, "Acme"), Trademark(2, "Zed"))))
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val vm = models.create { AdminTrademarksViewModel(CatalogUseCase(catalog), AdminCatalogUseCase(admin)) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        runCurrent()
        return vm
    }

    @Test
    fun trademarksLoadAndDelete() = runTest {
        val vm = trademarks()
        assertEquals(listOf("Acme", "Zed"), vm.state.value.trademarks.map { it.name })
        vm.onEvent(AdminTrademarksEvent.AskDelete(1))
        vm.onEvent(AdminTrademarksEvent.ConfirmDelete)
        runCurrent()
        assertEquals(listOf("trademark:1"), admin.deleted)
        assertEquals(listOf("Zed"), vm.state.value.trademarks.map { it.name })
    }

    @Test
    fun aTrademarkDeleteRefusedKeepsTheRow() = runTest {
        val vm = trademarks()
        admin.deleteResult = RequestState.Error(ServerMessage.wrap("Only admins can do this."), StatusCode.Forbidden)
        vm.onEvent(AdminTrademarksEvent.AskDelete(1))
        vm.onEvent(AdminTrademarksEvent.ConfirmDelete)
        runCurrent()
        assertEquals(ServerMessage.wrap("Only admins can do this."), vm.state.value.message)
        assertEquals(2, vm.state.value.trademarks.size)
    }

    private fun TestScope.ads(): AdminAdsViewModel {
        catalog.adsResult = RequestState.Success(ApiBaseResponse(data = listOf(Ad(5, "Sale", "/files/a.png"), Ad(6, null, "/files/b.png"))))
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val vm = models.create { AdminAdsViewModel(CatalogUseCase(catalog), AdminCatalogUseCase(admin)) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        runCurrent()
        return vm
    }

    @Test
    fun adsLoadAndDelete() = runTest {
        val vm = ads()
        assertEquals(listOf(5L, 6L), vm.state.value.ads.map { it.id })
        vm.onEvent(AdminAdsEvent.AskDelete(6))
        vm.onEvent(AdminAdsEvent.ConfirmDelete)
        runCurrent()
        assertEquals(listOf("ad:6"), admin.deleted)
        assertEquals(listOf(5L), vm.state.value.ads.map { it.id })
    }

    @Test
    fun anAdDeleteRefusedKeepsTheRow() = runTest {
        val vm = ads()
        admin.deleteResult = RequestState.Error("boom", StatusCode.Unknown)
        vm.onEvent(AdminAdsEvent.AskDelete(5))
        vm.onEvent(AdminAdsEvent.ConfirmDelete)
        runCurrent()
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.message)
        assertEquals(2, vm.state.value.ads.size)
    }
}
