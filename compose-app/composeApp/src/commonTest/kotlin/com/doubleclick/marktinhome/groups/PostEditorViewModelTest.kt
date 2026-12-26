package com.doubleclick.marktinhome.groups

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.group.Post
import com.doubleclick.domain.model.group.PostMedia
import com.doubleclick.domain.model.group.PostMediaType
import com.doubleclick.domain.model.group.PostRequest
import com.doubleclick.domain.model.upload.Upload
import com.doubleclick.domain.usecase.GroupUseCase
import com.doubleclick.domain.usecase.UploadUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.core.image.PickedImage
import com.doubleclick.marktinhome.core.media.PickedFile
import com.doubleclick.marktinhome.profile.FakeUploadRepo
import com.doubleclick.marktinhome.ui.user.screens.groups.GroupUpdates
import com.doubleclick.marktinhome.ui.user.screens.groups.post.EditorMedia
import com.doubleclick.marktinhome.ui.user.screens.groups.post.PostEditorEvent
import com.doubleclick.marktinhome.ui.user.screens.groups.post.PostEditorViewModel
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

@OptIn(ExperimentalCoroutinesApi::class)
class PostEditorViewModelTest {

    private val saved = Post(id = 50, groupId = 5, body = "Hello")
    private val repo = FakeGroupRepo().apply { postResult = RequestState.Success(ApiBaseResponse(data = saved)) }
    private val uploads = FakeUploadRepo().apply {
        resultFor = { name -> RequestState.Success(ApiBaseResponse(data = Upload(id = 1, url = "/files/$name"))) }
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

    private fun photo(name: String) = PickedImage(ByteArray(10), name, "image/jpeg")

    /** A non-immediate main dispatcher, like Voyager's `screenModelScope` on a device. */
    private fun TestScope.open(post: Post? = null): PostEditorViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        return models.create { PostEditorViewModel(GroupUseCase(repo), UploadUseCase(uploads), 5, post) }
    }

    @Test
    fun failedUploadKeepsThePostBackAndRetryResumes() = runTest {
        uploads.resultFor = { name ->
            if (name == "p2.jpg" && uploads.uploads.size == 2) RequestState.Error("boom", StatusCode.InternalServerError)
            else RequestState.Success(ApiBaseResponse(data = Upload(id = 1, url = "/files/$name")))
        }
        val vm = open()
        vm.onEvent(PostEditorEvent.BodyChanged("Three photos"))
        vm.onEvent(PostEditorEvent.AddPhotos(listOf(photo("p1.jpg"), photo("p2.jpg"), photo("p3.jpg"))))
        vm.onEvent(PostEditorEvent.Post)
        runCurrent()

        assertTrue(repo.createPostRequests.isEmpty())
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.message)
        assertFalse(vm.state.value.isPosting)
        // The first one keeps its URL; the failed one and the next are still to upload.
        val items = vm.state.value.items
        assertEquals(3, items.size)
        assertEquals("/files/p1.jpg", (items[0] as EditorMedia.Remote).url)
        assertTrue(items[1] is EditorMedia.Local)
        assertTrue(items[2] is EditorMedia.Local)

