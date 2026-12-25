package com.doubleclick.marktinhome.stories

import com.doubleclick.domain.RequestState
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.usecase.StoryUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.stories.FakeStoryRepo.Companion.A
import com.doubleclick.marktinhome.stories.FakeStoryRepo.Companion.B
import com.doubleclick.marktinhome.stories.FakeStoryRepo.Companion.ME
import com.doubleclick.marktinhome.ui.user.screens.chat.stories.viewer.STORY_DURATION_MS
import com.doubleclick.marktinhome.ui.user.screens.chat.stories.viewer.StoryViewerEvent
import com.doubleclick.marktinhome.ui.user.screens.chat.stories.viewer.StoryViewerViewModel
import com.doubleclick.marktinhome.ui.user.screens.chat.stories.viewer.storyAgeMinutes
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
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
class StoryViewerViewModelTest {

    private val repo = FakeStoryRepo(FakeStoryRepo.sample())
    private val models = TestScreenModels()

    @AfterTest
    fun tearDown() {
        models.disposeAll()
        Dispatchers.resetMain()
    }

    private fun TestScope.open(startUserId: Long): StoryViewerViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val vm = models.create { StoryViewerViewModel(StoryUseCase(repo), startUserId) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        runCurrent()
        return vm
    }

    /** [state] follows on the main dispatcher (not immediate, like on a device). */
    private fun TestScope.send(vm: StoryViewerViewModel, event: StoryViewerEvent) {
        vm.onEvent(event)
        runCurrent()
    }

    private val StoryViewerViewModel.shown: Pair<Long?, Long?>
        get() = state.value.currentUser?.user?.id to state.value.currentStory?.id

    @Test
    fun viewerStartsAtRequestedUser() = runTest {
        val vm = open(A)

        assertEquals(1, repo.gets)
        assertEquals(A to 21L, vm.shown)
        assertFalse(vm.state.value.isLoading)
    }

    @Test
    fun nextAndPreviousStayWithinTheUser() = runTest {
        val vm = open(A)

        send(vm, StoryViewerEvent.Next)
        assertEquals(A to 22L, vm.shown)
        send(vm, StoryViewerEvent.Previous)
        assertEquals(A to 21L, vm.shown)
    }

    @Test
    fun previousOnAUsersFirstStoryGoesBackToThePreviousUser() = runTest {
        val vm = open(A)

        send(vm, StoryViewerEvent.Previous)
        assertEquals(ME to 12L, vm.shown)

        // The very first story starts again.
        send(vm, StoryViewerEvent.Previous)
        send(vm, StoryViewerEvent.Previous)
        assertEquals(ME to 11L, vm.shown)
        assertFalse(vm.state.value.closed)
    }

    @Test
    fun advancesToNextUserAfterLastStory() = runTest {
        val vm = open(A)

        send(vm, StoryViewerEvent.Next)
        send(vm, StoryViewerEvent.Next)

        assertEquals(B to 31L, vm.shown)
    }

    @Test
    fun closesAfterLastUser() = runTest {
        val vm = open(B)

        send(vm, StoryViewerEvent.Next)

        assertTrue(vm.state.value.closed)
    }

    @Test
    fun autoAdvanceAfter5s() = runTest {
        val vm = open(A)

        advanceTimeBy(STORY_DURATION_MS - 100)
        runCurrent()
        assertEquals(A to 21L, vm.shown)
        assertTrue(vm.state.value.progress > 0.9f)

        advanceTimeBy(100)
        runCurrent()
        assertEquals(A to 22L, vm.shown)
        assertEquals(0f, vm.state.value.progress)

        // Held: nothing moves, however long.
        vm.onEvent(StoryViewerEvent.Pause)
        advanceTimeBy(STORY_DURATION_MS * 3)
        runCurrent()
        assertEquals(A to 22L, vm.shown)

        vm.onEvent(StoryViewerEvent.Resume)
        advanceTimeBy(STORY_DURATION_MS)
        runCurrent()
        assertEquals(B to 31L, vm.shown)
    }

