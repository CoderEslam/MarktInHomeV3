package com.doubleclick.marktinhome.groups

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.PageMeta
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.group.CommentLike
import com.doubleclick.domain.model.group.Post
import com.doubleclick.domain.model.group.PostComment
import com.doubleclick.domain.model.group.Reaction
import com.doubleclick.domain.model.group.ReactionSummary
import com.doubleclick.domain.usecase.GroupUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.ui.user.screens.groups.GroupUpdates
import com.doubleclick.marktinhome.ui.user.screens.groups.post.detail.PostEvent
import com.doubleclick.marktinhome.ui.user.screens.groups.post.detail.PostViewModel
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
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The post page: the post, its comments and replies, sending, likes and deletes. */
@OptIn(ExperimentalCoroutinesApi::class)
class PostViewModelTest {

    private val post = Post(id = 9, groupId = 5, body = "Hello", reactionCount = 2, commentCount = 4, canDelete = true)
    private val c1 = comment(1, replyCount = 2)
    private val c2 = comment(2)
    private val reply1 = comment(11, parent = 1)
    private val reply2 = comment(12, parent = 1)

    private val repo = FakeGroupRepo().apply {
        postResult = RequestState.Success(ApiBaseResponse(data = post))
        commentsResult = { _, _ -> page(listOf(c1, c2)) }
        repliesResult = { _, _ -> page(listOf(reply1, reply2)) }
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

    private fun comment(id: Long, parent: Long? = null, likeCount: Int = 0, likedByMe: Boolean = false, replyCount: Int = 0) =
        PostComment(
            id = id, postId = 9, parentCommentId = parent, body = "Comment $id",
            likeCount = likeCount, likedByMe = likedByMe, replyCount = replyCount, canDelete = true
        )

    private fun page(rows: List<PostComment>, page: Int = 1, lastPage: Int = 1, total: Int = rows.size) =
        RequestState.Success(ApiPagedResponse(data = rows, meta = PageMeta(currentPage = page, perPage = 20, total = total, lastPage = lastPage)))

    private fun added(comment: PostComment) = RequestState.Success(ApiBaseResponse(data = comment))

    /** A non-immediate main dispatcher, like Voyager's `screenModelScope` on a device. */
    private fun TestScope.open(): PostViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val vm = models.create { PostViewModel(GroupUseCase(repo), 9) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        runCurrent()
        return vm
    }

    private fun PostViewModel.comment(id: Long): PostComment? = state.value.comments.firstOrNull { it.id == id }

    @Test
    fun loadsPostAndFirstCommentsPage() = runTest {
        val vm = open()
        assertEquals(post, vm.state.value.post)
        assertFalse(vm.state.value.isLoading)
        assertEquals(listOf(9L to 1), repo.commentsRequests)
        assertEquals(listOf(1L, 2L), vm.state.value.comments.map { it.id })
        assertFalse(vm.state.value.isLoadingComments)
    }

    @Test
    fun newCommentAppearsOnceAtTheEnd() = runTest {
        val vm = open()
        val mine = comment(3)
        repo.addCommentResult = added(mine)

        vm.onEvent(PostEvent.InputChanged("  New one "))
        vm.onEvent(PostEvent.Send)
        runCurrent()
        assertEquals("New one", repo.addCommentRequests.single().second.body)
        assertNull(repo.addCommentRequests.single().second.parentCommentId)
        assertEquals(listOf(1L, 2L, 3L), vm.state.value.comments.map { it.id })
        assertEquals(5, vm.state.value.post?.commentCount)
        assertEquals("", vm.state.value.input)
        assertFalse(vm.state.value.isSending)

        // The next refresh returns it too: still once.
        repo.commentsResult = { _, _ -> page(listOf(c1, c2, mine)) }
        vm.onEvent(PostEvent.Refresh)
        runCurrent()
        assertEquals(listOf(1L, 2L, 3L), vm.state.value.comments.map { it.id })
    }

    @Test
    fun newCommentIsOnlyCountedWhileTheLastPageIsNotLoaded() = runTest {
        repo.commentsResult = { _, _ -> page(listOf(c1, c2), lastPage = 2, total = 25) }
        val vm = open()
        repo.addCommentResult = added(comment(30))

        vm.onEvent(PostEvent.InputChanged("Late"))
        vm.onEvent(PostEvent.Send)
        runCurrent()
        assertEquals(listOf(1L, 2L), vm.state.value.comments.map { it.id })
        assertEquals(5, vm.state.value.post?.commentCount)
    }

    @Test
    fun replyGoesUnderItsCommentAndRaisesTheCount() = runTest {
        val vm = open()
        val mine = comment(13, parent = 1)
        repo.addCommentResult = added(mine)

        vm.onEvent(PostEvent.ReplyTo(c1))
        runCurrent()
        assertEquals(c1, vm.state.value.replyingTo)
        vm.onEvent(PostEvent.InputChanged("My reply"))
        vm.onEvent(PostEvent.Send)
        runCurrent()

        assertEquals(1L, repo.addCommentRequests.single().second.parentCommentId)
        val replies = vm.state.value.replies.getValue(1)
        assertTrue(replies.expanded)
        assertTrue(replies.items.any { it.id == 13L })
        // Opening them loaded the others, and the new one stays last.
        assertEquals(listOf(11L, 12L, 13L), replies.items.map { it.id })
        assertEquals(3, vm.comment(1)?.replyCount)
        assertEquals(5, vm.state.value.post?.commentCount)
        assertNull(vm.state.value.replyingTo)
        assertEquals("", vm.state.value.input)
    }

    @Test
    fun replyToAReplyTargetsTheParent() = runTest {
        val vm = open()
        repo.addCommentResult = added(comment(13, parent = 1))
        vm.onEvent(PostEvent.ToggleReplies(1))
        runCurrent()

        vm.onEvent(PostEvent.ReplyTo(reply2))
        vm.onEvent(PostEvent.InputChanged("Answer"))
        vm.onEvent(PostEvent.Send)
        runCurrent()
        assertEquals(1L, repo.addCommentRequests.single().second.parentCommentId)
        assertEquals(listOf(11L, 12L, 13L), vm.state.value.replies.getValue(1).items.map { it.id })
    }

    @Test
    fun repliesLoadOnFirstExpandOnly() = runTest {
        val vm = open()
        vm.onEvent(PostEvent.ToggleReplies(1))
        runCurrent()
        assertTrue(vm.state.value.replies.getValue(1).expanded)
        assertEquals(listOf(11L, 12L), vm.state.value.replies.getValue(1).items.map { it.id })

        vm.onEvent(PostEvent.ToggleReplies(1))
        runCurrent()
        // Hidden, not lost.
        assertFalse(vm.state.value.replies.getValue(1).expanded)
        assertEquals(2, vm.state.value.replies.getValue(1).items.size)

        vm.onEvent(PostEvent.ToggleReplies(1))
        runCurrent()
        assertTrue(vm.state.value.replies.getValue(1).expanded)
        assertEquals(listOf(1L to 1), repo.repliesRequests)
    }

    @Test
    fun moreRepliesLoadTheNextPage() = runTest {
        repo.repliesResult = { _, number ->
            if (number == 1) page(listOf(reply1), page = 1, lastPage = 2, total = 2)
            else page(listOf(reply2), page = 2, lastPage = 2, total = 2)
        }
        val vm = open()
        vm.onEvent(PostEvent.ToggleReplies(1))
        runCurrent()
        assertTrue(vm.state.value.replies.getValue(1).hasMore)

        vm.onEvent(PostEvent.LoadMoreReplies(1))
        vm.onEvent(PostEvent.LoadMoreReplies(1))
        runCurrent()
        assertEquals(listOf(1L to 1, 1L to 2), repo.repliesRequests)
        assertEquals(listOf(11L, 12L), vm.state.value.replies.getValue(1).items.map { it.id })
        assertFalse(vm.state.value.replies.getValue(1).hasMore)
    }

    @Test
    fun commentLikeIsOptimisticAndRollsBack() = runTest {
        repo.commentsResult = { _, _ -> page(listOf(comment(1, likeCount = 3), c2)) }
        val gate = CompletableDeferred<Unit>()
        val vm = open()
        repo.commentLikeResult = RequestState.Error("boom", StatusCode.InternalServerError)
        repo.commentLikeGate = gate

        vm.onEvent(PostEvent.ToggleLike(1))
        runCurrent()
        assertTrue(vm.comment(1)?.likedByMe == true)
        assertEquals(4, vm.comment(1)?.likeCount)
        assertEquals(listOf(1L to true), repo.commentLikeRequests)

        gate.complete(Unit)
        runCurrent()
        assertFalse(vm.comment(1)?.likedByMe == true)
        assertEquals(3, vm.comment(1)?.likeCount)
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.message)
    }

