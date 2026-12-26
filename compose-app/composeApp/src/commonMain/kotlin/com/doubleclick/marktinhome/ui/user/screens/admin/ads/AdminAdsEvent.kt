package com.doubleclick.marktinhome.ui.user.screens.admin.ads

sealed interface AdminAdsEvent {
    data object Retry : AdminAdsEvent
    data object Refresh : AdminAdsEvent
    data class AskDelete(val id: Long) : AdminAdsEvent
    data object DismissDelete : AdminAdsEvent
    data object ConfirmDelete : AdminAdsEvent
    data object ClearMessage : AdminAdsEvent
}