        vm.onEvent(PostEditorEvent.Post)
        runCurrent()
        assertEquals(listOf("p1.jpg", "p2.jpg", "p2.jpg", "p3.jpg"), uploads.uploads.map { it.second })
        val sent = repo.createPostRequests.single()
        assertEquals(5L, sent.first)
        assertEquals(
            PostRequest(
                body = "Three photos",
                media = listOf("p1.jpg", "p2.jpg", "p3.jpg").map { PostMedia("/files/$it", PostMediaType.IMAGE) }
            ),
            sent.second
        )
        assertEquals(50L, vm.state.value.savedPostId)
    }

    @Test
    fun postButtonSendsOnce() = runTest {
        repo.writeGate = CompletableDeferred()
        val vm = open()
        vm.onEvent(PostEditorEvent.BodyChanged("Hi"))
        vm.onEvent(PostEditorEvent.Post)
        vm.onEvent(PostEditorEvent.Post)
        runCurrent()
        assertTrue(vm.state.value.isPosting)
        vm.onEvent(PostEditorEvent.Post)
        runCurrent()
        assertEquals(1, repo.createPostRequests.size)

        repo.writeGate!!.complete(Unit)
        runCurrent()
        assertEquals(1, repo.createPostRequests.size)
        assertEquals(50L, vm.state.value.savedPostId)
    }

    @Test
    fun emptyPostIsRefusedLocally() = runTest {
        val vm = open()
        vm.onEvent(PostEditorEvent.BodyChanged("   "))
        vm.onEvent(PostEditorEvent.Post)
        runCurrent()
        assertTrue(repo.createPostRequests.isEmpty())
        assertTrue(uploads.uploads.isEmpty())
        assertEquals("post_empty", vm.state.value.message)
        assertFalse(vm.state.value.isPosting)
    }

    @Test
    fun tooLongTextIsRefusedLocally() = runTest {
        val vm = open()
        vm.onEvent(PostEditorEvent.BodyChanged("a".repeat(5001)))
        vm.onEvent(PostEditorEvent.Post)
        runCurrent()
        assertTrue(repo.createPostRequests.isEmpty())
        assertEquals("post_body_too_long", vm.state.value.fieldErrors["body"])
    }

    @Test
    fun photosAndVideoCannotMix() = runTest {
        val vm = open()
        assertTrue(vm.state.value.canAddPhotos)
        assertTrue(vm.state.value.canAddVideo)
        vm.onEvent(PostEditorEvent.AddVideo(PickedFile(ByteArray(10), "clip.mp4", "video/mp4")))
        assertFalse(vm.state.value.canAddPhotos)
        assertFalse(vm.state.value.canAddVideo)

        // Photos picked anyway are refused.
        vm.onEvent(PostEditorEvent.AddPhotos(listOf(photo("p1.jpg"))))
        assertEquals(listOf(PostMediaType.VIDEO), vm.state.value.items.map { it.type })

        vm.onEvent(PostEditorEvent.Remove(vm.state.value.items.single().id))
        vm.onEvent(PostEditorEvent.AddPhotos(listOf(photo("p1.jpg"))))
        assertFalse(vm.state.value.canAddVideo)
        assertTrue(vm.state.value.canAddPhotos)
    }

    @Test
    fun aVideoThatIsNotMp4IsRefused() = runTest {
        val vm = open()
        vm.onEvent(PostEditorEvent.AddVideo(PickedFile(ByteArray(10), "clip.webm", "video/webm")))
        assertTrue(vm.state.value.items.isEmpty())
        assertEquals("chat_video_unsupported", vm.state.value.message)
    }

    @Test
    fun elevenPhotosAreRefused() = runTest {
        val vm = open()
        vm.onEvent(PostEditorEvent.AddPhotos((1..10).map { photo("p$it.jpg") }))
        assertEquals(10, vm.state.value.items.size)
        assertFalse(vm.state.value.canAddPhotos)

        vm.onEvent(PostEditorEvent.AddPhotos(listOf(photo("p11.jpg"), photo("p12.jpg"))))
        assertEquals(10, vm.state.value.items.size)
        assertEquals("post_too_many_photos", vm.state.value.message)
    }

    @Test
    fun editPrefillsAndKeepsExistingMedia() = runTest {
        repo.postResult = RequestState.Success(ApiBaseResponse(data = Post(id = 9, groupId = 5, body = "Hello")))
        val post = Post(
            id = 9,
            groupId = 5,
            body = "Hello",
            media = listOf(PostMedia("/files/a.jpg", PostMediaType.IMAGE), PostMedia("/files/b.jpg", PostMediaType.IMAGE))
        )
        val vm = open(post)
        assertEquals("Hello", vm.state.value.body)
        assertTrue(vm.state.value.isEditing)
        assertEquals(listOf("/files/a.jpg", "/files/b.jpg"), vm.state.value.items.map { (it as EditorMedia.Remote).url })

        vm.onEvent(PostEditorEvent.Remove(vm.state.value.items.first().id))
        vm.onEvent(PostEditorEvent.Post)
        runCurrent()
        assertTrue(uploads.uploads.isEmpty())
        assertTrue(repo.createPostRequests.isEmpty())
        assertEquals(
            listOf(9L to PostRequest(body = "Hello", media = listOf(PostMedia("/files/b.jpg", PostMediaType.IMAGE)))),
            repo.updatePostRequests
        )
        assertEquals(9L, vm.state.value.savedPostId)
    }

    @Test
    fun leavingAfterTheRequestWasSentStillPosts() = runTest {
        repo.writeGate = CompletableDeferred()
        val handedBack = mutableListOf<GroupUpdates.Change>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { GroupUpdates.changes.collect { handedBack += it } }
        val vm = open()
        vm.onEvent(PostEditorEvent.BodyChanged("Bye"))
        vm.onEvent(PostEditorEvent.AddPhotos(listOf(photo("p1.jpg"))))
        vm.onEvent(PostEditorEvent.Post)
        runCurrent()
        assertEquals(1, repo.createPostRequests.size)
        assertTrue(vm.state.value.requestSent)

        models.disposeAll()
        repo.writeGate!!.complete(Unit)
        runCurrent()
        assertEquals(
            PostRequest(body = "Bye", media = listOf(PostMedia("/files/p1.jpg", PostMediaType.IMAGE))),
            repo.createPostRequests.single().second
        )
        // The saved post still reaches the feed.
        assertEquals(listOf<GroupUpdates.Change>(GroupUpdates.Change.PostSaved(saved, isNew = true)), handedBack)
    }

    @Test
    fun discardingWhileUploadingPostsNothing() = runTest {
        uploads.gate = CompletableDeferred()
        val vm = open()
        vm.onEvent(PostEditorEvent.AddPhotos(listOf(photo("p1.jpg"), photo("p2.jpg"))))
        vm.onEvent(PostEditorEvent.Post)
        runCurrent()
        assertFalse(vm.state.value.requestSent)

        vm.onEvent(PostEditorEvent.Discard)
        models.disposeAll()
        uploads.gate!!.complete(Unit)
        runCurrent()
        assertTrue(repo.createPostRequests.isEmpty())
        assertNull(vm.state.value.savedPostId)
    }

    @Test
    fun resumedUploadCountsOutOfAllPickedFiles() = runTest {
        uploads.resultFor = { name ->
            if (name == "p2.jpg" && uploads.uploads.size == 2) RequestState.Error("boom", StatusCode.InternalServerError)
            else RequestState.Success(ApiBaseResponse(data = Upload(id = 1, url = "/files/$name")))
        }
        val vm = open()
        vm.onEvent(PostEditorEvent.AddPhotos(listOf(photo("p1.jpg"), photo("p2.jpg"), photo("p3.jpg"))))
        vm.onEvent(PostEditorEvent.Post)
        runCurrent()
        assertEquals(1, vm.state.value.uploaded)

        // The retry goes on from the 2nd of 3 ("Uploading 2 of 3"), not "1 of 2".
        uploads.gate = CompletableDeferred()
        vm.onEvent(PostEditorEvent.Post)
        runCurrent()
        assertTrue(vm.state.value.isUploading)
        assertEquals(1, vm.state.value.uploaded)
        assertEquals(3, vm.state.value.toUpload)

        uploads.gate!!.complete(Unit)
        runCurrent()
        assertEquals(3, vm.state.value.uploaded)
        assertEquals(50L, vm.state.value.savedPostId)
    }

    @Test
    fun editingWarnsThatUnknownMediaIsDropped() = runTest {
        repo.postResult = RequestState.Success(ApiBaseResponse(data = Post(id = 9, groupId = 5, body = "Hello")))
        val post = Post(
            id = 9,
            groupId = 5,
            body = "Hello",
            media = listOf(PostMedia("/files/a.jpg", PostMediaType.IMAGE), PostMedia("/files/x.bin", PostMediaType.UNKNOWN))
        )
        val vm = open(post)
        assertEquals(1, vm.state.value.droppedAttachments)
        assertEquals(listOf("/files/a.jpg"), vm.state.value.items.map { (it as EditorMedia.Remote).url })

        vm.onEvent(PostEditorEvent.Post)
        runCurrent()
        // Never sent back: the backend would refuse the type.
        assertEquals(listOf(PostMedia("/files/a.jpg", PostMediaType.IMAGE)), repo.updatePostRequests.single().second.media)

        // A new post has nothing to drop.
        models.disposeAll()
        assertEquals(0, open().state.value.droppedAttachments)
    }

    @Test
    fun editingADeletedPostTakesItOffTheFeed() = runTest {
        repo.postResult = RequestState.Error(ServerMessage.wrap("Post not found."), StatusCode.NotFound)
        val handedBack = mutableListOf<GroupUpdates.Change>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { GroupUpdates.changes.collect { handedBack += it } }
        val vm = open(Post(id = 9, groupId = 5, body = "Hello"))
        vm.onEvent(PostEditorEvent.Post)
        runCurrent()
        assertEquals("post_gone", vm.state.value.message)
        assertNull(vm.state.value.savedPostId)
        assertEquals(listOf<GroupUpdates.Change>(GroupUpdates.Change.PostGone(9)), handedBack)
    }

    @Test
    fun aDraftAsksBeforeLeaving() = runTest {
        val vm = open()
        assertFalse(vm.state.value.hasDraft)
        vm.onEvent(PostEditorEvent.BodyChanged("Hello"))
        assertTrue(vm.state.value.hasDraft)
        vm.onEvent(PostEditorEvent.BodyChanged("  "))
        assertFalse(vm.state.value.hasDraft)
        vm.onEvent(PostEditorEvent.AddPhotos(listOf(photo("p1.jpg"))))
        assertTrue(vm.state.value.hasDraft)

        // While posting, Back follows the upload rules instead.
        uploads.gate = CompletableDeferred()
        vm.onEvent(PostEditorEvent.Post)
        assertFalse(vm.state.value.hasDraft)
        uploads.gate!!.complete(Unit)
        runCurrent()
    }

    @Test
    fun anEditIsADraftOnlyOnceChanged() = runTest {
        val vm = open(Post(id = 9, groupId = 5, body = "Hello", media = listOf(PostMedia("/files/a.jpg", PostMediaType.IMAGE))))
        assertFalse(vm.state.value.hasDraft)
        vm.onEvent(PostEditorEvent.BodyChanged("Hello again"))
        assertTrue(vm.state.value.hasDraft)
        vm.onEvent(PostEditorEvent.BodyChanged("Hello"))
        assertFalse(vm.state.value.hasDraft)
        vm.onEvent(PostEditorEvent.Remove(vm.state.value.items.single().id))
        assertTrue(vm.state.value.hasDraft)
    }
}
