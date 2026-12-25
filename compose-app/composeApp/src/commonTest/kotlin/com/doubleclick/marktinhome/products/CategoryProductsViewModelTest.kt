package com.doubleclick.marktinhome.products

import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.catalog.Home
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.home.FakeCatalogRepo
import com.doubleclick.marktinhome.ui.user.screens.products.CategoryProductsEvent
import com.doubleclick.marktinhome.ui.user.screens.products.CategoryProductsState
import com.doubleclick.marktinhome.ui.user.screens.products.CategoryProductsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CategoryProductsViewModelTest {

    private val repo = FakeCatalogRepo()
    private val models = TestScreenModels()

    @AfterTest
    fun tearDown() {
        models.disposeAll()
        Dispatchers.resetMain()
    }

    private fun kotlinx.coroutines.test.TestScope.open(parentId: Long): CategoryProductsViewModel {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val vm = models.create { CategoryProductsViewModel(CatalogUseCase(repo), parentId) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        return vm
    }

    @Test
    fun startsLoadingSoTheSkeletonShowsFromTheFirstFrame() {
        assertTrue(CategoryProductsState().isLoading)
    }

    @Test
    fun findsTheParentWithItsChildren() = runTest {
        val parent = Home.Sample.categories.first()
        val vm = open(parent.id)
        assertEquals(parent, vm.state.value.category)
        assertFalse(vm.state.value.isLoading)
    }

    @Test
    fun anUnknownCategoryIsAnError() = runTest {
        val vm = open(999)
        assertNull(vm.state.value.category)
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.error)
    }

    @Test
    fun retryReloadsTheCategories() = runTest {
        repo.categoriesResult = RequestState.Error("boom")
        val parent = Home.Sample.categories.first()
        val vm = open(parent.id)
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.error)

        repo.categoriesResult = RequestState.Success(com.doubleclick.domain.ApiBaseResponse(data = Home.Sample.categories))
        vm.onEvent(CategoryProductsEvent.Retry)
        assertEquals("", vm.state.value.error)
        assertEquals(parent, vm.state.value.category)
    }
}
