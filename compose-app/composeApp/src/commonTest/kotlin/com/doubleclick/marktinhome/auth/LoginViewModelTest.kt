package com.doubleclick.marktinhome.auth

import androidx.compose.ui.text.input.TextFieldValue
import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.usecase.AuthUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.ui.auth.login.LoginEvent
import com.doubleclick.marktinhome.ui.auth.login.LoginViewModel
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
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    private val repo = FakeAuthRepo()
    private val settings = SettingsManager(MapSettings())
    private val models = TestScreenModels()

    @AfterTest
    fun tearDown() {
        models.disposeAll()
        Dispatchers.resetMain()
    }

    private fun open(): LoginViewModel {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        return models.create { LoginViewModel(AuthUseCase(repo), settings) }
    }

    private fun LoginViewModel.fill() {
        onEvent(LoginEvent.Email(TextFieldValue("a@test.local")))
        onEvent(LoginEvent.Password(TextFieldValue("secret123")))
    }

    @Test
    fun successSavesSession() = runTest {
        val vm = open()
        vm.fill()
        vm.onEvent(LoginEvent.Login)

        assertEquals("tok", settings.getToken())
        assertEquals("A", settings.getUser().name)
        assertTrue(vm.state.value.loggedIn)
    }

    @Test
    fun navigationHandledResetsLoggedInAndPasswordIsCleared() = runTest {
        val vm = open()
        vm.fill()
        vm.onEvent(LoginEvent.Login)
        assertTrue(vm.state.value.loggedIn)
        assertEquals("", vm.state.value.password.text)

        vm.onEvent(LoginEvent.NavigationHandled)
        assertFalse(vm.state.value.loggedIn)
        assertEquals("", vm.state.value.password.text)
    }

    @Test
    fun loginSendsTheDeviceName() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        val vm = models.create { LoginViewModel(AuthUseCase(repo), settings, "Android Pixel") }
        vm.fill()
        vm.onEvent(LoginEvent.Login)

        assertEquals("Android Pixel", repo.logins.single().deviceName)
    }

    @Test
    fun wrongPasswordShowsMessageAndShakes() = runTest {
        val body = """{"status":"error","data":null,"message":"Email or password is incorrect."}"""
        repo.loginResult = RequestState.Error(body, StatusCode.Unauthorized)
        val vm = open()
        vm.fill()
        vm.onEvent(LoginEvent.Login)

        assertEquals(body, vm.state.value.message)
        assertEquals(1, vm.state.value.failedAttempts)
        assertFalse(vm.state.value.loggedIn)
        assertEquals("", settings.getToken())
    }

    @Test
    fun serverTextStaysMarkedForTheScreen() = runTest {
        repo.loginResult = RequestState.Error(ServerMessage.wrap("Email or password is incorrect."), StatusCode.Unauthorized)
        val vm = open()
        vm.fill()
        vm.onEvent(LoginEvent.Login)
        vm.onEvent(LoginEvent.Login)

        assertEquals("Email or password is incorrect.", ServerMessage.unwrap(vm.state.value.message))
        assertEquals(2, vm.state.value.failedAttempts)
    }

    @Test
    fun emptyFieldsAreRejectedWithoutARequest() = runTest {
        val vm = open()
        vm.onEvent(LoginEvent.Login)

        assertEquals("email_empty", vm.state.value.message)
        assertEquals(emptyList(), repo.logins)
    }
}
