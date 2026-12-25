package com.doubleclick.marktinhome.ui.user.screens.profile

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.user.UpdateMeRequest
import com.doubleclick.domain.usecase.AuthUseCase
import com.doubleclick.domain.usecase.UploadUseCase
import com.doubleclick.domain.usecase.UserUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.GENERIC_ERROR_KEY
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.core.extension.toErrorDisplay
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/** The Profile tab: the account, the avatar change, and logout. */
class ProfileViewModel(
    private val userUseCase: UserUseCase,
    private val uploadUseCase: UploadUseCase,
    private val authUseCase: AuthUseCase,
    private val settingsManager: SettingsManager
) : BaseViewModel<ProfileState, ProfileEvent>(ProfileState(user = settingsManager.getUser())) {

    // Set before `launch`: a second tap right behind the first one must see it (Voyager's
    // screenModelScope is not immediate), and it keeps one request per action.
    private var uploading = false
    private var loggingOut = false

    init {
        // An edit made on the Edit profile screen is saved to the settings; follow it.
        settingsManager.getUserFlow()
            .onEach { user -> updateState { it.copy(user = user) } }
            .launchIn(screenModelScope)
    }

    override fun onEvent(event: ProfileEvent) {
        when (event) {
            is ProfileEvent.AvatarPicked -> uploadAvatar(event)
            ProfileEvent.AskLogout -> updateState { it.copy(confirmLogout = true) }
            ProfileEvent.DismissLogout -> updateState { it.copy(confirmLogout = false) }
            ProfileEvent.ConfirmLogout -> logout()
            is ProfileEvent.Message -> updateState { it.copy(message = event.message) }
        }
    }

    /** Upload the image, then `PUT me` with the whole current profile and the new `imageUrl`. */
    private fun uploadAvatar(event: ProfileEvent.AvatarPicked) {
        if (uploading) return
        uploading = true
        updateState { it.copy(isUploadingAvatar = true, message = "") }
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
                    val user = currentState.user
                    val request = UpdateMeRequest(
                        name = user.name,
                        phone = user.phone,
                        address = user.address,
                        imageUrl = uploaded
                    )
                    userUseCase.updateMe(request) { response ->
                        when (response) {
                            is RequestState.Success -> {
                                // Keep the saved role/email even if the answer carries no body.
                                val saved = response.data.data ?: user.copy(imageUrl = uploaded)
                                settingsManager.saveUser(saved)
                                updateState { it.copy(user = saved) }
                            }
                            is RequestState.Error -> showError(response)
                            else -> Unit
                        }
                    }
                } else if (currentState.message.isEmpty()) {
                    updateState { it.copy(message = GENERIC_ERROR_KEY) }
                }
            } finally {
                uploading = false
                updateState { it.copy(isUploadingAvatar = false) }
            }
        }
    }

    private fun showError(error: RequestState.Error) {
        // A 422 on `file` / `imageUrl` has no field on this screen: its text is the message.
        val display = error.toErrorDisplay(displayedFields = emptySet())
        updateState { it.copy(message = display.message.screenErrorKey()) }
    }

    /** The server call can fail (offline, expired token): the device is signed out regardless. */
    private fun logout() {
        if (loggingOut) return
        loggingOut = true
        updateState { it.copy(confirmLogout = false, isLoggingOut = true) }
        screenModelScope.launch {
            try {
                authUseCase.logout { }
            } finally {
                settingsManager.clearSession()
                updateState { it.copy(isLoggingOut = false, loggedOut = true) }
            }
        }
    }
}
