package com.doubleclick.marktinhome.product

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.PageMeta
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.model.catalog.Comment
import com.doubleclick.domain.usecase.CatalogUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.home.FakeCatalogRepo
import com.doubleclick.marktinhome.ui.user.screens.product.comments.CommentsEvent
import com.doubleclick.marktinhome.ui.user.screens.product.comments.CommentsState
import com.doubleclick.marktinhome.ui.user.screens.product.comments.CommentsViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CommentsViewModelTest {

    private val repo = FakeCatalogRepo()
    private val models = TestScreenModels()

    @AfterTest
    fun tearDown() {
        models.disposeAll()
        Dispatchers.resetMain()
    }

    private fun comments(ids: IntRange) = ids.map { Comment(id = it.toLong(), body = "c$it") }

    private fun backendWith(total: Int, perPage: Int = 20) {
        repo.commentsResult = { _, page ->
            val from = (page - 1) * perPage + 1
            val to = minOf(page * perPage, total)
            RequestState.Success(
                ApiPagedResponse(
                    data = if (from <= to) comments(from..to) else emptyList(),
                    meta = PageMeta(page, perPage, total, (total + perPage - 1) / perPage)
                )
            )
        }
    }

    private fun TestScope.open(): CommentsViewModel {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val vm = models.create { CommentsViewModel(CatalogUseCase(repo), 7L) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        return vm
    }

    @Test
    fun startsInTheLoadingStateSoTheSkeletonShowsFromTheFirstFrame() {
        assertTrue(CommentsState().isLoading)
    }

    @Test
    fun loadsPageOneAndLoadMoreAppendsWithoutDuplicates() = runTest {
        backendWith(25)
        val vm = open()
        assertEquals(20, vm.state.value.items.size)
        assertTrue(vm.state.value.hasMore)

        vm.onEvent(CommentsEvent.LoadMore)
        vm.onEvent(CommentsEvent.LoadMore)
        assertEquals((1L..25L).toList(), vm.state.value.items.map { it.id })
        assertEquals(listOf(7L to 1, 7L to 2), repo.commentRequests)
        assertFalse(vm.state.value.hasMore)
    }

    @Test
    fun aFailedFirstPageShowsTheErrorAndRetryRecovers() = runTest {
        repo.commentsResult = { _, _ -> RequestState.Error("Network error: timeout") }
        val vm = open()
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.error)

        backendWith(3)
        vm.onEvent(CommentsEvent.Retry)
        assertEquals("", vm.state.value.error)
        assertEquals(3, vm.state.value.items.size)
    }

    @Test
    fun sendingAddsTheCommentAtTheTopAndClearsTheInput() = runTest {
        backendWith(2)
        val vm = open()
        repo.addCommentResult = RequestState.Success(ApiBaseResponse(data = Comment(id = 99, body = "Nice")))
        vm.onEvent(CommentsEvent.BodyChanged("  Nice  "))
        vm.onEvent(CommentsEvent.Send)

        assertEquals(listOf("Nice"), repo.addedComments)
        assertEquals(99L, vm.state.value.items.first().id)
        assertEquals(3, vm.state.value.items.size)
        assertEquals("", vm.state.value.body)
        assertFalse(vm.state.value.isSending)
    }

    @Test
    fun sendingTwiceBeforeTheCoroutineRunsPostsOnce() = runTest {
        backendWith(1)
        val vm = open()
        // From here launches are queued, so isSending is still false when the second tap arrives.
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        repo.addCommentResult = RequestState.Success(ApiBaseResponse(data = Comment(id = 99, body = "Nice")))
        vm.onEvent(CommentsEvent.BodyChanged("Nice"))
        vm.onEvent(CommentsEvent.Send)
        vm.onEvent(CommentsEvent.Send)
        runCurrent()

        assertEquals(listOf("Nice"), repo.addedComments)
    }

    @Test
    fun aBlankCommentIsNeverSent() = runTest {
        backendWith(1)
        val vm = open()
        vm.onEvent(CommentsEvent.BodyChanged("   "))
        assertFalse(vm.state.value.canSend)
        vm.onEvent(CommentsEvent.Send)
        assertTrue(repo.addedComments.isEmpty())
    }

    @Test
    fun theBodyIsLimitedTo1000Characters() = runTest {
        backendWith(1)
        val vm = open()
        vm.onEvent(CommentsEvent.BodyChanged("a".repeat(1200)))
        assertEquals(1000, vm.state.value.body.length)
    }

    @Test
    fun aFailedSendKeepsTheTextAndShowsTheMessage() = runTest {
        backendWith(1)
        val vm = open()
        repo.addCommentResult = RequestState.Error(ServerMessage.wrap("Too many comments."))
        vm.onEvent(CommentsEvent.BodyChanged("Hello"))
        vm.onEvent(CommentsEvent.Send)

        assertEquals("Hello", vm.state.value.body)
        assertEquals(ServerMessage.wrap("Too many comments."), vm.state.value.message)
        assertEquals(1, vm.state.value.items.size)
    }

    @Test
    fun loadMoreTwiceBeforeTheAnswerSendsOneRequest() = runTest {
        backendWith(45)
        val vm = open()
        val gate = CompletableDeferred<Unit>()
        repo.commentsGate = gate
        vm.onEvent(CommentsEvent.LoadMore)
        vm.onEvent(CommentsEvent.LoadMore)
        gate.complete(Unit)
        assertEquals(listOf(7L to 1, 7L to 2), repo.commentRequests)
    }
}
