package com.doubleclick.marktinhome.ui.user.screens.link

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.data.SettingsManager
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.StatusCode
import com.doubleclick.domain.model.link.ResolvedLink
import com.doubleclick.domain.usecase.LinkUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import com.doubleclick.marktinhome.core.extension.toErrorDisplay
import com.doubleclick.marktinhome.core.qr.QrTarget
import kotlinx.coroutines.launch

/**
 * Resolves an old Firebase key to its numeric target (`GET links/{kind}/{key}`). Resolves when the screen first collects [state];
 * Retry resolves again. [inFlight] is set before the launch, so two quick Retry taps send one request.
 */
class OpenLinkViewModel(
    private val linkUseCase: LinkUseCase,
    private val settingsManager: SettingsManager,
    private val kind: String,
    private val linkKey: String
) : BaseViewModel<OpenLinkState, OpenLinkEvent>(OpenLinkState()) {

    private var inFlight = false

    override val state = stateOnStart { resolve() }

    override fun onEvent(event: OpenLinkEvent) {
        when (event) {
            OpenLinkEvent.Retry -> resolve()
            OpenLinkEvent.NavigationHandled -> updateState { it.copy(open = null) }
        }
    }

    private fun resolve() {
        if (inFlight) return
        inFlight = true
        updateState { it.copy(isLoading = true, error = "", gone = false) }
        screenModelScope.launch {
            try {
                linkUseCase.resolve(kind, linkKey) { response ->
                    when (response) {
                        is RequestState.Loading, RequestState.Idle -> Unit
                        is RequestState.Success -> show(response.data.data)
                        is RequestState.Error -> updateState {
                            if (response.code == StatusCode.NotFound) {
                                it.copy(isLoading = false, gone = true)
                            } else {
                                it.copy(
                                    isLoading = false,
                                    error = response.toErrorDisplay(displayedFields = emptySet()).message.screenErrorKey()
                                )
                            }
                        }
                    }
                }
            } finally {
                inFlight = false
            }
        }
    }

    private fun show(link: ResolvedLink?) {
        val target = link?.let { targetOf(it) }
        updateState {
            when {
                target == null -> it.copy(isLoading = false, gone = true)
                target is QrTarget.User && target.id == settingsManager.getUser().id ->
                    it.copy(isLoading = false, ownCode = true)
                else -> it.copy(isLoading = false, open = target)
            }
        }
    }

    private fun targetOf(link: ResolvedLink): QrTarget? = when (link.kind) {
        "user" -> QrTarget.User(link.id)
        "product" -> QrTarget.Product(link.id.toString())
        "group" -> QrTarget.Group(link.id.toString())
        "post" -> QrTarget.Post(link.id)
        else -> null
    }
}
