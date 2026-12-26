package com.doubleclick.marktinhome.links

import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.link.ResolvedLink
import com.doubleclick.domain.model.user.User
import com.doubleclick.domain.repo.LinkRepo
import com.doubleclick.domain.usecase.LinkUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.core.qr.QrTarget
import com.doubleclick.marktinhome.ui.user.screens.link.OpenLinkEvent
import com.doubleclick.marktinhome.ui.user.screens.link.OpenLinkViewModel
import com.russhwolf.settings.MapSettings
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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FakeLinkRepo : LinkRepo {
    var result: RequestState<ApiBaseResponse<ResolvedLink>> =
        RequestState.Success(ApiBaseResponse(data = ResolvedLink("product", 12)))
    val requests = mutableListOf<Pair<String, String>>()
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun resolve(kind: String, key: String, response: (RequestState<ApiBaseResponse<ResolvedLink>>) -> Unit) {
        requests += kind to key
        val answer = result
        response(RequestState.Loading)
        gate?.await()
        response(answer)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class OpenLinkViewModelTest {

    private val repo = FakeLinkRepo()
    private val settings = SettingsManager(MapSettings()).apply {
        saveSession("tok", User(id = 7, name = "Me", email = "me@b.c"))
    }
    private val models = TestScreenModels()

    @AfterTest
    fun tearDown() = models.tearDown()

    private fun TestScope.open(kind: String = "product", key: String = "-Nabc_12"): OpenLinkViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val vm = models.create { OpenLinkViewModel(LinkUseCase(repo), settings, kind, key) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        runCurrent()
        return vm
    }

    @Test
    fun resolvesToTarget() = runTest {
        listOf(
            Triple("product", 12L, QrTarget.Product("12")),
            Triple("group", 7L, QrTarget.Group("7")),
            Triple("post", 3L, QrTarget.Post(3)),
            Triple("user", 4L, QrTarget.User(4))
        ).forEach { (kind, id, target) ->
            repo.result = RequestState.Success(ApiBaseResponse(data = ResolvedLink(kind, id)))
            val vm = open(kind, "k-$kind")
            assertEquals(target, vm.state.value.open)
            assertFalse(vm.state.value.isLoading)
        }
        assertEquals("user" to "k-user", repo.requests.last())
    }

    @Test
    fun goneShowsMessage() = runTest {
        repo.result = RequestState.Error("Not found", StatusCode.NotFound)
        val vm = open()
        assertTrue(vm.state.value.gone)
        assertNull(vm.state.value.open)
        assertFalse(vm.state.value.isLoading)
    }

    @Test
    fun retryResolvesOnce() = runTest {
        repo.result = RequestState.Error("timeout")
        val vm = open()
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.error)
        assertEquals(1, repo.requests.size)

        repo.result = RequestState.Success(ApiBaseResponse(data = ResolvedLink("product", 12)))
        repo.gate = CompletableDeferred()
        vm.onEvent(OpenLinkEvent.Retry)
        vm.onEvent(OpenLinkEvent.Retry)
        runCurrent()
        assertEquals(2, repo.requests.size)
        assertTrue(vm.state.value.isLoading)

        repo.gate!!.complete(Unit)
        runCurrent()
        assertEquals(2, repo.requests.size)
        assertEquals(QrTarget.Product("12"), vm.state.value.open)
    }

    @Test
    fun ownUserShowsOwnCode() = runTest {
        repo.result = RequestState.Success(ApiBaseResponse(data = ResolvedLink("user", 7)))
        val vm = open("user", "uidMe")
        assertTrue(vm.state.value.ownCode)
        assertNull(vm.state.value.open)
    }
}
