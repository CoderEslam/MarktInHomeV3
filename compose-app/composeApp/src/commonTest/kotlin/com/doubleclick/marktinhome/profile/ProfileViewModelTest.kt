package com.doubleclick.marktinhome.profile

import com.doubleclick.data.Constants
import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.user.User
import com.doubleclick.domain.usecase.AuthUseCase
import com.doubleclick.domain.usecase.UploadUseCase
import com.doubleclick.domain.usecase.UserUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.auth.FakeAuthRepo
import com.doubleclick.marktinhome.core.image.PickedImage
import com.doubleclick.marktinhome.ui.user.screens.profile.ProfileEvent
import com.doubleclick.marktinhome.ui.user.screens.profile.ProfileViewModel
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
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {

    private val users = FakeUserRepo()
    private val uploads = FakeUploadRepo()
    private val auth = FakeAuthRepo()
    private val settings = SettingsManager(MapSettings())
    private val models = TestScreenModels()
    private val saved = User(id = 7, name = "Ana", email = "a@b.c", phone = "0100", address = "1 Main St", imageUrl = "/files/old.png")
    private val picked = PickedImage(ByteArray(10), "a.jpg", "image/jpeg")

    @AfterTest
    fun tearDown() {
        models.disposeAll()
        Dispatchers.resetMain()
    }

    /** A non-immediate main dispatcher, like Voyager's `screenModelScope` on a device. */
    private fun TestScope.open(): ProfileViewModel {
        settings.saveSession("tok", saved)
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        return models.create { ProfileViewModel(UserUseCase(users), UploadUseCase(uploads), AuthUseCase(auth), settings) }
    }

    @Test
    fun showsTheSavedUser() = runTest {
        val vm = open()
        assertEquals(saved, vm.state.value.user)
    }

    @Test
    fun avatarUploadThenUpdatesMe() = runTest {
        val vm = open()

        vm.onEvent(ProfileEvent.AvatarPicked(picked))
        runCurrent()

        assertEquals(listOf(Triple(10, "a.jpg", "image/jpeg")), uploads.uploads)
        // PUT replaces the whole profile: the current name, phone and address travel with the new image.
        val sent = users.updates.single()
        assertEquals("Ana", sent.name)
        assertEquals("0100", sent.phone)
        assertEquals("1 Main St", sent.address)
        assertEquals("/files/2026/12/a.png", sent.imageUrl)
        assertEquals("/files/2026/12/a.png", vm.state.value.user.imageUrl)
        assertEquals("/files/2026/12/a.png", settings.getUser().imageUrl)
        assertFalse(vm.state.value.isUploadingAvatar)
        assertEquals("", vm.state.value.message)
    }

    @Test
    fun aFailedUploadNeverCallsUpdateMeAndKeepsTheOldAvatar() = runTest {
        uploads.result = RequestState.Error(
            ServerMessage.wrap("This file type isn't allowed."),
            StatusCode.UnProcessableEntity,
            fieldErrors = mapOf("file" to listOf("This file type isn't allowed."))
        )
        val vm = open()

        vm.onEvent(ProfileEvent.AvatarPicked(picked))
        runCurrent()

        assertTrue(users.updates.isEmpty())
        assertEquals("/files/old.png", vm.state.value.user.imageUrl)
        assertEquals("/files/old.png", settings.getUser().imageUrl)
        assertEquals(ServerMessage.wrap("This file type isn't allowed."), vm.state.value.message)
        assertFalse(vm.state.value.isUploadingAvatar)
    }

    @Test
    fun aFailedUpdateAfterTheUploadKeepsTheOldAvatar() = runTest {
        users.updateResult = RequestState.Error("boom", StatusCode.Unknown)
        val vm = open()

        vm.onEvent(ProfileEvent.AvatarPicked(picked))
        runCurrent()

        assertEquals("/files/old.png", settings.getUser().imageUrl)
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.message)
        assertFalse(vm.state.value.isUploadingAvatar)
    }

    @Test
    fun aSecondPickWhileUploadingIsIgnored() = runTest {
        val vm = open()
        uploads.gate = CompletableDeferred()

        // Both picks arrive before the dispatcher runs the first launch: only the flag set
        // before `launch` can stop the second one.
        vm.onEvent(ProfileEvent.AvatarPicked(picked))
        vm.onEvent(ProfileEvent.AvatarPicked(picked))
        runCurrent()
        assertEquals(1, uploads.uploads.size)
        assertTrue(vm.state.value.isUploadingAvatar)

        uploads.gate!!.complete(Unit)
        runCurrent()

        assertEquals(1, uploads.uploads.size)
        assertEquals(1, users.updates.size)
        assertFalse(vm.state.value.isUploadingAvatar)
    }

    @Test
    fun logoutClearsSessionEvenIfServerFails() = runTest {
        auth.logoutResult = RequestState.Error("boom", StatusCode.Unknown)
        val vm = open()

        vm.onEvent(ProfileEvent.ConfirmLogout)
        runCurrent()

        assertEquals(1, auth.logoutCalls)
        assertEquals("", settings.getString(Constants.TOKEN_KEY))
        assertEquals(User(), settings.getUser())
        assertTrue(vm.state.value.loggedOut)
    }

    @Test
    fun logoutClearsTheSessionWhenTheServerAnswersOk() = runTest {
        val vm = open()

        vm.onEvent(ProfileEvent.ConfirmLogout)
        runCurrent()

        assertEquals("", settings.getToken())
        assertTrue(vm.state.value.loggedOut)
    }

    @Test
    fun logoutAsksFirstAndSendsNothingUntilConfirmed() = runTest {
        val vm = open()

        vm.onEvent(ProfileEvent.AskLogout)
        runCurrent()
        assertTrue(vm.state.value.confirmLogout)
        assertEquals(0, auth.logoutCalls)
        assertEquals("tok", settings.getToken())

        vm.onEvent(ProfileEvent.DismissLogout)
        assertFalse(vm.state.value.confirmLogout)
        assertEquals(0, auth.logoutCalls)
    }

    @Test
    fun twoLogoutTapsSendOneRequest() = runTest {
        val vm = open()
        auth.logoutGate = CompletableDeferred()

        vm.onEvent(ProfileEvent.ConfirmLogout)
        vm.onEvent(ProfileEvent.ConfirmLogout)
        runCurrent()
        assertEquals(1, auth.logoutCalls)
        assertTrue(vm.state.value.isLoggingOut)

        auth.logoutGate!!.complete(Unit)
        runCurrent()

        assertEquals(1, auth.logoutCalls)
        assertTrue(vm.state.value.loggedOut)
    }
}
