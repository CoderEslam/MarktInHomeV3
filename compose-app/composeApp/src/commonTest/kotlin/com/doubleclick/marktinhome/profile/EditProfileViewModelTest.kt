package com.doubleclick.marktinhome.profile

import androidx.compose.ui.text.input.TextFieldValue
import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.user.User
import com.doubleclick.domain.usecase.UserUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.ui.user.screens.profile.editProfile.EditProfileEvent
import com.doubleclick.marktinhome.ui.user.screens.profile.editProfile.EditProfileViewModel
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
class EditProfileViewModelTest {

    private val users = FakeUserRepo()
    private val settings = SettingsManager(MapSettings())
    private val models = TestScreenModels()

    @AfterTest
    fun tearDown() {
        models.disposeAll()
        Dispatchers.resetMain()
    }

    private fun TestScope.open(user: User = User(id = 7, name = "Ana", phone = "0100", address = "1 Main St", imageUrl = "/files/old.png")): EditProfileViewModel {
        settings.saveUser(user)
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        return models.create { EditProfileViewModel(UserUseCase(users), settings) }
    }

    @Test
    fun prefillsFromTheSavedUser() = runTest {
        val vm = open()
        assertEquals("Ana", vm.state.value.name.text)
        assertEquals("0100", vm.state.value.phone.text)
        assertEquals("1 Main St", vm.state.value.address.text)
    }

    @Test
    fun saveSendsAllFourFieldsAndKeepsTheImage() = runTest {
        val vm = open()
        vm.onEvent(EditProfileEvent.Name(TextFieldValue(" Bo ")))
        vm.onEvent(EditProfileEvent.Phone(TextFieldValue("")))

        vm.onEvent(EditProfileEvent.Save)
        runCurrent()

        val sent = users.updates.single()
        assertEquals("Bo", sent.name)
        assertNull(sent.phone)
        assertEquals("1 Main St", sent.address)
        assertEquals("/files/old.png", sent.imageUrl)
        assertTrue(vm.state.value.saved)
        assertEquals("Bo", settings.getUser().name)
    }

    @Test
    fun aBlankNameIsRejectedWithoutARequest() = runTest {
        val vm = open()
        vm.onEvent(EditProfileEvent.Name(TextFieldValue("  ")))

        vm.onEvent(EditProfileEvent.Save)
        runCurrent()

        assertTrue(users.updates.isEmpty())
        assertEquals("name_empty", vm.state.value.message)
    }

    @Test
    fun a422ShowsUnderTheField() = runTest {
        users.updateResult = RequestState.Error(
            ServerMessage.wrap("Name must be at most 100 characters."),
            StatusCode.UnProcessableEntity,
            fieldErrors = mapOf("name" to listOf("Name must be at most 100 characters.", "second"))
        )
        val vm = open()

        vm.onEvent(EditProfileEvent.Save)
        runCurrent()

        assertEquals("Name must be at most 100 characters.", vm.state.value.fieldErrors["name"])
        assertEquals("", vm.state.value.message)
        assertFalse(vm.state.value.saved)
        assertFalse(vm.state.value.isSaving)
        assertEquals("Ana", settings.getUser().name)
    }

    @Test
    fun anImageUrlErrorShowsAsAMessageBecauseNoFieldDisplaysIt() = runTest {
        users.updateResult = RequestState.Error(
            ServerMessage.wrap("Invalid image URL."),
            StatusCode.UnProcessableEntity,
            fieldErrors = mapOf("imageUrl" to listOf("Invalid image URL."))
        )
        val vm = open()

        vm.onEvent(EditProfileEvent.Save)
        runCurrent()

        assertEquals(ServerMessage.wrap("Invalid image URL."), vm.state.value.message)
    }

    @Test
    fun editingAFieldClearsItsError() = runTest {
        users.updateResult = RequestState.Error(
            "x", StatusCode.UnProcessableEntity,
            fieldErrors = mapOf("phone" to listOf("Too long."))
        )
        val vm = open()
        vm.onEvent(EditProfileEvent.Save)
        runCurrent()
        assertEquals("Too long.", vm.state.value.fieldErrors["phone"])

        vm.onEvent(EditProfileEvent.Phone(TextFieldValue("01")))

        assertFalse("phone" in vm.state.value.fieldErrors)
    }

    @Test
    fun aSecondSaveTapWhileSavingIsIgnored() = runTest {
        val vm = open()
        users.gate = CompletableDeferred()

        vm.onEvent(EditProfileEvent.Save)
        vm.onEvent(EditProfileEvent.Save)
        runCurrent()
        assertEquals(1, users.updates.size)
        assertTrue(vm.state.value.isSaving)

        users.gate!!.complete(Unit)
        runCurrent()

        assertEquals(1, users.updates.size)
        assertFalse(vm.state.value.isSaving)
        assertTrue(vm.state.value.saved)
    }

    @Test
    fun aTransportFailureShowsTheGenericMessageAndAllowsATryAgain() = runTest {
        users.updateResult = RequestState.Error("boom", StatusCode.Unknown)
        val vm = open()
        vm.onEvent(EditProfileEvent.Save)
        runCurrent()
        assertEquals("server_error_or_internet_connection_problem", vm.state.value.message)

        users.updateResult = null
        vm.onEvent(EditProfileEvent.Save)
        runCurrent()

        assertEquals(2, users.updates.size)
        assertTrue(vm.state.value.saved)
    }
}
