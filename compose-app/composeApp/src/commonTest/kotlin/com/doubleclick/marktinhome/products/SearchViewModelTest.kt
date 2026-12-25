package com.doubleclick.marktinhome.products

import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.catalog.Home
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.home.FakeCatalogRepo
import com.doubleclick.marktinhome.ui.user.screens.search.SearchEvent
import com.doubleclick.marktinhome.ui.user.screens.search.SearchViewModel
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

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    private val repo = FakeCatalogRepo()
    private val models = TestScreenModels()

    @AfterTest
    fun tearDown() {
        models.disposeAll()
        Dispatchers.resetMain()
    }

    private fun kotlinx.coroutines.test.TestScope.open(): SearchViewModel {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val vm = models.create { SearchViewModel(CatalogUseCase(repo)) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        return vm
    }

    @Test
    fun showsTheRecentSearchesOfTheHome() = runTest {
        val vm = open()
        assertEquals(Home.Sample.recentSearches, vm.state.value.recentSearches)
    }

    @Test
    fun failingToLoadTheRecentSearchesLeavesTheSearchUsable() = runTest {
        repo.homeResult = RequestState.Error("boom")
        val vm = open()
        assertEquals(emptyList(), vm.state.value.recentSearches)
        vm.onEvent(SearchEvent.QueryChange("shoe"))
        assertEquals("shoe", vm.state.value.query)
        vm.onEvent(SearchEvent.Clear)
        assertEquals("", vm.state.value.query)
    }
}
