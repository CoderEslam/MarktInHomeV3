package com.doubleclick.marktinhome.ui.onboarding

data class OnboardingState(
    val page: Int = 0,
    val pageCount: Int = 4
) {
    val isLast: Boolean get() = page == pageCount - 1
}
