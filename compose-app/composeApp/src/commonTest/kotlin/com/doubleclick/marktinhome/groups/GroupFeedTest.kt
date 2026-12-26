package com.doubleclick.marktinhome.groups

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.PageMeta
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.group.Group
import com.doubleclick.domain.model.group.Post
import com.doubleclick.domain.model.group.Reaction
import com.doubleclick.domain.model.group.ReactionSummary
import com.doubleclick.domain.usecase.GroupUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.ui.user.screens.groups.GroupUpdates
import com.doubleclick.marktinhome.ui.user.screens.groups.group.GroupEvent
import com.doubleclick.marktinhome.ui.user.screens.groups.group.GroupViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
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

/** The posts of a group's page: paging, reactions, delete, and posts saved in the editor. */
@OptIn(ExperimentalCoroutinesApi::class)
class GroupFeedTest {

    private val group = Group(id = 5, name = "Cairo Sellers", details = "Buy and sell.")
    private val repo = FakeGroupRepo().apply {
        groupResult = RequestState.Success(ApiBaseResponse(data = group))
        postsResult = { _, _ -> page(listOf(post(1, reactionCount = 3), post(2))) }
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

    private fun post(id: Long, reactionCount: Int = 0, myReaction: Reaction? = null, body: String = "Post $id") =
        Post(id = id, groupId = 5, body = body, reactionCount = reactionCount, myReaction = myReaction, canEdit = true, canDelete = true)

    private fun page(posts: List<Post>, page: Int = 1, lastPage: Int = 1, total: Int = posts.size) =
        RequestState.Success(ApiPagedResponse(data = posts, meta = PageMeta(currentPage = page, perPage = 20, total = total, lastPage = lastPage)))

    /** A non-immediate main dispatcher, like Voyager's `screenModelScope` on a device. */
    private fun TestScope.open(): GroupViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val vm = models.create { GroupViewModel(GroupUseCase(repo), "5") }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        runCurrent()
        return vm
    }

    private fun GroupViewModel.post(id: Long): Post? = state.value.posts.firstOrNull { it.id == id }

    @Test
    fun loadsTheFirstPageOfPostsAfterTheGroup() = runTest {
        val vm = open()
        assertEquals(listOf(5L to 1), repo.postsRequests)
        assertEquals(listOf(1L, 2L), vm.state.value.posts.map { it.id })
        assertFalse(vm.state.value.isLoadingPosts)
    }

