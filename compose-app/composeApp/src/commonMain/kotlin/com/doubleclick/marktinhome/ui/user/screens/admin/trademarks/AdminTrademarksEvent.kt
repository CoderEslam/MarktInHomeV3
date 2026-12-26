package com.doubleclick.marktinhome.ui.user.screens.admin.trademarks

sealed interface AdminTrademarksEvent {
    data object Retry : AdminTrademarksEvent
    data object Refresh : AdminTrademarksEvent
    data class AskDelete(val id: Long) : AdminTrademarksEvent
    data object DismissDelete : AdminTrademarksEvent
    data object ConfirmDelete : AdminTrademarksEvent
    data object ClearMessage : AdminTrademarksEvent
}
