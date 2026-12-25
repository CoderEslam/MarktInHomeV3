package com.doubleclick.marktinhome.auth

import androidx.compose.ui.text.input.TextFieldValue
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.ServerMessage
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.usecase.AuthUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.ui.auth.forgot.ForgotPasswordEvent
import com.doubleclick.marktinhome.ui.auth.forgot.ForgotPasswordViewModel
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
class ResetPasswordViewModelTest {

    private val repo = FakeAuthRepo()
    private val models = TestScreenModels()

    @AfterTest
    fun tearDown() {
        models.disposeAll()
        Dispatchers.resetMain()
    }

    private fun open(): ForgotPasswordViewModel {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        return models.create { ForgotPasswordViewModel(AuthUseCase(repo)) }
    }

    private fun ForgotPasswordViewModel.fillReset() {
        onEvent(ForgotPasswordEvent.Email(TextFieldValue("ana@test.local")))
        onEvent(ForgotPasswordEvent.Code(TextFieldValue("123456")))
        onEvent(ForgotPasswordEvent.Password(TextFieldValue("newsecret1")))
        onEvent(ForgotPasswordEvent.ConfirmPassword(TextFieldValue("newsecret1")))
    }

    @Test
    fun sendingTheEmailOpensTheCodeStep() = runTest {
        val vm = open()
        vm.onEvent(ForgotPasswordEvent.Email(TextFieldValue("ana@test.local")))
        vm.onEvent(ForgotPasswordEvent.SendEmail)

        assertTrue(vm.state.value.codeSent)
    }

    @Test
    fun invalidCodeShowsUnderCodeField() = runTest {
        repo.resetResult = RequestState.Error(
            ServerMessage.wrap("The code is invalid or has expired."),
            StatusCode.UnProcessableEntity,
            fieldErrors = mapOf("code" to listOf("The code is invalid or has expired."))
        )
        val vm = open()
        vm.fillReset()
        vm.onEvent(ForgotPasswordEvent.ResetPassword)

        assertEquals("The code is invalid or has expired.", vm.state.value.fieldErrors["code"])
        assertFalse(vm.state.value.done)
    }

    @Test
    fun successReturnsToLogin() = runTest {
        val vm = open()
        vm.fillReset()
        vm.onEvent(ForgotPasswordEvent.ResetPassword)

        assertTrue(vm.state.value.done)
        assertEquals("123456", repo.resets.single().code)
    }
}
