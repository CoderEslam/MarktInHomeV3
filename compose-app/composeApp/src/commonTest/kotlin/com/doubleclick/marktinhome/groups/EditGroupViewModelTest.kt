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
import com.doubleclick.marktinhome.ui.user.screens.groups.group.edit.EditGroupEvent
import com.doubleclick.marktinhome.ui.user.screens.groups.group.edit.EditGroupViewModel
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
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class EditGroupViewModelTest {

    private val group = Group(
        id = 5, name = "Cairo Sellers", details = "Buy and sell.",
        imageUrl = "/files/2026/12/photo.jpg", coverUrl = "/files/2026/12/cover.jpg", isOwner = true
    )
    private val repo = FakeGroupRepo().apply { groupResult = RequestState.Success(ApiBaseResponse(data = group)) }
    private val uploads = FakeUploadRepo()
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
    private fun TestScope.open(): EditGroupViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val vm = models.create { EditGroupViewModel(GroupUseCase(repo), UploadUseCase(uploads), 5L) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        runCurrent()
        return vm
    }

    @Test
    fun prefillsFromTheGroup() = runTest {
        val vm = open()
        assertEquals(listOf("5"), repo.groupRequests)
        with(vm.state.value) {
            assertEquals("Cairo Sellers", name)
            assertEquals("Buy and sell.", details)
            assertEquals("/files/2026/12/photo.jpg", imageUrl)
            assertEquals("/files/2026/12/cover.jpg", coverUrl)
            assertFalse(isLoading)
        }
    }

    @Test
    fun saveSendsUnchangedUrlsBack() = runTest {
        val vm = open()
        // Collected as they come (not awaited): a lost event fails the assertion at once.
        val edited = mutableListOf<GroupUpdates.Change>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { GroupUpdates.changes.collect { edited += it } }
        repo.groupResult = RequestState.Success(ApiBaseResponse(data = group.copy(name = "Cairo Traders")))
        vm.onEvent(EditGroupEvent.NameChanged("Cairo Traders"))
        vm.onEvent(EditGroupEvent.Save)
        runCurrent()

        assertEquals(
            listOf(5L to GroupRequest("Cairo Traders", "Buy and sell.", "/files/2026/12/photo.jpg", "/files/2026/12/cover.jpg")),
            repo.updateGroupRequests
        )
        assertTrue(uploads.uploads.isEmpty())
        assertTrue(vm.state.value.saved)
        // The group page follows the saved group.
        assertEquals(listOf<GroupUpdates.Change>(GroupUpdates.Change.Edited(group.copy(name = "Cairo Traders"))), edited)
    }

    @Test
    fun removingAndReplacingImages() = runTest {
        val vm = open()
        vm.onEvent(EditGroupEvent.RemoveImage)
        vm.onEvent(EditGroupEvent.PickCover(PickedImage(ByteArray(20), "cover.jpg", "image/jpeg")))
        vm.onEvent(EditGroupEvent.Save)
        runCurrent()

        assertEquals(1, uploads.uploads.size)
        val sent = repo.updateGroupRequests.single().second
        assertEquals(null, sent.imageUrl)
        assertEquals("/files/2026/12/a.png", sent.coverUrl)
    }

    @Test
    fun aFailedSaveKeepsTheUploadedUrlAndDoesNotUploadAgain() = runTest {
        val vm = open()
        val served = repo.groupResult
        repo.groupResult = RequestState.Error("boom", StatusCode.InternalServerError)
        vm.onEvent(EditGroupEvent.PickImage(PickedImage(ByteArray(10), "photo.jpg", "image/jpeg")))
        vm.onEvent(EditGroupEvent.Save)
        runCurrent()
        assertEquals(null, vm.state.value.newImage)
        assertEquals("/files/2026/12/a.png", vm.state.value.imageUrl)
        assertFalse(vm.state.value.saved)

        repo.groupResult = served
        vm.onEvent(EditGroupEvent.Save)
        runCurrent()
        assertEquals(1, uploads.uploads.size)
        assertEquals("/files/2026/12/a.png", repo.updateGroupRequests.last().second.imageUrl)
        assertTrue(vm.state.value.saved)
    }

    @Test
    fun forbiddenSaveShowsServerMessage() = runTest {
        val vm = open()
        repo.groupResult = RequestState.Error(ServerMessage.wrap("Only the group's owner can change it."), StatusCode.Forbidden)
        vm.onEvent(EditGroupEvent.Save)
        runCurrent()

        assertEquals(ServerMessage.wrap("Only the group's owner can change it."), vm.state.value.message)
        assertFalse(vm.state.value.saved)
        assertFalse(vm.state.value.isSaving)
    }

    @Test
    fun fieldErrorsShowUnderTheFields() = runTest {
        val vm = open()
        repo.groupResult = RequestState.Error(
            ServerMessage.wrap("The details field is required."),
            StatusCode.UnProcessableEntity,
            fieldErrors = mapOf("details" to listOf("The details field is required."))
        )
        vm.onEvent(EditGroupEvent.Save)
        runCurrent()
        assertEquals("The details field is required.", vm.state.value.fieldErrors["details"])
        assertEquals("", vm.state.value.message)

        // Blank fields are refused before anything is sent.
        vm.onEvent(EditGroupEvent.NameChanged(" "))
        vm.onEvent(EditGroupEvent.Save)
        runCurrent()
        assertTrue(vm.state.value.fieldErrors.containsKey("name"))
        assertEquals(1, repo.updateGroupRequests.size)
    }

    @Test
    fun saveSendsOnce() = runTest {
        val vm = open()
        repo.writeGate = CompletableDeferred()
        vm.onEvent(EditGroupEvent.Save)
        vm.onEvent(EditGroupEvent.Save)
        runCurrent()
        assertEquals(1, repo.updateGroupRequests.size)
        repo.writeGate!!.complete(Unit)
        runCurrent()
        assertTrue(vm.state.value.saved)
    }
}
