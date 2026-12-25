package com.doubleclick.marktinhome.ui.user.screens.home

sealed interface HomeEvent {
    data object Retry : HomeEvent
    data object Refresh : HomeEvent
}
