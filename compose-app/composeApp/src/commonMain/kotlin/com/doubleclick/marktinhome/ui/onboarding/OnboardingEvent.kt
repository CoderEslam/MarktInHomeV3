package com.doubleclick.marktinhome.ui.onboarding

sealed interface OnboardingEvent {
    data class PageChanged(val page: Int) : OnboardingEvent

    /** Remembers that onboarding has been seen; the screen then opens Login or Register. */
    data object Finish : OnboardingEvent
}