    @Test
    fun commentLikeTakesTheServerCounts() = runTest {
        val vm = open()
        vm.onEvent(PostEvent.ToggleReplies(1))
        runCurrent()
        repo.commentLikeResult = RequestState.Success(ApiBaseResponse(data = CommentLike(likeCount = 7, likedByMe = true)))

        vm.onEvent(PostEvent.ToggleLike(12))
        runCurrent()
        val liked = vm.state.value.replies.getValue(1).items.first { it.id == 12L }
        assertEquals(7, liked.likeCount)
        assertTrue(liked.likedByMe)
    }

    @Test
    fun replyingToADeletedCommentRemovesIt() = runTest {
        val vm = open()
        repo.addCommentResult = RequestState.Error(
            ServerMessage.wrap("You can only reply to a comment on this post."),
            StatusCode.UnProcessableEntity,
            fieldErrors = mapOf("parentCommentId" to listOf("You can only reply to a comment on this post."))
        )
        vm.onEvent(PostEvent.ToggleReplies(1))
        runCurrent()

        vm.onEvent(PostEvent.ReplyTo(c1))
        vm.onEvent(PostEvent.InputChanged("Too late"))
        vm.onEvent(PostEvent.Send)
        runCurrent()
        assertNull(vm.comment(1))
        assertNull(vm.state.value.replies[1])
        assertNull(vm.state.value.replyingTo)
        assertEquals("comment_gone", vm.state.value.message)
        // The text stays, to send as a comment.
        assertEquals("Too late", vm.state.value.input)
        assertEquals(1, vm.state.value.post?.commentCount)
    }

