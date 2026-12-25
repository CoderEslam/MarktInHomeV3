package com.doubleclick.marktinhome.ui.onboarding

import com.doubleclick.data.SettingsManager
import com.doubleclick.marktinhome.BaseViewModel

class OnboardingViewModel(
    private val settingsManager: SettingsManager
) : BaseViewModel<OnboardingState, OnboardingEvent>(OnboardingState()) {

    override fun onEvent(event: OnboardingEvent) {
        when (event) {
            is OnboardingEvent.PageChanged -> updateState { it.copy(page = event.page.coerceIn(0, it.pageCount - 1)) }
            is OnboardingEvent.Finish -> settingsManager.setOnboardingDone()
        }
    }
}
