package com.doubleclick.marktinhome.ui.user.screens.groups.create

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.RequestState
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
 * Creates a group in three steps (name and details, the group photo, the cover photo). Nothing is
 * sent before "Create": then the chosen photos are uploaded and the group is created with their URLs.
 * A failure keeps everything entered, and "Create" again only uploads what was not uploaded yet.
 */
class CreateGroupViewModel(
    private val groupUseCase: GroupUseCase,
    private val uploadUseCase: UploadUseCase
) : BaseViewModel<CreateGroupState, CreateGroupEvent>(CreateGroupState()) {

    // Set before `launch`: a second tap right behind the first one must see it (Voyager's
    // screenModelScope is not immediate), and it keeps one request per action.
    private var creating = false
    private var image: PendingImage? = null
    private var cover: PendingImage? = null

    override fun onEvent(event: CreateGroupEvent) {
        when (event) {
            is CreateGroupEvent.NameChanged -> updateState { it.copy(name = event.text, fieldErrors = it.fieldErrors - "name") }
            is CreateGroupEvent.DetailsChanged -> updateState { it.copy(details = event.text, fieldErrors = it.fieldErrors - "details") }
            CreateGroupEvent.Next -> next()
            CreateGroupEvent.Back -> if (!creating) updateState { it.copy(step = (it.step - 1).coerceAtLeast(1)) }
            is CreateGroupEvent.PickImage -> if (!creating) {
                image = PendingImage(event.image)
                updateState { it.copy(image = event.image) }
            }
            is CreateGroupEvent.PickCover -> if (!creating) {
                cover = PendingImage(event.image)
                updateState { it.copy(cover = event.image) }
            }
            CreateGroupEvent.Skip -> skip()
            CreateGroupEvent.Create -> create()
            is CreateGroupEvent.Message -> updateState { it.copy(message = event.message) }
        }
    }

    private fun next() {
        if (creating) return
        when (currentState.step) {
            1 -> {
                val errors = groupFormErrors(currentState.name, currentState.details)
                updateState { if (errors.isEmpty()) it.copy(step = 2, fieldErrors = emptyMap()) else it.copy(fieldErrors = errors) }
            }
            2 -> updateState { it.copy(step = 3) }
            else -> Unit
        }
    }

    /** Goes on without this step's photo (one chosen on it is dropped). */
    private fun skip() {
        if (creating) return
        when (currentState.step) {
            2 -> {
                image = null
                updateState { it.copy(image = null, step = 3) }
            }
            3 -> {
                cover = null
                updateState { it.copy(cover = null) }
            }
            else -> Unit
        }
    }

    private fun create() {
        if (creating || currentState.createdGroupId != null) return
        val errors = groupFormErrors(currentState.name, currentState.details)
        if (errors.isNotEmpty()) {
            updateState { it.copy(step = 1, fieldErrors = errors) }
            return
        }
        creating = true
        val form = currentState
        val image = image
        val cover = cover
        updateState { it.copy(isCreating = true, message = "", fieldErrors = emptyMap()) }
        screenModelScope.launch {
            // Leaving the screen does not cancel a group the user asked for.
            withContext(NonCancellable) {
                try {
                    val showError: (String) -> Unit = { message -> updateState { it.copy(message = message) } }
                    val imageUrl = image?.let { uploadUseCase.uploadOnce(it, showError) ?: return@withContext }
                    val coverUrl = cover?.let { uploadUseCase.uploadOnce(it, showError) ?: return@withContext }
                    val request = GroupRequest(
                        name = form.name.trim(),
                        details = form.details.trim(),
                        imageUrl = imageUrl,
                        coverUrl = coverUrl
                    )
                    groupUseCase.createGroup(request) { response ->
                        when (response) {
                            is RequestState.Success -> {
                                val group = response.data.data
                                if (group == null || group.id == 0L) {
                                    updateState { it.copy(message = GENERIC_ERROR_KEY) }
                                } else {
                                    GroupUpdates.created(group)
                                    updateState { it.copy(createdGroupId = group.id) }
                                }
                            }
                            is RequestState.Error -> updateState {
                                val display = response.toErrorDisplay(GROUP_FORM_FIELDS)
                                it.copy(
                                    // The fields are on step 1: go back there to show their errors.
                                    step = if (display.fieldErrors.isEmpty()) it.step else 1,
                                    message = display.message.takeIf { m -> m.isNotEmpty() }?.screenErrorKey().orEmpty(),
                                    fieldErrors = display.fieldErrors
                                )
                            }
                            else -> Unit
                        }
                    }
                } finally {
                    creating = false
                    updateState { it.copy(isCreating = false) }
                }
            }
        }
    }
}