    @Test
    fun reactionIsOptimisticAndRollsBack() = runTest {
        repo.reactionGate = CompletableDeferred()
        repo.reactionResult = RequestState.Error("boom", StatusCode.InternalServerError)
        val vm = open()

        vm.onEvent(GroupEvent.ToggleLike(1))
        runCurrent()
        // Shown at once, before the server answers.
        assertEquals(Reaction.LIKE, vm.post(1)?.myReaction)
        assertEquals(4, vm.post(1)?.reactionCount)
        assertEquals(listOf<Pair<Long, Reaction?>>(1L to Reaction.LIKE), repo.reactionRequests)

        repo.reactionGate!!.complete(Unit)
        runCurrent()
        assertNull(vm.post(1)?.myReaction)
        assertEquals(3, vm.post(1)?.reactionCount)
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.message)
    }

    @Test
    fun quickReactionChangesEndOnTheLastOne() = runTest {
        repo.reactionGate = CompletableDeferred()
        repo.reactionAnswer = { _, reaction ->
            RequestState.Success(ApiBaseResponse(data = ReactionSummary(reactionCount = if (reaction == Reaction.WOW) 9 else 8, myReaction = reaction)))
        }
        val vm = open()

        vm.onEvent(GroupEvent.React(1, Reaction.LOVE))
        runCurrent()
        vm.onEvent(GroupEvent.React(1, Reaction.WOW))
        runCurrent()
        assertEquals(Reaction.WOW, vm.post(1)?.myReaction)
        assertEquals(4, vm.post(1)?.reactionCount)
        // One request at a time per post: WOW waits for LOVE's answer, so they can't arrive out of order.
        assertEquals(listOf<Pair<Long, Reaction?>>(1L to Reaction.LOVE), repo.reactionRequests)

        repo.reactionGate!!.complete(Unit)
        runCurrent()
        assertEquals(listOf<Pair<Long, Reaction?>>(1L to Reaction.LOVE, 1L to Reaction.WOW), repo.reactionRequests)
        assertEquals(Reaction.WOW, repo.reactionRequests.last().second)
        assertEquals(Reaction.WOW, vm.post(1)?.myReaction)
        assertEquals(9, vm.post(1)?.reactionCount)
        assertEquals("", vm.state.value.message)
    }

    @Test
    fun tapOnAReactedPostRemovesIt() = runTest {
        repo.postsResult = { _, _ -> page(listOf(post(1, reactionCount = 2, myReaction = Reaction.LOVE))) }
        repo.reactionResult = RequestState.Success(ApiBaseResponse(data = ReactionSummary(reactionCount = 1, myReaction = null)))
        val vm = open()

        vm.onEvent(GroupEvent.ToggleLike(1))
        runCurrent()
        assertEquals(listOf<Pair<Long, Reaction?>>(1L to null), repo.reactionRequests)
        assertNull(vm.post(1)?.myReaction)
        assertEquals(1, vm.post(1)?.reactionCount)
    }

    @Test
    fun reactingToADeletedPostRemovesIt() = runTest {
        repo.reactionResult = RequestState.Error(ServerMessage.wrap("Post not found."), StatusCode.NotFound)
        val vm = open()

        vm.onEvent(GroupEvent.React(1, Reaction.HAHA))
        runCurrent()
        assertNull(vm.post(1))
        assertEquals(listOf(2L), vm.state.value.posts.map { it.id })
        assertEquals("post_gone", vm.state.value.message)
    }

    @Test
    fun forbiddenDeleteShowsTheServerMessage() = runTest {
        val text = "Only the author or the group's owner can delete this post."
        repo.deletePostResult = RequestState.Error(ServerMessage.wrap(text), StatusCode.Forbidden)
        val vm = open()

        vm.onEvent(GroupEvent.DeletePost(1))
        runCurrent()
        assertEquals(listOf(1L), repo.deletePostRequests)
        assertEquals(listOf(1L, 2L), vm.state.value.posts.map { it.id })
        assertEquals(ServerMessage.wrap(text), vm.state.value.message)
    }

    @Test
    fun deleteRemovesThePost() = runTest {
        val vm = open()
        vm.onEvent(GroupEvent.DeletePost(1))
        vm.onEvent(GroupEvent.DeletePost(1))
        runCurrent()
        assertEquals(listOf(1L), repo.deletePostRequests)
        assertEquals(listOf(2L), vm.state.value.posts.map { it.id })
        assertEquals("", vm.state.value.message)
    }

    @Test
    fun deletingInTheFeedTellsTheOpenScreens() = runTest {
        val vm = open()
        val heard = mutableListOf<GroupUpdates.Change>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { GroupUpdates.changes.collect { heard += it } }
        vm.onEvent(GroupEvent.DeletePost(1))
        runCurrent()
        assertEquals(listOf<GroupUpdates.Change>(GroupUpdates.Change.PostGone(1)), heard)
    }

    @Test
    fun scrollFlagClearsWhenInterrupted() = runTest {
        val vm = open()
        GroupUpdates.postSaved(post(41), isNew = true)
        runCurrent()
        assertTrue(vm.state.value.scrollToTop)

        // The user touches the list: the scroll is cancelled, and the flag must not stay set.
        val scrolling = launch { vm.showNewPost { awaitCancellation() } }
        runCurrent()
        scrolling.cancel()
        runCurrent()
        assertFalse(vm.state.value.scrollToTop)
    }

    @Test
    fun newPostAppearsOnceAndPagingDoesNotDuplicate() = runTest {
        // 40 posts, newest first: page 1 is 40..21. Once a new post (41) exists, page 2 starts at 21.
        repo.postsResult = { _, number ->
            if (number == 1) page(((40L downTo 21L).map { post(it) }), page = 1, lastPage = 2, total = 40)
            else page(((21L downTo 2L).map { post(it) }), page = 2, lastPage = 3, total = 41)
        }
        val vm = open()
        assertEquals(20, vm.state.value.posts.size)

        vm.onEvent(GroupEvent.PostSaved(post(41), isNew = true))
        runCurrent()
        assertEquals(41L, vm.state.value.posts.first().id)
        assertEquals(21, vm.state.value.posts.size)

        // Saved again (the editor's update reaching the page twice): still once.
        GroupUpdates.postSaved(post(41, body = "Again"), isNew = false)
        runCurrent()
        assertEquals(1, vm.state.value.posts.count { it.id == 41L })

        vm.onEvent(GroupEvent.LoadMorePosts)
        runCurrent()
        val ids = vm.state.value.posts.map { it.id }
        assertEquals(ids.distinct(), ids)
        assertEquals((41L downTo 2L).toList(), ids)
    }

    @Test
    fun editedPostReplacesItsRow() = runTest {
        val vm = open()
        vm.onEvent(GroupEvent.PostSaved(post(2, body = "Edited").copy(edited = true), isNew = false))
        runCurrent()
        assertEquals(listOf(1L, 2L), vm.state.value.posts.map { it.id })
        assertEquals("Edited", vm.post(2)?.body)
        assertTrue(vm.post(2)?.edited == true)

        // A post of another group is not this page's.
        vm.onEvent(GroupEvent.PostSaved(post(77).copy(groupId = 6), isNew = true))
        runCurrent()
        assertNull(vm.post(77))
    }

    @Test
    fun aPostDeletedWhileBeingEditedLeavesTheFeed() = runTest {
        val vm = open()
        GroupUpdates.postGone(2)
        runCurrent()
        assertEquals(listOf(1L), vm.state.value.posts.map { it.id })
    }

    @Test
    fun aPostChangedOnItsPageUpdatesItsRow() = runTest {
        val vm = open()
        GroupUpdates.postChanged(post(2).copy(commentCount = 6, reactionCount = 1, myReaction = Reaction.WOW))
        runCurrent()
        assertEquals(listOf(1L, 2L), vm.state.value.posts.map { it.id })
        assertEquals(6, vm.post(2)?.commentCount)
        assertEquals(Reaction.WOW, vm.post(2)?.myReaction)
    }

    @Test
    fun aPostChangedOnItsPageIsNeverAdded() = runTest {
        val vm = open()
        // Not in the rows loaded (an older page, or another group): it stays out.
        GroupUpdates.postChanged(post(40).copy(commentCount = 1))
        runCurrent()
        assertEquals(listOf(1L, 2L), vm.state.value.posts.map { it.id })
    }

    @Test
    fun anEditedPostThatIsNotShownIsNotAdded() = runTest {
        val vm = open()
        // Edited from its own page while its row is on a page not loaded here.
        GroupUpdates.postSaved(post(40, body = "Edited"), isNew = false)
        runCurrent()
        assertEquals(listOf(1L, 2L), vm.state.value.posts.map { it.id })
    }

    @Test
    fun myNewPostScrollsTheFeedToTheTop() = runTest {
        val vm = open()
        assertFalse(vm.state.value.scrollToTop)
        GroupUpdates.postSaved(post(41), isNew = true)
        runCurrent()
        assertTrue(vm.state.value.scrollToTop)
        vm.onEvent(GroupEvent.ScrolledToTop)
        runCurrent()
        assertFalse(vm.state.value.scrollToTop)

        // An edit stays where it is.
        GroupUpdates.postSaved(post(2, body = "Edited"), isNew = false)
        runCurrent()
        assertFalse(vm.state.value.scrollToTop)
    }

    @Test
    fun reactionsStillReachTheServerAfterLeaving() = runTest {
        repo.reactionGate = CompletableDeferred()
        val vm = open()
        vm.onEvent(GroupEvent.React(1, Reaction.LOVE))
        runCurrent()
        vm.onEvent(GroupEvent.React(1, Reaction.WOW))
        runCurrent()

        models.disposeAll()
        repo.reactionGate!!.complete(Unit)
        runCurrent()
        // The queued newer choice is sent too: the server ends on it.
        assertEquals(listOf<Pair<Long, Reaction?>>(1L to Reaction.LOVE, 1L to Reaction.WOW), repo.reactionRequests)
    }

    @Test
    fun aFailureInTheMiddleOfAReactionChainEndsOnTheLastChoice() = runTest {
        repo.reactionGate = CompletableDeferred()
        repo.reactionAnswer = { _, reaction ->
            if (reaction == Reaction.LOVE) RequestState.Error("boom", StatusCode.InternalServerError)
            else RequestState.Success(ApiBaseResponse(data = ReactionSummary(reactionCount = 4, myReaction = reaction)))
        }
        val vm = open()
        vm.onEvent(GroupEvent.React(1, Reaction.LOVE))
        runCurrent()
        vm.onEvent(GroupEvent.React(1, Reaction.WOW))
        runCurrent()

        repo.reactionGate!!.complete(Unit)
        runCurrent()
        assertEquals(listOf<Pair<Long, Reaction?>>(1L to Reaction.LOVE, 1L to Reaction.WOW), repo.reactionRequests)
        assertEquals(Reaction.WOW, vm.post(1)?.myReaction)
        assertEquals(4, vm.post(1)?.reactionCount)
        assertEquals("", vm.state.value.message)
    }
}
