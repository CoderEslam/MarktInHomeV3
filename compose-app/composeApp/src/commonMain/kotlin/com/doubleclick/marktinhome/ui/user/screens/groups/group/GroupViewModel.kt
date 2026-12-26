package com.doubleclick.marktinhome.ui.user.screens.groups.group

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.usecase.GroupUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.GENERIC_ERROR_KEY
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.ui.user.screens.groups.GroupUpdates
import kotlinx.coroutines.launch

/** One group's page for [groupId] (a numeric id or an old Firebase key, as the backend accepts both). */
class GroupViewModel(
    private val groupUseCase: GroupUseCase,
    private val groupId: String
) : BaseViewModel<GroupState, GroupEvent>(GroupState()) {

    private var loading = false

    override val state = stateOnStart {
        if (currentState.group == null && currentState.error.isEmpty() && !currentState.gone) load()
    }

    init {
        screenModelScope.launch {
            GroupUpdates.changes.collect { change ->
                if (change is GroupUpdates.Change.Edited && change.group.id == currentState.group?.id) {
                    onEvent(GroupEvent.GroupEdited(change.group))
                }
            }
        }
    }

    override fun onEvent(event: GroupEvent) {
        when (event) {
            GroupEvent.Retry, GroupEvent.Refresh -> load()
            is GroupEvent.GroupEdited -> updateState { it.copy(group = event.group) }
            GroupEvent.ClearMessage -> updateState { it.copy(message = "") }
        }
    }

    /** With the group on screen a failure is a message; with none it is the error (or gone) view. */
    private fun load() {
        if (loading) return
        loading = true
        screenModelScope.launch {
            try {
                groupUseCase.getGroup(groupId) { response ->
                    when (response) {
                        is RequestState.Loading -> updateState { it.copy(isLoading = true, error = "") }
                        is RequestState.Success -> updateState {
                            val group = response.data.data
                            if (group == null) {
                                it.copy(isLoading = false, error = if (it.group == null) GENERIC_ERROR_KEY else "")
                            } else {
                                it.copy(group = group, isLoading = false, error = "", gone = false)
                            }
                        }
                        is RequestState.Error -> updateState {
                            val failure = response.message.screenErrorKey()
                            when {
                                response.code == StatusCode.NotFound -> it.copy(isLoading = false, gone = true, error = "")
                                it.group != null -> it.copy(isLoading = false, message = failure)
                                else -> it.copy(isLoading = false, error = failure)
                            }
                        }
                        RequestState.Idle -> Unit
                    }
                }
            } finally {
                loading = false
            }
        }
    }
}
