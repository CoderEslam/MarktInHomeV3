package com.doubleclick.marktinhome.groups

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.group.Group
import com.doubleclick.domain.model.group.GroupRequest
import com.doubleclick.domain.usecase.GroupUseCase
import com.doubleclick.domain.usecase.UploadUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.core.image.PickedImage
import com.doubleclick.marktinhome.profile.FakeUploadRepo
import com.doubleclick.marktinhome.ui.user.screens.groups.GroupUpdates
import com.doubleclick.marktinhome.ui.user.screens.groups.create.CreateGroupEvent
import com.doubleclick.marktinhome.ui.user.screens.groups.create.CreateGroupViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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
class CreateGroupViewModelTest {

    private val repo = FakeGroupRepo().apply {
        groupResult = RequestState.Success(ApiBaseResponse(data = Group(id = 42, name = "Cairo Sellers", isOwner = true)))
    }
    private val uploads = FakeUploadRepo()
    private val models = TestScreenModels()
    private val photo = PickedImage(ByteArray(10), "photo.jpg", "image/jpeg")
    private val cover = PickedImage(ByteArray(20), "cover.jpg", "image/jpeg")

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
    private fun TestScope.open(): CreateGroupViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        return models.create { CreateGroupViewModel(GroupUseCase(repo), UploadUseCase(uploads)) }
    }

    private fun TestScope.fillStep1(vm: CreateGroupViewModel) {
        vm.onEvent(CreateGroupEvent.NameChanged("Cairo Sellers"))
        vm.onEvent(CreateGroupEvent.DetailsChanged("Buy and sell in Cairo."))
        vm.onEvent(CreateGroupEvent.Next)
        runCurrent()
    }

    @Test
    fun step1NeedsNameAndDetails() = runTest {
        val vm = open()
        vm.onEvent(CreateGroupEvent.NameChanged("  "))
        vm.onEvent(CreateGroupEvent.Next)
        runCurrent()
        assertEquals(1, vm.state.value.step)
        assertTrue(vm.state.value.fieldErrors.containsKey("name"))
        // Details are required too.
        assertTrue(vm.state.value.fieldErrors.containsKey("details"))

        // Typing in a field clears its error.
        vm.onEvent(CreateGroupEvent.NameChanged("Cairo Sellers"))
        assertFalse(vm.state.value.fieldErrors.containsKey("name"))

        vm.onEvent(CreateGroupEvent.DetailsChanged("Buy and sell."))
        vm.onEvent(CreateGroupEvent.Next)
        runCurrent()
        assertEquals(2, vm.state.value.step)
        assertTrue(vm.state.value.fieldErrors.isEmpty())
        assertTrue(repo.createGroupRequests.isEmpty())
    }

    @Test
    fun step1RejectsTooLongText() = runTest {
        val vm = open()
        vm.onEvent(CreateGroupEvent.NameChanged("a".repeat(101)))
        vm.onEvent(CreateGroupEvent.DetailsChanged("b".repeat(2001)))
        vm.onEvent(CreateGroupEvent.Next)
        runCurrent()
        assertEquals(1, vm.state.value.step)
        assertEquals(setOf("name", "details"), vm.state.value.fieldErrors.keys)
    }

    @Test
    fun skippingPhotosCreatesWithNullUrls() = runTest {
        val vm = open()
        fillStep1(vm)
        vm.onEvent(CreateGroupEvent.Skip)
        assertEquals(3, vm.state.value.step)
        vm.onEvent(CreateGroupEvent.Skip)
        vm.onEvent(CreateGroupEvent.Create)
        runCurrent()

        assertEquals(listOf(GroupRequest("Cairo Sellers", "Buy and sell in Cairo.", imageUrl = null, coverUrl = null)), repo.createGroupRequests)
        assertTrue(uploads.uploads.isEmpty())
        assertEquals(42L, vm.state.value.createdGroupId)
        assertFalse(vm.state.value.isCreating)
    }

    @Test
    fun uploadsThenCreates() = runTest {
        val vm = open()
        fillStep1(vm)
        vm.onEvent(CreateGroupEvent.PickImage(photo))
        vm.onEvent(CreateGroupEvent.Next)
        vm.onEvent(CreateGroupEvent.PickCover(cover))
        assertTrue(uploads.uploads.isEmpty(), "nothing is sent before Create")
        vm.onEvent(CreateGroupEvent.Create)
        runCurrent()

        assertEquals(listOf(Triple(10, "photo.jpg", "image/jpeg"), Triple(20, "cover.jpg", "image/jpeg")), uploads.uploads)
        val sent = repo.createGroupRequests.single()
        assertEquals("/files/2026/12/a.png", sent.imageUrl)
        assertEquals("/files/2026/12/a.png", sent.coverUrl)
        assertEquals(42L, vm.state.value.createdGroupId)
    }

    @Test
    fun failedCreateKeepsInputAndRetryDoesNotReupload() = runTest {
        val served = repo.groupResult
        repo.groupResult = RequestState.Error("boom", StatusCode.InternalServerError)
        val vm = open()
        fillStep1(vm)
        vm.onEvent(CreateGroupEvent.PickImage(photo))
        vm.onEvent(CreateGroupEvent.Next)
        vm.onEvent(CreateGroupEvent.PickCover(cover))
        vm.onEvent(CreateGroupEvent.Create)
        runCurrent()

        with(vm.state.value) {
            assertEquals("Cairo Sellers", name)
            assertEquals("Buy and sell in Cairo.", details)
            // Uploaded: the bytes are dropped, the URL is kept for the next try and the preview.
            assertNull(image)
            assertNull(this.cover)
            assertEquals("/files/2026/12/a.png", imageUrl)
            assertEquals("/files/2026/12/a.png", coverUrl)
            assertEquals(3, step)
            assertEquals("server_error_or_internet_connection_problem", message)
            assertNull(createdGroupId)
            assertFalse(isCreating)
        }

        repo.groupResult = served
        vm.onEvent(CreateGroupEvent.Create)
        runCurrent()
        assertEquals(2, uploads.uploads.size)
        assertEquals(2, repo.createGroupRequests.size)
        assertEquals(repo.createGroupRequests[0], repo.createGroupRequests[1])
        assertEquals(42L, vm.state.value.createdGroupId)
    }

    @Test
    fun choosingAnotherPhotoAfterAFailureUploadsIt() = runTest {
        val served = repo.groupResult
        repo.groupResult = RequestState.Error("boom", StatusCode.InternalServerError)
        val vm = open()
        fillStep1(vm)
        vm.onEvent(CreateGroupEvent.PickImage(photo))
        vm.onEvent(CreateGroupEvent.Next)
        vm.onEvent(CreateGroupEvent.Create)
        runCurrent()
        assertEquals(1, uploads.uploads.size)

        vm.onEvent(CreateGroupEvent.Back)
        vm.onEvent(CreateGroupEvent.PickImage(cover))
        assertNull(vm.state.value.imageUrl)
        repo.groupResult = served
        vm.onEvent(CreateGroupEvent.Next)
        vm.onEvent(CreateGroupEvent.Create)
        runCurrent()
        assertEquals(2, uploads.uploads.size)
        assertEquals(42L, vm.state.value.createdGroupId)
    }

    @Test
    fun aFailedUploadKeepsInputAndNeverCreates() = runTest {
        uploads.result = RequestState.Error(
            ServerMessage.wrap("The file is too large."),
            StatusCode.UnProcessableEntity,
            fieldErrors = mapOf("file" to listOf("The file is too large."))
        )
        val vm = open()
        fillStep1(vm)
        vm.onEvent(CreateGroupEvent.PickImage(photo))
        vm.onEvent(CreateGroupEvent.Next)
        vm.onEvent(CreateGroupEvent.Create)
        runCurrent()

        assertTrue(repo.createGroupRequests.isEmpty())
        assertEquals(ServerMessage.wrap("The file is too large."), vm.state.value.message)
        assertEquals(photo, vm.state.value.image)
        assertFalse(vm.state.value.isCreating)
    }

    @Test
    fun createSendsOnce() = runTest {
        repo.writeGate = CompletableDeferred()
        val vm = open()
        fillStep1(vm)
        vm.onEvent(CreateGroupEvent.Skip)
        vm.onEvent(CreateGroupEvent.Skip)
        vm.onEvent(CreateGroupEvent.Create)
        vm.onEvent(CreateGroupEvent.Create)
        runCurrent()
        assertTrue(vm.state.value.isCreating)
        vm.onEvent(CreateGroupEvent.Create)
        runCurrent()
        assertEquals(1, repo.createGroupRequests.size)

        repo.writeGate!!.complete(Unit)
        runCurrent()
        assertEquals(1, repo.createGroupRequests.size)
        assertEquals(42L, vm.state.value.createdGroupId)
    }

    @Test
    fun leavingTheScreenDoesNotCancelTheCreate() = runTest {
        repo.writeGate = CompletableDeferred()
        val vm = open()
        fillStep1(vm)
        vm.onEvent(CreateGroupEvent.Skip)
        vm.onEvent(CreateGroupEvent.Skip)
        vm.onEvent(CreateGroupEvent.Create)
        runCurrent()

        models.disposeAll()
        repo.writeGate!!.complete(Unit)
        runCurrent()
        assertEquals(42L, vm.state.value.createdGroupId)
    }

    @Test
    fun serverFieldErrorReturnsToStep1() = runTest {
        repo.groupResult = RequestState.Error(
            ServerMessage.wrap("The name may not be greater than 100 characters."),
            StatusCode.UnProcessableEntity,
            fieldErrors = mapOf("name" to listOf("The name may not be greater than 100 characters."))
        )
        val vm = open()
        fillStep1(vm)
        vm.onEvent(CreateGroupEvent.Skip)
        vm.onEvent(CreateGroupEvent.Skip)
        vm.onEvent(CreateGroupEvent.Create)
        runCurrent()

        assertEquals(1, vm.state.value.step)
        assertEquals("The name may not be greater than 100 characters.", vm.state.value.fieldErrors["name"])
        assertNull(vm.state.value.createdGroupId)
    }

    @Test
    fun backGoesToThePreviousStep() = runTest {
        val vm = open()
        fillStep1(vm)
        vm.onEvent(CreateGroupEvent.Next)
        assertEquals(3, vm.state.value.step)
        vm.onEvent(CreateGroupEvent.Back)
        assertEquals(2, vm.state.value.step)
        vm.onEvent(CreateGroupEvent.Back)
        assertEquals(1, vm.state.value.step)
        assertEquals("Cairo Sellers", vm.state.value.name)
    }
}
