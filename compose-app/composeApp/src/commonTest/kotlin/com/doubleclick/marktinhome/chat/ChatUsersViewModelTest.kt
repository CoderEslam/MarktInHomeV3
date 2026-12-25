package com.doubleclick.marktinhome.chat

import com.doubleclick.domain.ApiPagedResponse
import com.doubleclick.domain.PageMeta
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.chat.ChatUser
import com.doubleclick.domain.usecase.ChatUseCase
import com.doubleclick.marktinhome.TestScreenModels
import com.doubleclick.marktinhome.ui.user.screens.chat.users.ChatUsersEvent
import com.doubleclick.marktinhome.ui.user.screens.chat.users.ChatUsersViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class ChatUsersViewModelTest {

    private val repo = FakeChatRepo().apply {
        usersResult = { query, _ ->
            val users = listOf(ChatUser(id = 1, name = "Buyer"), ChatUser(id = 2, name = "Seller"))
                .filter { query.isNullOrBlank() || it.name.contains(query, ignoreCase = true) }
            RequestState.Success(ApiPagedResponse(data = users, meta = PageMeta(1, 20, users.size, 1)))
        }
    }
    private val models = TestScreenModels()

    @AfterTest
    fun tearDown() {
        models.disposeAll()
        Dispatchers.resetMain()
    }

    private fun TestScope.open(): ChatUsersViewModel {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val vm = models.create { ChatUsersViewModel(ChatUseCase(repo)) }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.collect {} }
        runCurrent()
        return vm
    }

    @Test
    fun listsEveryoneOnStart() = runTest {
        val vm = open()
        assertEquals(listOf<Pair<String?, Int>>("" to 1), repo.usersRequests)
        assertEquals(2, vm.state.value.items.size)
    }

    @Test
    fun typingSearchesOnceAfterThePause() = runTest {
        val vm = open()
        vm.onEvent(ChatUsersEvent.QueryChange("b"))
        advanceTimeBy(100)
        vm.onEvent(ChatUsersEvent.QueryChange("bu"))
        advanceTimeBy(100)
        vm.onEvent(ChatUsersEvent.QueryChange("buy"))
        advanceTimeBy(299)
        runCurrent()
        assertEquals(1, repo.usersRequests.size)
        assertEquals("buy", vm.state.value.query)

        advanceTimeBy(2)
        runCurrent()
        assertEquals(listOf<Pair<String?, Int>>("" to 1, "buy" to 1), repo.usersRequests)
        assertEquals(listOf(1L), vm.state.value.items.map { it.id })
    }
}
