package com.doubleclick.marktinhome.groups

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.group.Group
import com.doubleclick.domain.usecase.GroupUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.ui.user.screens.groups.GroupUpdates
import com.doubleclick.marktinhome.ui.user.screens.groups.group.GroupEvent
import com.doubleclick.marktinhome.ui.user.screens.groups.group.GroupViewModel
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
class GroupViewModelTest {

    private val group = Group(id = 5, name = "Cairo Sellers", details = "Buy and sell.", shareUrl = "marktinhome://group/5")
    private val repo = FakeGroupRepo().apply { groupResult = RequestState.Success(ApiBaseResponse(data = group)) }
    private val models = TestScreenModels()

    /** A screen left listening by an earlier test would make GroupUpdates drop events. */
    @BeforeTest
    fun noScreenIsStillListening() {
        assertEquals(0, GroupUpdates.subscriptionCount.value, "a GroupUpdates subscriber leaked from an earlier test")
    }

    @AfterTest
    fun tearDown() {
        models.tearDown()
    }

    /** A non-immediate main dispatcher, like Voyager's `screenModelScope` on a device. */
    private fun TestScope.open(id: String = "5"): GroupViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val vm = models.create { GroupViewModel(GroupUseCase(repo), id) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        runCurrent()
        return vm
    }

    @Test
    fun loadsTheGroupOnStart() = runTest {
        val vm = open(id = "-NlegacyKey")
        assertEquals(listOf("-NlegacyKey"), repo.groupRequests)
        assertEquals(group, vm.state.value.group)
        assertFalse(vm.state.value.isLoading)
    }

    @Test
    fun editIsOfferedOnlyToTheOwner() = runTest {
        repo.groupResult = RequestState.Success(ApiBaseResponse(data = group.copy(isOwner = true)))
        assertTrue(open().state.value.canEdit)

        models.disposeAll()
        repo.groupResult = RequestState.Success(ApiBaseResponse(data = group.copy(isOwner = false)))
        assertFalse(open().state.value.canEdit)
    }

    @Test
    fun missingGroupShowsGoneState() = runTest {
        repo.groupResult = RequestState.Error(ServerMessage.wrap("Group not found."), StatusCode.NotFound)
        val vm = open()
        assertTrue(vm.state.value.gone)
        assertEquals("", vm.state.value.error)
        assertFalse(vm.state.value.isLoading)
    }

    @Test
    fun loadErrorThenRetry() = runTest {
        repo.groupResult = RequestState.Error("boom")
        val vm = open()
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.error)
        assertFalse(vm.state.value.gone)

        repo.groupResult = RequestState.Success(ApiBaseResponse(data = group))
        vm.onEvent(GroupEvent.Retry)
        runCurrent()
        assertEquals("", vm.state.value.error)
        assertEquals(group, vm.state.value.group)
    }

    @Test
    fun aFailedRefreshKeepsTheGroupAndShowsAMessage() = runTest {
        val vm = open()
        repo.groupResult = RequestState.Error("boom")
        vm.onEvent(GroupEvent.Refresh)
        runCurrent()
        assertEquals(group, vm.state.value.group)
        assertEquals("", vm.state.value.error)
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.message)
    }

    @Test
    fun anEditMadeElsewhereShowsHere() = runTest {
        val vm = open()
        GroupUpdates.edited(group.copy(name = "Renamed"))
        runCurrent()
        assertEquals("Renamed", vm.state.value.group?.name)

        // Another group's edit changes nothing here.
        GroupUpdates.edited(group.copy(id = 6, name = "Other"))
        runCurrent()
        assertEquals("Renamed", vm.state.value.group?.name)

        vm.onEvent(GroupEvent.GroupEdited(group.copy(details = "New details")))
        runCurrent()
        assertEquals("New details", vm.state.value.group?.details)
    }
}