    @Test
    fun likingADeletedCommentRemovesIt() = runTest {
        val vm = open()
        repo.commentLikeResult = RequestState.Error(ServerMessage.wrap("Comment not found."), StatusCode.NotFound)
        vm.onEvent(PostEvent.ToggleLike(2))
        runCurrent()
        assertNull(vm.comment(2))
        assertEquals("comment_gone", vm.state.value.message)
    }

    @Test
    fun deleteCommentRemovesItAndItsReplies() = runTest {
        val vm = open()
        vm.onEvent(PostEvent.ToggleReplies(1))
        runCurrent()

        vm.onEvent(PostEvent.DeleteComment(1))
        vm.onEvent(PostEvent.DeleteComment(1))
        runCurrent()
        assertEquals(listOf(1L), repo.deleteCommentRequests)
        assertEquals(listOf(2L), vm.state.value.comments.map { it.id })
        assertNull(vm.state.value.replies[1])
        // The comment and its two replies.
        assertEquals(1, vm.state.value.post?.commentCount)
        assertEquals("", vm.state.value.message)
    }

    @Test
    fun deleteReplyLowersItsCommentsCount() = runTest {
        val vm = open()
        vm.onEvent(PostEvent.ToggleReplies(1))
        runCurrent()

        vm.onEvent(PostEvent.DeleteComment(11))
        runCurrent()
        assertEquals(listOf(12L), vm.state.value.replies.getValue(1).items.map { it.id })
        assertEquals(1, vm.comment(1)?.replyCount)
        assertEquals(3, vm.state.value.post?.commentCount)
    }

