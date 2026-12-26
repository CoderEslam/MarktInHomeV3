package com.doubleclick.marktinhome.ui.user.screens.qr.scan

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.usecase.ChatUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.core.extension.toErrorDisplay
import com.doubleclick.marktinhome.core.qr.QrRouter
import com.doubleclick.marktinhome.core.qr.QrTarget
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Routes scanned codes. The camera sends the same code on every frame, so the first one sets
 * [ScanQrState.isHandling] at once (before anything is launched) and the rest are dropped: one
 * lookup, one screen. A code that opens nothing shows its message and scanning resumes after
 * [RESUME_DELAY_MS]; one that opens a screen stays handled (the screen is replaced). A user whose account is gone is
 * remembered: that code is ignored for as long as this scanner stays open (a new scanner starts afresh).
 */
class ScanQrViewModel(
    private val chatUseCase: ChatUseCase,
    private val settingsManager: SettingsManager
) : BaseViewModel<ScanQrState, ScanQrEvent>(ScanQrState()) {

    override fun onEvent(event: ScanQrEvent) {
        when (event) {
            is ScanQrEvent.Code -> handle(event.text)
            ScanQrEvent.NavigationHandled -> updateState { it.copy(open = null) }
            is ScanQrEvent.ShowMessage -> updateState { it.copy(message = event.message) }
            ScanQrEvent.ClearMessage ->updateState { it.copy(message = "") }
            ScanQrEvent.CameraUnavailable -> updateState { it.copy(cameraUnavailable = true) }
        }
    }

    // The user whose account answered "gone": that code is not looked up again while this scanner stays open.
    private var goneUserId: Long? = null

    private fun handle(text: String) {
        if (currentState.isHandling) return
        val target = QrRouter.parse(text)
        if (target is QrTarget.User && target.id == goneUserId) return
        updateState { it.copy(isHandling = true) }
        when (target) {
            is QrTarget.User ->
                if (target.id == settingsManager.getUser().id) showThenResume("qr_own_code") else lookUp(target.id)
            is QrTarget.Group, is QrTarget.Product, is QrTarget.Post, is QrTarget.Legacy -> updateState { it.copy(open = target) }
            QrTarget.Unknown -> showThenResume("qr_not_ours")
        }
    }

    /** `GET users/{id}`: the account must still exist before its chat opens. */
    private fun lookUp(userId: Long) = screenModelScope.launch {
        chatUseCase.getUser(userId) { response ->
            when (response) {
                is RequestState.Loading -> updateState { it.copy(isLoading = true, message = "") }
                is RequestState.Success -> updateState { it.copy(isLoading = false, open = QrTarget.User(userId)) }
                is RequestState.Error -> if (response.code == StatusCode.NotFound) {
                    goneUserId = userId
                    showThenResume("qr_account_gone")
                } else {
                    showThenResume(response.toErrorDisplay(displayedFields = emptySet()).message.screenErrorKey())
                }
                RequestState.Idle -> Unit
            }
        }
    }

    private fun showThenResume(message: String) {
        updateState { it.copy(isLoading = false, message = message) }
        screenModelScope.launch {
            delay(RESUME_DELAY_MS)
            updateState { it.copy(isHandling = false) }
        }
    }

    companion object {
        const val RESUME_DELAY_MS = 2_000L
    }
}
