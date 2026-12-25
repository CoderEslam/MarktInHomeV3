package com.doubleclick.marktinhome.stories

import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.user.User
import com.doubleclick.domain.usecase.StoryUseCase
import com.doubleclick.domain.usecase.UploadUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.core.image.PickedImage
import com.doubleclick.marktinhome.profile.FakeUploadRepo
import com.doubleclick.marktinhome.stories.FakeStoryRepo.Companion.A
import com.doubleclick.marktinhome.stories.FakeStoryRepo.Companion.B
import com.doubleclick.marktinhome.stories.FakeStoryRepo.Companion.ME
import com.doubleclick.marktinhome.ui.user.screens.chat.stories.StoriesRowEvent
import com.doubleclick.marktinhome.ui.user.screens.chat.stories.StoriesRowViewModel
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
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
class StoriesRowViewModelTest {

    private val stories = FakeStoryRepo()
    private val uploads = FakeUploadRepo()
    private val settings = SettingsManager(MapSettings())
    private val models = TestScreenModels()
    private val picked = PickedImage(ByteArray(10), "a.jpg", "image/jpeg")

    @AfterTest
    fun tearDown() {
        models.disposeAll()
        Dispatchers.resetMain()
    }

    private fun TestScope.open(): StoriesRowViewModel {
        settings.saveSession("tok", User(id = ME, name = "Me", imageUrl = "/files/me.png"))
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val vm = models.create { StoriesRowViewModel(StoryUseCase(stories), UploadUseCase(uploads), settings) }
        vm.onEvent(StoriesRowEvent.Load)
        runCurrent()
        return vm
    }

    @Test
    fun loadsMineFirstAndTheOthersAfter() = runTest {
        stories.users = FakeStoryRepo.sample()
        val vm = open()

        assertEquals(ME, vm.state.value.me.id)
        assertEquals("/files/me.png", vm.state.value.me.imageUrl)
        assertEquals(listOf(11L, 12L), vm.state.value.myStories.map { it.id })
        assertEquals(listOf(A, B), vm.state.value.others.map { it.user.id })
        assertFalse(vm.state.value.isLoading)
    }

    @Test
    fun withoutAStoryMineIsEmpty() = runTest {
        stories.users = FakeStoryRepo.sample().drop(1)
        val vm = open()

        assertTrue(vm.state.value.myStories.isEmpty())
        assertEquals(listOf(A, B), vm.state.value.others.map { it.user.id })
    }

    @Test
    fun addStoryUploadsThenCreates() = runTest {
        val vm = open()
        assertEquals(1, stories.gets)

        vm.onEvent(StoriesRowEvent.AddStory(picked))
        runCurrent()

        assertEquals(listOf(Triple(10, "a.jpg", "image/jpeg")), uploads.uploads)
        assertEquals(listOf("/files/2026/12/a.png"), stories.creates)
        // Then the row loads again and shows the new story.
        assertEquals(2, stories.gets)
        assertEquals(listOf("/files/2026/12/a.png"), vm.state.value.myStories.map { it.imageUrl })
        assertFalse(vm.state.value.isUploading)
        assertEquals("", vm.state.value.message)
    }

    @Test
    fun aPendingUploadShowsTheProgressRing() = runTest {
        val vm = open()
        uploads.gate = CompletableDeferred()

        vm.onEvent(StoriesRowEvent.AddStory(picked))
        runCurrent()
        assertTrue(vm.state.value.isUploading)

        uploads.gate!!.complete(Unit)
        runCurrent()
        assertFalse(vm.state.value.isUploading)
    }

    @Test
    fun aSecondAddWhileUploadingIsIgnored() = runTest {
        val vm = open()
        uploads.gate = CompletableDeferred()

        vm.onEvent(StoriesRowEvent.AddStory(picked))
        vm.onEvent(StoriesRowEvent.AddStory(picked))
        runCurrent()
        uploads.gate!!.complete(Unit)
        runCurrent()

        assertEquals(1, uploads.uploads.size)
        assertEquals(1, stories.creates.size)
    }

    @Test
    fun aFailedUploadShowsAMessageAndNeverCreates() = runTest {
        uploads.result = RequestState.Error(
            ServerMessage.wrap("This file type isn't allowed."),
            StatusCode.UnProcessableEntity,
            fieldErrors = mapOf("file" to listOf("This file type isn't allowed."))
        )
        val vm = open()

        vm.onEvent(StoriesRowEvent.AddStory(picked))
        runCurrent()

        assertTrue(stories.creates.isEmpty())
        assertEquals(ServerMessage.wrap("This file type isn't allowed."), vm.state.value.message)
        assertFalse(vm.state.value.isUploading)
    }

    @Test
    fun aFailedCreateShowsAMessageAndClearsTheRing() = runTest {
        stories.createResult = RequestState.Error("boom", StatusCode.Unknown)
        val vm = open()

        vm.onEvent(StoriesRowEvent.AddStory(picked))
        runCurrent()

        assertEquals("server_error_or_internet_connection_problem", vm.state.value.message)
        assertFalse(vm.state.value.isUploading)
        assertEquals(1, stories.gets)

        vm.onEvent(StoriesRowEvent.Message(""))
        assertEquals("", vm.state.value.message)
    }

    @Test
    fun aFailedLoadKeepsTheRowQuiet() = runTest {
        stories.getResult = RequestState.Error("boom", StatusCode.Unknown)
        val vm = open()

        assertFalse(vm.state.value.isLoading)
        assertTrue(vm.state.value.others.isEmpty())
        assertNull(vm.state.value.myStories.firstOrNull())
        assertEquals("", vm.state.value.message)
    }
}
