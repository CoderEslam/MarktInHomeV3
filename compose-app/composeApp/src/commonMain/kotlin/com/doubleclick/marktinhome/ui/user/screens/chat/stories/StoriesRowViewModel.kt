package com.doubleclick.marktinhome.ui.user.screens.chat.stories

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.user.UserRef
import com.doubleclick.domain.usecase.StoryUseCase
import com.doubleclick.domain.usecase.UploadUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.GENERIC_ERROR_KEY
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.core.extension.toErrorDisplay
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** The stories row above the conversations: "Your story" (add one) and everyone else's. */
class StoriesRowViewModel(
    private val storyUseCase: StoryUseCase,
    private val uploadUseCase: UploadUseCase,
    settingsManager: SettingsManager
) : BaseViewModel<StoriesRowState, StoriesRowEvent>(
    StoriesRowState(me = settingsManager.getUser().let { UserRef(it.id, it.name, it.imageUrl) })
) {

    private var loadJob: Job? = null

    // Set before `launch`: a second pick right behind the first one must see it (Voyager's
    // screenModelScope is not immediate), so one pick makes one story.
    private var uploading = false

    override fun onEvent(event: StoriesRowEvent) {
        when (event) {
            StoriesRowEvent.Load -> load()
            is StoriesRowEvent.AddStory -> addStory(event)
            is StoriesRowEvent.Message -> updateState { it.copy(message = event.message) }
        }
    }

    private fun load(): Job {
        loadJob?.cancel()
        return screenModelScope.launch {
            storyUseCase.getStories { response ->
                when (response) {
                    is RequestState.Loading -> updateState { it.copy(isLoading = true) }
                    is RequestState.Success -> updateState {
                        it.copy(users = response.data.data.orEmpty(), isLoading = false)
                    }
                    // The conversations below report a connection problem; the row keeps what it shows.
                    is RequestState.Error -> updateState { it.copy(isLoading = false) }
                    else -> Unit
                }
            }
        }.also { loadJob = it }
    }

    /** Upload the image, then `POST stories` with its url, then load the row again. */
    private fun addStory(event: StoriesRowEvent.AddStory) {
        if (uploading) return
        uploading = true
        updateState { it.copy(isUploading = true, message = "") }
        screenModelScope.launch {
            try {
                var url: String? = null
                uploadUseCase.upload(event.image.bytes, event.image.fileName, event.image.mimeType) { response ->
                    when (response) {
                        is RequestState.Success -> url = response.data.data?.url?.takeIf { it.isNotEmpty() }
                        is RequestState.Error -> showError(response)
                        else -> Unit
                    }
                }
                val uploaded = url
                if (uploaded != null) {
                    var created = false
                    storyUseCase.create(uploaded) { response ->
                        when (response) {
                            is RequestState.Success -> created = true
                            is RequestState.Error -> showError(response)
                            else -> Unit
                        }
                    }
                    // The ring stays until the row shows the new story.
                    if (created) load().join()
                } else if (currentState.message.isEmpty()) {
                    updateState { it.copy(message = GENERIC_ERROR_KEY) }
                }
            } finally {
                uploading = false
                updateState { it.copy(isUploading = false) }
            }
        }
    }

    private fun showError(error: RequestState.Error) {
        // A 422 on `file` / `imageUrl` has no field here: its text is the message.
        val display = error.toErrorDisplay(displayedFields = emptySet())
        updateState { it.copy(message = display.message.screenErrorKey()) }
    }
}