    @Test
    fun sendButtonSendsOnce() = runTest {
        repo.addCommentGate = CompletableDeferred()
        repo.addCommentResult = added(comment(3))
        val vm = open()

        vm.onEvent(PostEvent.InputChanged("Once"))
        vm.onEvent(PostEvent.Send)
        vm.onEvent(PostEvent.Send)
        runCurrent()
        assertTrue(vm.state.value.isSending)
        vm.onEvent(PostEvent.Send)
        repo.addCommentGate!!.complete(Unit)
        runCurrent()
        assertEquals(1, repo.addCommentRequests.size)
        assertEquals(1, vm.state.value.comments.count { it.id == 3L })
    }

    @Test
    fun blankInputDoesNothing() = runTest {
        val vm = open()
        vm.onEvent(PostEvent.InputChanged("   "))
        vm.onEvent(PostEvent.Send)
        runCurrent()
        assertTrue(repo.addCommentRequests.isEmpty())
        assertFalse(vm.state.value.isSending)
    }

    @Test
    fun missingPostShowsGoneState() = runTest {
        repo.postResult = RequestState.Error(ServerMessage.wrap("Post not found."), StatusCode.NotFound)
        val vm = open()
        assertTrue(vm.state.value.gone)
        assertNull(vm.state.value.post)
        assertEquals("", vm.state.value.error)
    }

    @Test
    fun postReactionWorksAsInTheFeedAndReachesTheFeed() = runTest {
        repo.reactionResult = RequestState.Success(ApiBaseResponse(data = ReactionSummary(reactionCount = 3, myReaction = Reaction.LOVE)))
        val vm = open()
        val heard = mutableListOf<GroupUpdates.Change>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { GroupUpdates.changes.collect { heard += it } }

        vm.onEvent(PostEvent.React(Reaction.LOVE))
        runCurrent()
        assertEquals(listOf<Pair<Long, Reaction?>>(9L to Reaction.LOVE), repo.reactionRequests)
        assertEquals(Reaction.LOVE, vm.state.value.post?.myReaction)
        assertEquals(3, vm.state.value.post?.reactionCount)
        val last = heard.filterIsInstance<GroupUpdates.Change.PostChanged>().last()
        assertEquals(Reaction.LOVE, last.post.myReaction)
        assertEquals(3, last.post.reactionCount)
    }

    @Test
    fun newCommentCountReachesTheFeed() = runTest {
        val vm = open()
        repo.addCommentResult = added(comment(3))
        val heard = mutableListOf<GroupUpdates.Change>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { GroupUpdates.changes.collect { heard += it } }

        vm.onEvent(PostEvent.InputChanged("Hi"))
        vm.onEvent(PostEvent.Send)
        runCurrent()
        val changed = heard.single() as GroupUpdates.Change.PostChanged
        assertEquals(5, changed.post.commentCount)
        // The page's own news does not undo its later changes.
        assertEquals(5, vm.state.value.post?.commentCount)
    }

    @Test
    fun deletingThePostClosesThePageAndTellsTheFeed() = runTest {
        val vm = open()
        val heard = mutableListOf<GroupUpdates.Change>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { GroupUpdates.changes.collect { heard += it } }

        vm.onEvent(PostEvent.DeletePost)
        runCurrent()
        assertEquals(listOf(9L), repo.deletePostRequests)
        assertTrue(vm.state.value.deleted)
        assertEquals(listOf<GroupUpdates.Change>(GroupUpdates.Change.PostGone(9)), heard)
    }

    @Test
    fun aPostDeletedElsewhereShowsGoneOnAnAction() = runTest {
        val vm = open()
        repo.reactionResult = RequestState.Error(ServerMessage.wrap("Post not found."), StatusCode.NotFound)
        vm.onEvent(PostEvent.ToggleReaction)
        runCurrent()
        assertTrue(vm.state.value.gone)
        assertFalse(vm.state.value.deleted)
    }

    @Test
    fun postEditedInTheEditorReplacesItsTextButKeepsTheCounts() = runTest {
        val vm = open()
        GroupUpdates.postSaved(post.copy(body = "Edited", edited = true, commentCount = 0), isNew = false)
        runCurrent()
        assertEquals("Edited", vm.state.value.post?.body)
        assertTrue(vm.state.value.post?.edited == true)
        assertEquals(4, vm.state.value.post?.commentCount)
    }

