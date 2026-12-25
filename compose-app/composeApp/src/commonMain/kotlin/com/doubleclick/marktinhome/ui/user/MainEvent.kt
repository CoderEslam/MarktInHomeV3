package com.doubleclick.marktinhome.ui.user

sealed interface MainEvent {
    data object Reload : MainEvent
}