    @Test
    fun theTickerWaitsWhileTheScreenIsNotResumed() = runTest {
        val vm = open(A)

        vm.onEvent(StoryViewerEvent.Hidden)
        advanceTimeBy(STORY_DURATION_MS * 2)
        runCurrent()
        assertEquals(A to 21L, vm.shown)

        // Releasing a hold while hidden does not start it either.
        vm.onEvent(StoryViewerEvent.Pause)
        vm.onEvent(StoryViewerEvent.Resume)
        advanceTimeBy(STORY_DURATION_MS * 2)
        runCurrent()
        assertEquals(A to 21L, vm.shown)

        vm.onEvent(StoryViewerEvent.Shown)
        advanceTimeBy(STORY_DURATION_MS)
        runCurrent()
        assertEquals(A to 22L, vm.shown)
    }

    @Test
    fun autoAdvanceClosesAfterTheLastStory() = runTest {
        val vm = open(B)

        advanceTimeBy(STORY_DURATION_MS)
        runCurrent()

        assertTrue(vm.state.value.closed)
    }

    @Test
    fun deleteOwnStoryRemovesIt() = runTest {
        val vm = open(ME)
        assertTrue(vm.state.value.currentUser!!.mine)

        vm.onEvent(StoryViewerEvent.Delete)
        runCurrent()

        assertEquals(listOf(11L), repo.deletes)
        assertEquals(listOf(12L), vm.state.value.users.first { it.mine }.stories.map { it.id })
        assertEquals(ME to 12L, vm.shown)

        // My last one: the viewer moves on to the next person.
        vm.onEvent(StoryViewerEvent.Delete)
        runCurrent()
        assertEquals(listOf(11L, 12L), repo.deletes)
        assertTrue(vm.state.value.users.none { it.mine })
        assertEquals(A to 21L, vm.shown)
    }

    @Test
    fun deletingTheOnlyStoryLeftCloses() = runTest {
        repo.users = FakeStoryRepo.sample().take(1).map { it.copy(stories = it.stories.take(1)) }
        val vm = open(ME)

        vm.onEvent(StoryViewerEvent.Delete)
        runCurrent()

        assertTrue(vm.state.value.closed)
    }

    @Test
    fun deleteIsOnlyForMyOwnStoryAndOnlyOnce() = runTest {
        val vm = open(A)
        vm.onEvent(StoryViewerEvent.Delete)
        runCurrent()
        assertTrue(repo.deletes.isEmpty())

        send(vm, StoryViewerEvent.Previous)
        repo.deleteGate = CompletableDeferred()
        vm.onEvent(StoryViewerEvent.Delete)
        vm.onEvent(StoryViewerEvent.Delete)
        runCurrent()
        // The ticker waits while the delete is in flight.
        advanceTimeBy(STORY_DURATION_MS * 2)
        runCurrent()
        assertEquals(ME to 12L, vm.shown)
        repo.deleteGate!!.complete(Unit)
        runCurrent()

        assertEquals(listOf(12L), repo.deletes)
    }

    @Test
    fun nextAndPreviousWaitWhileADeleteRuns() = runTest {
        val vm = open(ME)
        repo.deleteGate = CompletableDeferred()
        vm.onEvent(StoryViewerEvent.Delete)
        runCurrent()

        send(vm, StoryViewerEvent.Next)
        send(vm, StoryViewerEvent.Previous)
        send(vm, StoryViewerEvent.Next)
        assertEquals(ME to 11L, vm.shown)

        repo.deleteGate!!.complete(Unit)
        runCurrent()
        assertEquals(ME to 12L, vm.shown)
    }

    @Test
    fun theDialogDeletesTheStoryItAskedAboutWhileOnALaterStory() = runTest {
        val vm = open(ME)
        send(vm, StoryViewerEvent.AskDelete)
        assertEquals(11L, vm.state.value.confirmDeleteId)

        // The dialog holds the story; a finger lifting on the way does not start the ticker.
        send(vm, StoryViewerEvent.Pause)
        send(vm, StoryViewerEvent.Resume)
        advanceTimeBy(STORY_DURATION_MS * 2)
        runCurrent()
        assertEquals(ME to 11L, vm.shown)

        // On a later story of mine when Delete is confirmed: the asked one goes, the one shown stays.
        send(vm, StoryViewerEvent.Next)
        assertEquals(ME to 12L, vm.shown)
        send(vm, StoryViewerEvent.Delete)

        assertEquals(listOf(11L), repo.deletes)
        assertEquals(listOf(12L), vm.state.value.users.first { it.mine }.stories.map { it.id })
        assertEquals(ME to 12L, vm.shown)
        assertNull(vm.state.value.confirmDeleteId)
        assertFalse(vm.state.value.closed)
    }

