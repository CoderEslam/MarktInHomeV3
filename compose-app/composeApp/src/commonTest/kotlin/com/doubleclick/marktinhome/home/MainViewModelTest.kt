package com.doubleclick.marktinhome.home

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.catalog.Home
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.ui.user.MainEvent
import com.doubleclick.marktinhome.ui.user.MainViewModel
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
class MainViewModelTest {

    private val repo = FakeCatalogRepo()
    private val models = TestScreenModels()

    @AfterTest
    fun tearDown() {
        models.disposeAll()
        Dispatchers.resetMain()
    }

    @Test
    fun drawerErrorIsExposedAndReloadRecovers() = runTest {
        repo.categoriesResult = RequestState.Error("Network error: timeout")
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val vm = models.create { MainViewModel(CatalogUseCase(repo)) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }

        assertEquals("server_error_or_internet_connection_problem", vm.state.value.error)
        assertEquals(emptyList(), vm.state.value.categories)

        repo.categoriesResult = RequestState.Success(ApiBaseResponse(data = Home.Sample.categories))
        vm.onEvent(MainEvent.Reload)

        assertEquals(2, repo.categoriesCalls)
        assertEquals("", vm.state.value.error)
        assertEquals(Home.Sample.categories, vm.state.value.categories)
    }
}
