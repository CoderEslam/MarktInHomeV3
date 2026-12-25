package com.doubleclick.marktinhome.ui.user.screens.profile.editProfile

import androidx.compose.ui.text.input.TextFieldValue
import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.user.UpdateMeRequest
import com.doubleclick.domain.usecase.UserUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.core.extension.toErrorDisplay
import kotlinx.coroutines.launch

/** Edits the account: `PUT me` replaces the whole profile, so all four fields are sent every time. */
class EditProfileViewModel(
    private val userUseCase: UserUseCase,
    private val settingsManager: SettingsManager
) : BaseViewModel<EditProfileState, EditProfileEvent>(prefilled(settingsManager)) {

    // Set before `launch`, see CheckoutViewModel.
    private var saving = false

    override fun onEvent(event: EditProfileEvent) {
        when (event) {
            is EditProfileEvent.Name -> updateState { it.copy(name = event.value, fieldErrors = it.fieldErrors - "name") }
            is EditProfileEvent.Phone -> updateState { it.copy(phone = event.value, fieldErrors = it.fieldErrors - "phone") }
            is EditProfileEvent.Address -> updateState { it.copy(address = event.value, fieldErrors = it.fieldErrors - "address") }
            EditProfileEvent.Save -> save()
            is EditProfileEvent.Message -> updateState { it.copy(message = event.message) }
        }
    }

    private fun save() {
        if (saving || currentState.saved) return
        val form = currentState
        if (form.name.text.isBlank()) {
            updateState { it.copy(message = "name_empty") }
            return
        }
        saving = true
        val current = settingsManager.getUser()
        val request = UpdateMeRequest(
            name = form.name.text.trim(),
            phone = form.phone.text.trim().ifEmpty { null },
            address = form.address.text.trim().ifEmpty { null },
            // Not editable here, but PUT replaces the whole profile: send the current image back.
            imageUrl = current.imageUrl
        )
        updateState { it.copy(isSaving = true, message = "", fieldErrors = emptyMap()) }
        screenModelScope.launch {
            try {
                userUseCase.updateMe(request) { response ->
                    when (response) {
                        is RequestState.Success -> {
                            val saved = response.data.data
                                ?: current.copy(
                                    name = request.name,
                                    phone = request.phone,
                                    address = request.address
                                )
                            settingsManager.saveUser(saved)
                            updateState { it.copy(saved = true) }
                        }
                        is RequestState.Error -> updateState {
                            val display = response.toErrorDisplay(FORM_FIELDS)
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

    private companion object {
        val FORM_FIELDS = setOf("name", "phone", "address")

        fun prefilled(settingsManager: SettingsManager): EditProfileState {
            val user = settingsManager.getUser()
            return EditProfileState(
                name = TextFieldValue(user.name),
                phone = TextFieldValue(user.phone.orEmpty()),
                address = TextFieldValue(user.address.orEmpty())
            )
        }
    }
}
