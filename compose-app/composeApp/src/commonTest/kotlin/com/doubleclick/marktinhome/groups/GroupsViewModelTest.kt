package com.doubleclick.marktinhome.groups

import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.PageMeta
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.group.Group
import com.doubleclick.domain.model.group.GroupSummary
import com.doubleclick.domain.model.group.Post
import com.doubleclick.domain.usecase.GroupUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.ui.user.screens.groups.GroupUpdates
import com.doubleclick.marktinhome.ui.user.screens.groups.list.GroupsEvent
import com.doubleclick.marktinhome.ui.user.screens.groups.list.GroupsState
import com.doubleclick.marktinhome.ui.user.screens.groups.list.GroupsViewModel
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
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class GroupsViewModelTest {

    private val cairo = GroupSummary(id = 1, name = "Cairo Sellers", postCount = 3)
    private val deals = GroupSummary(id = 2, name = "Deals and Finds", postCount = 3)

    private val repo = FakeGroupRepo().apply {
        groupsResult = { query, _ ->
            val groups = listOf(deals, cairo).filter { query.isNullOrBlank() || it.name.contains(query, ignoreCase = true) }
            RequestState.Success(ApiPagedResponse(data = groups, meta = PageMeta(1, 20, groups.size, 1)))
        }
    }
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
    private fun TestScope.open(): GroupsViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val vm = models.create { GroupsViewModel(GroupUseCase(repo)) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        runCurrent()
        return vm
    }

    @Test
    fun onlyANewPostOrAGroupChangeReloadsTheList() = runTest {
        open()
        assertEquals(1, repo.groupsRequests.size)

        // An edited post changes no row here (the rows show post counts only).
        GroupUpdates.postSaved(Post(id = 9, groupId = 1), isNew = false)
        GroupUpdates.postChanged(Post(id = 9, groupId = 1))
        runCurrent()
        assertEquals(1, repo.groupsRequests.size)

        GroupUpdates.postSaved(Post(id = 10, groupId = 1), isNew = true)
        runCurrent()
        assertEquals(2, repo.groupsRequests.size)

        GroupUpdates.edited(Group(id = 1, name = "Renamed"))
        runCurrent()
        assertEquals(3, repo.groupsRequests.size)
    }

    @Test
    fun deletedPostLowersGroupCount() = runTest {
        var count = 3
        repo.groupsResult = { _, _ ->
            RequestState.Success(ApiPagedResponse(data = listOf(cairo.copy(postCount = count)), meta = PageMeta(1, 20, 1, 1)))
        }
        val vm = open()
        assertEquals(3, vm.state.value.items.single().postCount)

        count = 2
        GroupUpdates.postGone(9)
        runCurrent()
        assertEquals(2, vm.state.value.items.single().postCount)
    }

    @Test
    fun loadsFirstPageOnStart() = runTest {
        assertTrue(GroupsState().isLoading)
        val vm = open()
        assertEquals(listOf<Pair<String?, Int>>("" to 1), repo.groupsRequests)
        assertEquals(listOf(2L, 1L), vm.state.value.items.map { it.id })
        assertEquals(false, vm.state.value.isLoading)
        assertEquals("", vm.state.value.error)
    }

    @Test
    fun searchWaits300msThenReloads() = runTest {
        val vm = open()
        vm.onEvent(GroupsEvent.QueryChanged("c"))
        advanceTimeBy(100)
        vm.onEvent(GroupsEvent.QueryChanged("ca"))
        advanceTimeBy(100)
        vm.onEvent(GroupsEvent.QueryChanged("cairo"))
        advanceTimeBy(299)
        runCurrent()
        assertEquals(1, repo.groupsRequests.size)
        assertEquals("cairo", vm.state.value.query)

        advanceTimeBy(2)
        runCurrent()
        assertEquals(listOf<Pair<String?, Int>>("" to 1, "cairo" to 1), repo.groupsRequests)
        assertEquals(listOf(1L), vm.state.value.items.map { it.id })

        // Clearing the search brings every group back.
        vm.onEvent(GroupsEvent.QueryChanged(""))
        advanceTimeBy(301)
        runCurrent()
        assertEquals(listOf(2L, 1L), vm.state.value.items.map { it.id })
    }

    @Test
    fun stopsAtLastPageWithoutDuplicates() = runTest {
        // Page 2 repeats a row of page 1 (a group created meanwhile shifted the pages).
        val third = GroupSummary(id = 3, name = "Third")
        repo.groupsResult = { _, page ->
            val rows = if (page == 1) listOf(deals, cairo) else listOf(cairo, third)
            RequestState.Success(ApiPagedResponse(data = rows, meta = PageMeta(page, 2, 3, 2)))
        }
        val vm = open()
        assertTrue(vm.state.value.hasMore)

        vm.onEvent(GroupsEvent.LoadMore)
        runCurrent()
        assertEquals(listOf(2L, 1L, 3L), vm.state.value.items.map { it.id })
        assertEquals(false, vm.state.value.hasMore)

        vm.onEvent(GroupsEvent.LoadMore)
        runCurrent()
        assertEquals(listOf<Pair<String?, Int>>("" to 1, "" to 2), repo.groupsRequests)
        assertEquals(3, vm.state.value.items.size)
    }

    @Test
    fun errorThenRetry() = runTest {
        val served = repo.groupsResult
        repo.groupsResult = { _, _ -> RequestState.Error("boom") }
        val vm = open()
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.error)
        assertEquals(false, vm.state.value.isLoading)
        assertTrue(vm.state.value.items.isEmpty())

        repo.groupsResult = served
        vm.onEvent(GroupsEvent.Retry)
        runCurrent()
        assertEquals("", vm.state.value.error)
        assertEquals(listOf(2L, 1L), vm.state.value.items.map { it.id })
        assertEquals(2, repo.groupsRequests.size)
    }

    @Test
    fun aFailedRefreshKeepsTheRowsAndShowsAMessage() = runTest {
        val vm = open()
        repo.groupsResult = { _, _ -> RequestState.Error("boom") }
        vm.onEvent(GroupsEvent.Refresh)
        runCurrent()
        assertEquals(listOf(2L, 1L), vm.state.value.items.map { it.id })
        assertEquals("", vm.state.value.error)
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.message)

        vm.onEvent(GroupsEvent.ClearMessage)
        runCurrent()
        assertEquals("", vm.state.value.message)
    }

    @Test
    fun onlyTheFirstLoadShowsTheSkeleton() = runTest {
        assertTrue(GroupsState().showSkeleton)
        val vm = open()
        assertTrue(vm.state.value.loaded)
        // A search reload: the list is empty and loading again, but it is no longer the first load.
        assertEquals(false, vm.state.value.copy(items = emptyList(), isLoading = true).showSkeleton)
    }
}
