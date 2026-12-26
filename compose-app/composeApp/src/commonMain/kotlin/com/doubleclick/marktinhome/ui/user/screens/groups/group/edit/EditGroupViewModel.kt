package com.doubleclick.marktinhome.ui.user.screens.groups.group.edit

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.group.Group
import com.doubleclick.domain.model.group.GroupRequest
import com.doubleclick.domain.usecase.GroupUseCase
import com.doubleclick.domain.usecase.UploadUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.GENERIC_ERROR_KEY
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.core.extension.toErrorDisplay
import com.doubleclick.marktinhome.ui.user.screens.groups.GROUP_FORM_FIELDS
import com.doubleclick.marktinhome.ui.user.screens.groups.GroupUpdates
import com.doubleclick.marktinhome.ui.user.screens.groups.PendingImage
import com.doubleclick.marktinhome.ui.user.screens.groups.groupFormErrors
import com.doubleclick.marktinhome.ui.user.screens.groups.uploadOnce
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Edits group [groupId] (only its owner can). `PUT groups/{id}` replaces the whole group, so every
 * field is sent each time: an unchanged photo or cover goes back as it is, a removed one as null.
 */
class EditGroupViewModel(
    private val groupUseCase: GroupUseCase,
    private val uploadUseCase: UploadUseCase,
    private val groupId: Long
) : BaseViewModel<EditGroupState, EditGroupEvent>(EditGroupState()) {

    private var loading = false
    private var loaded = false

    // Set before `launch`, see CreateGroupViewModel.
    private var saving = false
    private var image: PendingImage? = null
    private var cover: PendingImage? = null

    override val state = stateOnStart { if (!loaded) load() }

    override fun onEvent(event: EditGroupEvent) {
        when (event) {
            is EditGroupEvent.NameChanged -> updateState { it.copy(name = event.text, fieldErrors = it.fieldErrors - "name") }
            is EditGroupEvent.DetailsChanged -> updateState { it.copy(details = event.text, fieldErrors = it.fieldErrors - "details") }
            is EditGroupEvent.PickImage -> if (!saving) {
                image = PendingImage(event.image)
                updateState { it.copy(newImage = event.image) }
            }
            is EditGroupEvent.PickCover -> if (!saving) {
                cover = PendingImage(event.image)
                updateState { it.copy(newCover = event.image) }
            }
            EditGroupEvent.RemoveImage -> if (!saving) {
                image = null
                updateState { it.copy(newImage = null, imageUrl = null) }
            }
            EditGroupEvent.RemoveCover -> if (!saving) {
                cover = null
                updateState { it.copy(newCover = null, coverUrl = null) }
            }
            EditGroupEvent.Save -> save()
            EditGroupEvent.Retry -> load()
            is EditGroupEvent.Message -> updateState { it.copy(message = event.message) }
        }
    }

    private fun load() {
        if (loading) return
        loading = true
        screenModelScope.launch {
            try {
                groupUseCase.getGroup(groupId.toString()) { response ->
                    when (response) {
                        is RequestState.Loading -> updateState { it.copy(isLoading = true, error = "") }
                        is RequestState.Success -> {
                            val group = response.data.data
                            if (group == null) {
                                updateState { it.copy(isLoading = false, error = GENERIC_ERROR_KEY) }
                            } else {
                                loaded = true
                                updateState { prefilled(it, group) }
                            }
                        }
                        is RequestState.Error -> updateState { it.copy(isLoading = false, error = response.message.screenErrorKey()) }
                        RequestState.Idle -> Unit
                    }
                }
            } finally {
                loading = false
            }
        }
    }

    private fun save() {
        if (saving || !loaded || currentState.saved) return
        val form = currentState
        val errors = groupFormErrors(form.name, form.details)
        if (errors.isNotEmpty()) {
            updateState { it.copy(fieldErrors = errors) }
            return
        }
        saving = true
        val image = image
        val cover = cover
        updateState { it.copy(isSaving = true, message = "", fieldErrors = emptyMap()) }
        screenModelScope.launch {
            // Leaving the screen does not cancel a save the user asked for.
            withContext(NonCancellable) {
                try {
                    val showError: (String) -> Unit = { message -> updateState { it.copy(message = message) } }
                    val imageUrl = if (image != null) uploadUseCase.uploadOnce(image, showError) ?: return@withContext else form.imageUrl
                    val coverUrl = if (cover != null) uploadUseCase.uploadOnce(cover, showError) ?: return@withContext else form.coverUrl
                    val request = GroupRequest(
                        name = form.name.trim(),
                        details = form.details.trim(),
                        imageUrl = imageUrl,
                        coverUrl = coverUrl
                    )
                    groupUseCase.updateGroup(groupId, request) { response ->
                        when (response) {
                            is RequestState.Success -> {
                                response.data.data?.let { GroupUpdates.edited(it) }
                                updateState { it.copy(saved = true) }
                            }
                            // A 403 ("Only the group's owner can change it.") has no field: its text is the message.
                            is RequestState.Error -> updateState {
                                val display = response.toErrorDisplay(GROUP_FORM_FIELDS)
                                it.copy(
                                    message = display.message.takeIf { m -> m.isNotEmpty() }?.screenErrorKey().orEmpty(),
                                    fieldErrors = display.fieldErrors
                                )
                            }
                            else -> Unit
                        }
                    }
                } finally {
                    saving = false
                    updateState { it.copy(isSaving = false) }
                }
            }
        }
    }

    private companion object {
        fun prefilled(state: EditGroupState, group: Group) = state.copy(
            isLoading = false,
            error = "",
            name = group.name,
            details = group.details.orEmpty(),
            imageUrl = group.imageUrl,
            coverUrl = group.coverUrl
        )
    }
}
