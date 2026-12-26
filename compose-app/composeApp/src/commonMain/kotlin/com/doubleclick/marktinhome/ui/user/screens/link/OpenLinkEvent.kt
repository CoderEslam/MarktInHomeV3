package com.doubleclick.marktinhome.ui.user.screens.link

sealed interface OpenLinkEvent {
    data object Retry : OpenLinkEvent
    data object NavigationHandled : OpenLinkEvent
}
