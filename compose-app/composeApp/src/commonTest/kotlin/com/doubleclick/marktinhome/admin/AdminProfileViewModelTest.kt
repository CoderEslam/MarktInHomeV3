package com.doubleclick.marktinhome.admin

import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.model.user.User
import com.doubleclick.domain.model.user.isAdmin
import com.doubleclick.domain.usecase.UploadUseCase
import com.doubleclick.domain.usecase.UserUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.profile.FakeUploadRepo
import com.doubleclick.marktinhome.profile.FakeUserRepo
import com.doubleclick.marktinhome.ui.user.screens.profile.ProfileViewModel
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The Profile screen shows its Admin rows from `state.user.isAdmin`. */
@OptIn(ExperimentalCoroutinesApi::class)
class AdminProfileViewModelTest {

    private val settings = SettingsManager(MapSettings())
    private val models = TestScreenModels()

    @AfterTest
    fun tearDown() {
        models.disposeAll()
        Dispatchers.resetMain()
    }

    private fun TestScope.open(role: String): ProfileViewModel {
        settings.saveSession("tok", User(id = 7, name = "Ana", email = "a@b.c", role = role))
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        return models.create { ProfileViewModel(UserUseCase(FakeUserRepo()), UploadUseCase(FakeUploadRepo()), settings) }
    }

    @Test
    fun adminRowsOnlyForAdmins() = runTest {
        assertTrue(open("ADMIN").state.value.user.isAdmin)
        models.disposeAll()
        assertFalse(open("USER").state.value.user.isAdmin)
    }

    @Test
    fun theRowsFollowARoleChange() = runTest {
        val vm = open("ADMIN")
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        runCurrent()
        settings.saveUser(settings.getUser().copy(role = "USER"))
        runCurrent()
        assertFalse(vm.state.value.user.isAdmin)
    }
}