    @Test
    fun likeThenUnlikeWhileTheLikeIsInFlightEndsUnliked() = runTest {
        repo.commentsResult = { _, _ -> page(listOf(comment(1, likeCount = 3), c2)) }
        repo.commentLikeGate = CompletableDeferred()
        repo.commentLikeAnswer = { _, like -> RequestState.Success(ApiBaseResponse(data = CommentLike(likeCount = if (like) 4 else 3, likedByMe = like))) }
        val vm = open()

        vm.onEvent(PostEvent.ToggleLike(1))
        runCurrent()
        vm.onEvent(PostEvent.ToggleLike(1))
        runCurrent()
        // The second choice waits for the first answer, then goes.
        assertFalse(vm.comment(1)?.likedByMe == true)
        assertEquals(listOf(1L to true), repo.commentLikeRequests)

        repo.commentLikeGate!!.complete(Unit)
        runCurrent()
        assertEquals(listOf(1L to true, 1L to false), repo.commentLikeRequests)
        assertFalse(vm.comment(1)?.likedByMe == true)
        assertEquals(3, vm.comment(1)?.likeCount)
        assertEquals("", vm.state.value.message)
    }

    @Test
    fun failedLikeUndoesItsOwnChangeOnTheRowAsItIsNow() = runTest {
        repo.commentsResult = { _, _ -> page(listOf(comment(1, likeCount = 3), c2)) }
        val vm = open()
        repo.commentLikeGate = CompletableDeferred()
        repo.commentLikeResult = RequestState.Error("boom", StatusCode.InternalServerError)

        vm.onEvent(PostEvent.ToggleLike(1))
        runCurrent()
        // A refresh meanwhile brings newer counts (others liked it too).
        repo.commentsResult = { _, _ -> page(listOf(comment(1, likeCount = 7, likedByMe = true), c2)) }
        vm.onEvent(PostEvent.RefreshComments)
        runCurrent()
        assertEquals(7, vm.comment(1)?.likeCount)

        repo.commentLikeGate!!.complete(Unit)
        runCurrent()
        // Only my like is taken back, not the others' newer ones.
        assertFalse(vm.comment(1)?.likedByMe == true)
        assertEquals(6, vm.comment(1)?.likeCount)
    }

    @Test
    fun commentLikesStillReachTheServerAfterLeaving() = runTest {
        repo.commentLikeGate = CompletableDeferred()
        val vm = open()
        vm.onEvent(PostEvent.ToggleLike(1))
        runCurrent()
        vm.onEvent(PostEvent.ToggleLike(1))
        runCurrent()

        models.disposeAll()
        repo.commentLikeGate!!.complete(Unit)
        runCurrent()
        // The queued newer choice is sent too: the server ends on it.
        assertEquals(listOf(1L to true, 1L to false), repo.commentLikeRequests)
    }

    @Test
    fun leavingWhileACommentIsSentStillAddsIt() = runTest {
        repo.addCommentGate = CompletableDeferred()
        repo.addCommentResult = added(comment(3))
        val vm = open()
        val heard = mutableListOf<GroupUpdates.Change>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { GroupUpdates.changes.collect { heard += it } }
        vm.onEvent(PostEvent.InputChanged("Bye"))
        vm.onEvent(PostEvent.Send)
        runCurrent()

        models.disposeAll()
        repo.addCommentGate!!.complete(Unit)
        runCurrent()
        assertEquals(1, repo.addCommentRequests.size)
        // The answer was still handled: the feed hears the new count.
        assertEquals(5, (heard.last() as GroupUpdates.Change.PostChanged).post.commentCount)
    }

    @Test
    fun leavingWhileACommentIsDeletedStillDeletesIt() = runTest {
        repo.deleteCommentGate = CompletableDeferred()
        val vm = open()
        val heard = mutableListOf<GroupUpdates.Change>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { GroupUpdates.changes.collect { heard += it } }
        vm.onEvent(PostEvent.DeleteComment(1))
        runCurrent()

        models.disposeAll()
        repo.deleteCommentGate!!.complete(Unit)
        runCurrent()
        assertEquals(listOf(1L), repo.deleteCommentRequests)
        // The comment and its two replies.
        assertEquals(1, (heard.last() as GroupUpdates.Change.PostChanged).post.commentCount)
    }