    @Test
    fun cancellingTheDialogDeletesNothingAndPlaysOn() = runTest {
        val vm = open(ME)
        send(vm, StoryViewerEvent.AskDelete)
        send(vm, StoryViewerEvent.CancelDelete)

        assertNull(vm.state.value.confirmDeleteId)
        advanceTimeBy(STORY_DURATION_MS)
        runCurrent()
        assertEquals(ME to 12L, vm.shown)
        assertTrue(repo.deletes.isEmpty())
    }

    @Test
    fun onlyMyStoryCanBeAskedAbout() = runTest {
        val vm = open(A)
        send(vm, StoryViewerEvent.AskDelete)
        assertNull(vm.state.value.confirmDeleteId)
    }

    @Test
    fun closeGoesThroughTheClosedFlag() = runTest {
        val vm = open(A)
        assertFalse(vm.state.value.closed)

        send(vm, StoryViewerEvent.Close)
        assertTrue(vm.state.value.closed)
        // The ticker stops: nothing moves on behind the closing screen.
        advanceTimeBy(STORY_DURATION_MS * 3)
        runCurrent()
        assertEquals(A to 21L, vm.shown)
    }

    @Test
    fun aFailedDeleteKeepsTheStoryAndShowsAMessage() = runTest {
        repo.deleteResult = RequestState.Error("boom", StatusCode.Unknown)
        val vm = open(ME)

        vm.onEvent(StoryViewerEvent.Delete)
        runCurrent()

        assertEquals(ME to 11L, vm.shown)
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.message)
        assertFalse(vm.state.value.isDeleting)
    }

    @Test
    fun aStoryAlreadyGoneIsRemovedToo() = runTest {
        repo.deleteResult = RequestState.Error("gone", StatusCode.NotFound)
        val vm = open(ME)

        vm.onEvent(StoryViewerEvent.Delete)
        runCurrent()

        assertEquals(ME to 12L, vm.shown)
        assertEquals("", vm.state.value.message)
    }

    @Test
    fun aUserNoLongerListedShowsNothingToView() = runTest {
        val vm = open(99)

        assertNull(vm.state.value.currentStory)
        assertTrue(vm.state.value.isEmpty)
        // Nothing to move through: the buttons and the ticker do nothing.
        send(vm, StoryViewerEvent.Next)
        send(vm, StoryViewerEvent.Previous)
        advanceTimeBy(STORY_DURATION_MS * 2)
        runCurrent()
        assertFalse(vm.state.value.closed)
        assertNull(vm.state.value.currentStory)
    }

    @Test
    fun theStoryAgeIsInWholeMinutes() {
        val now = Instant.parse("2026-12-25T12:00:00Z")
        assertEquals(0L, storyAgeMinutes("2026-12-25T11:59:30.000Z", now))
        assertEquals(125L, storyAgeMinutes("2026-12-25T09:55:00.000Z", now))
        // A clock a little behind the server's never shows a negative age.
        assertEquals(0L, storyAgeMinutes("2026-12-25T12:01:00.000Z", now))
        assertNull(storyAgeMinutes("soon", now))
    }

    @Test
    fun aFailedLoadShowsTheErrorAndRetryLoadsAgain() = runTest {
        repo.getResult = RequestState.Error("boom", StatusCode.Unknown)
        val vm = open(A)

        assertEquals("server_error_or_internet_connection_problem", vm.state.value.error)
        assertFalse(vm.state.value.isLoading)

        repo.getResult = null
        vm.onEvent(StoryViewerEvent.Retry)
        runCurrent()

        assertEquals(2, repo.gets)
        assertEquals("", vm.state.value.error)
        assertEquals(A to 21L, vm.shown)
    }
}
