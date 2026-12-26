package com.doubleclick.marktinhome.qr

import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.chat.ChatUser
import com.doubleclick.domain.model.user.User
import com.doubleclick.domain.usecase.ChatUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.chat.FakeChatRepo
import com.doubleclick.marktinhome.core.qr.QrRouter
import com.doubleclick.marktinhome.core.qr.QrTarget
import com.doubleclick.marktinhome.ui.user.screens.qr.scan.ScanQrEvent
import com.doubleclick.marktinhome.ui.user.screens.qr.scan.ScanQrViewModel
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ScanQrViewModelTest {

    private val repo = FakeChatRepo().apply {
        userResult = RequestState.Success(ApiBaseResponse(data = ChatUser(id = 12, name = "Seller")))
    }
    private val settings = SettingsManager(MapSettings()).apply {
        saveSession("tok", User(id = 7, name = "Me", email = "me@b.c"))
    }
    private val models = TestScreenModels()

    @AfterTest
    fun tearDown() = models.tearDown()

    private fun TestScope.open(): ScanQrViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val vm = models.create { ScanQrViewModel(ChatUseCase(repo), settings) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        runCurrent()
        return vm
    }

    /** Review Focus 5: the camera reads one code 30 times a second; it opens one chat. */
    @Test
    fun scannerOpensOnce() = runTest {
        val vm = open()
        val code = QrRouter.userCode(12)
        repeat(30) { vm.onEvent(ScanQrEvent.Code(code)) }
        runCurrent()
        assertEquals(listOf(12L), repo.userRequests)
        assertTrue(vm.state.value.isHandling)
        assertEquals(QrTarget.User(12), vm.state.value.open)

        // The screen navigates and says so; the frames still in flight open nothing more.
        vm.onEvent(ScanQrEvent.NavigationHandled)
        repeat(30) { vm.onEvent(ScanQrEvent.Code(code)) }
        advanceTimeBy(ScanQrViewModel.RESUME_DELAY_MS * 2)
        runCurrent()
        assertEquals(listOf(12L), repo.userRequests)
        assertNull(vm.state.value.open)
        assertTrue(vm.state.value.isHandling)
    }

    @Test
    fun deletedUserShowsMessageThenResumes() = runTest {
        repo.userResult = RequestState.Error("Not found", StatusCode.NotFound)
        val vm = open()
        vm.onEvent(ScanQrEvent.Code(QrRouter.userCode(12)))
        runCurrent()
        assertEquals("qr_account_gone", vm.state.value.message)
        assertNull(vm.state.value.open)
        assertTrue(vm.state.value.isHandling)

        // Paused for two seconds: the same code is not looked up again meanwhile.
        vm.onEvent(ScanQrEvent.Code(QrRouter.userCode(12)))
        advanceTimeBy(ScanQrViewModel.RESUME_DELAY_MS - 1)
        runCurrent()
        assertTrue(vm.state.value.isHandling)
        assertEquals(1, repo.userRequests.size)

        advanceTimeBy(2)
        runCurrent()
        assertFalse(vm.state.value.isHandling)
    }

    @Test
    fun goneCodeIsNotLookedUpAgain() = runTest {
        repo.userResult = RequestState.Error("Not found", StatusCode.NotFound)
        val vm = open()
        vm.onEvent(ScanQrEvent.Code(QrRouter.userCode(12)))
        runCurrent()
        advanceTimeBy(ScanQrViewModel.RESUME_DELAY_MS + 1)
        runCurrent()
        assertFalse(vm.state.value.isHandling)

        // Still in view after scanning resumed: the camera keeps sending it, and it is ignored.
        repeat(30) { vm.onEvent(ScanQrEvent.Code(QrRouter.userCode(12))) }
        advanceTimeBy(ScanQrViewModel.RESUME_DELAY_MS * 2)
        runCurrent()
        assertEquals(listOf(12L), repo.userRequests)
        assertFalse(vm.state.value.isHandling)

        // Another code is looked up as usual.
        vm.onEvent(ScanQrEvent.Code(QrRouter.userCode(13)))
        runCurrent()
        assertEquals(listOf(12L, 13L), repo.userRequests)
    }

    @Test
    fun ownCodeShowsMessage() = runTest {
        val vm = open()
        vm.onEvent(ScanQrEvent.Code(QrRouter.userCode(7)))
        runCurrent()
        assertEquals("qr_own_code", vm.state.value.message)
        assertNull(vm.state.value.open)
        assertTrue(repo.userRequests.isEmpty())

        advanceTimeBy(ScanQrViewModel.RESUME_DELAY_MS + 1)
        runCurrent()
        assertFalse(vm.state.value.isHandling)
    }

    @Test
    fun unknownCodeShowsMessage() = runTest {
        val vm = open()
        listOf("uid123/other", "http://evil/user/1").forEach { code ->
            vm.onEvent(ScanQrEvent.Code(code))
            runCurrent()
            assertEquals("qr_not_ours", vm.state.value.message)
            assertNull(vm.state.value.open)
            vm.onEvent(ScanQrEvent.ClearMessage)
            advanceTimeBy(ScanQrViewModel.RESUME_DELAY_MS + 1)
            runCurrent()
            assertFalse(vm.state.value.isHandling)
        }
        assertTrue(repo.userRequests.isEmpty())
    }

    @Test
    fun groupAndProductOpenWithoutALookup() = runTest {
        val vm = open()
        vm.onEvent(ScanQrEvent.Code("marktinhome://group/7"))
        runCurrent()
        assertEquals(QrTarget.Group("7"), vm.state.value.open)

        val other = models.create { ScanQrViewModel(ChatUseCase(repo), settings) }
        other.onEvent(ScanQrEvent.Code("marktinhome://product/5"))
        runCurrent()
        assertEquals(QrTarget.Product("5"), other.state.value.open)
        assertTrue(repo.userRequests.isEmpty())
    }

    @Test
    fun legacyCodeOpensResolver() = runTest {
        val vm = open()
        vm.onEvent(ScanQrEvent.Code("uidA/chat"))
        runCurrent()
        assertEquals(QrTarget.Legacy("user", "uidA"), vm.state.value.open)
        assertTrue(repo.userRequests.isEmpty())

        val post = models.create { ScanQrViewModel(ChatUseCase(repo), settings) }
        post.onEvent(ScanQrEvent.Code("marktinhome://group/1/post/3"))
        runCurrent()
        assertEquals(QrTarget.Post(3), post.state.value.open)
    }

    @Test
    fun aFailedLookupShowsTheErrorThenResumes() = runTest {
        repo.userResult = RequestState.Error("timeout")
        val vm = open()
        vm.onEvent(ScanQrEvent.Code(QrRouter.userCode(12)))
        runCurrent()
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.message)
        assertFalse(vm.state.value.isLoading)
        advanceTimeBy(ScanQrViewModel.RESUME_DELAY_MS + 1)
        runCurrent()
        assertFalse(vm.state.value.isHandling)
    }

    @Test
    fun aTransientFailureIsLookedUpAgainOnTheNextScan() = runTest {
        repo.userResult = RequestState.Error("timeout")
        val vm = open()
        vm.onEvent(ScanQrEvent.Code(QrRouter.userCode(12)))
        runCurrent()
        advanceTimeBy(ScanQrViewModel.RESUME_DELAY_MS + 1)
        runCurrent()
        // Only a 404 is remembered: a network or server error is tried again.
        vm.onEvent(ScanQrEvent.Code(QrRouter.userCode(12)))
        runCurrent()
        assertEquals(listOf(12L, 12L), repo.userRequests)
    }
}