    @Test
    fun replyingToACommentDeletedMeanwhile404RemovesIt() = runTest {
        val vm = open()
        repo.addCommentResult = RequestState.Error(ServerMessage.wrap("Comment not found."), StatusCode.NotFound)
        vm.onEvent(PostEvent.ReplyTo(c1))
        vm.onEvent(PostEvent.InputChanged("Too late"))
        vm.onEvent(PostEvent.Send)
        runCurrent()
        assertNull(vm.comment(1))
        assertNull(vm.state.value.replyingTo)
        assertEquals("comment_gone", vm.state.value.message)
        assertEquals("Too late", vm.state.value.input)
        assertFalse(vm.state.value.gone)
    }

    @Test
    fun staleRepliesPageAfterARefreshIsIgnored() = runTest {
        repo.repliesResult = { _, number ->
            if (number == 1) page(listOf(reply1), page = 1, lastPage = 2, total = 2)
            else page(listOf(reply2), page = 2, lastPage = 2, total = 2)
        }
        val vm = open()
        vm.onEvent(PostEvent.ToggleReplies(1))
        runCurrent()

        // More replies in flight, then hide, refresh and open again before page 2 answers.
        repo.repliesGate = CompletableDeferred()
        vm.onEvent(PostEvent.LoadMoreReplies(1))
        runCurrent()
        vm.onEvent(PostEvent.ToggleReplies(1))
        vm.onEvent(PostEvent.Refresh)
        runCurrent()
        vm.onEvent(PostEvent.ToggleReplies(1))
        runCurrent()
        assertTrue(vm.state.value.replies.getValue(1).isLoading)

        repo.repliesGate!!.complete(Unit)
        runCurrent()
        val replies = vm.state.value.replies.getValue(1)
        assertEquals(listOf(11L), replies.items.map { it.id })
        assertEquals(1, replies.page)
        assertTrue(replies.hasMore)
        assertFalse(replies.isLoading)
    }

    @Test
    fun sentCommentKeepsWhatWasTypedMeanwhile() = runTest {
        repo.addCommentGate = CompletableDeferred()
        repo.addCommentResult = added(comment(3))
        val vm = open()
        vm.onEvent(PostEvent.InputChanged("First"))
        vm.onEvent(PostEvent.Send)
        runCurrent()
        vm.onEvent(PostEvent.InputChanged("Second"))
        vm.onEvent(PostEvent.ReplyTo(c2))
        runCurrent()

        repo.addCommentGate!!.complete(Unit)
        runCurrent()
        assertEquals("Second", vm.state.value.input)
        assertEquals(c2, vm.state.value.replyingTo)
    }

    @Test
    fun commentSentDuringARefreshStays() = runTest {
        val vm = open()
        val mine = comment(3)
        repo.addCommentResult = added(mine)
        // The refresh's answer was read before the comment existed.
        repo.commentsGate = CompletableDeferred()
        vm.onEvent(PostEvent.RefreshComments)
        runCurrent()
        vm.onEvent(PostEvent.InputChanged("Mine"))
        vm.onEvent(PostEvent.Send)
        runCurrent()

        repo.commentsGate!!.complete(Unit)
        runCurrent()
        assertEquals(listOf(1L, 2L, 3L), vm.state.value.comments.map { it.id })
        assertEquals(3, vm.state.value.total)
    }

    @Test
    fun countedOnlyCommentRaisesTheTotal() = runTest {
        repo.commentsResult = { _, _ -> page(listOf(c1, c2), lastPage = 2, total = 25) }
        val vm = open()
        repo.addCommentResult = added(comment(30))
        vm.onEvent(PostEvent.InputChanged("Late"))
        vm.onEvent(PostEvent.Send)
        runCurrent()
        assertEquals(listOf(1L, 2L), vm.state.value.comments.map { it.id })
        assertEquals(26, vm.state.value.total)
    }
}
