package com.doubleclick.marktinhome.auth

import androidx.compose.ui.text.input.TextFieldValue
import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.usecase.AuthUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.ui.auth.register.RegisterEvent
import com.doubleclick.marktinhome.ui.auth.register.RegisterViewModel
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class RegisterViewModelTest {

    private val repo = FakeAuthRepo()
    private val settings = SettingsManager(MapSettings())
    private val models = TestScreenModels()

    @AfterTest
    fun tearDown() {
        models.disposeAll()
        Dispatchers.resetMain()
    }

    private fun open(): RegisterViewModel {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        return models.create { RegisterViewModel(AuthUseCase(repo), settings) }
    }

    private fun RegisterViewModel.fill(phone: String = "") {
        onEvent(RegisterEvent.Name(TextFieldValue("Ana")))
        onEvent(RegisterEvent.Email(TextFieldValue("ana@test.local")))
        onEvent(RegisterEvent.Phone(TextFieldValue(phone)))
        onEvent(RegisterEvent.Password(TextFieldValue("secret123")))
        onEvent(RegisterEvent.ConfirmPassword(TextFieldValue("secret123")))
    }

    @Test
    fun registerShowsEmailTakenUnderField() = runTest {
        repo.registerResult = RequestState.Error(
            ServerMessage.wrap("This email is already registered."),
            StatusCode.UnProcessableEntity,
            fieldErrors = mapOf("email" to listOf("This email is already registered.", "second"))
        )
        val vm = open()
        vm.fill()
        vm.onEvent(RegisterEvent.Register)

        assertEquals("This email is already registered.", vm.state.value.fieldErrors["email"])
        assertFalse(vm.state.value.loggedIn)
    }

    @Test
    fun successSavesSessionAndSendsNullPhoneWhenBlank() = runTest {
        val vm = open()
        vm.fill()
        vm.onEvent(RegisterEvent.Register)

        assertEquals("tok", settings.getToken())
        assertTrue(vm.state.value.loggedIn)
        assertNull(repo.registers.single().phone)
    }

    @Test
    fun navigationHandledResetsLoggedInAndPasswordsAreCleared() = runTest {
        val vm = open()
        vm.fill()
        vm.onEvent(RegisterEvent.Register)
        assertTrue(vm.state.value.loggedIn)
        assertEquals("", vm.state.value.password.text)
        assertEquals("", vm.state.value.confirmPassword.text)

        vm.onEvent(RegisterEvent.NavigationHandled)
        assertFalse(vm.state.value.loggedIn)
    }

    @Test
    fun mismatchedPasswordsAreRejectedWithoutARequest() = runTest {
        val vm = open()
        vm.fill()
        vm.onEvent(RegisterEvent.ConfirmPassword(TextFieldValue("different1")))
        vm.onEvent(RegisterEvent.Register)

        assertEquals("password_not_match", vm.state.value.message)
        assertEquals(emptyList(), repo.registers)
    }
}
