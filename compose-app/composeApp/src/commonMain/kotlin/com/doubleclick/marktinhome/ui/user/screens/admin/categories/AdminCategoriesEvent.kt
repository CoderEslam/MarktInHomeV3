package com.doubleclick.marktinhome.ui.user.screens.admin.categories

sealed interface AdminCategoriesEvent {
    data object Retry : AdminCategoriesEvent
    data object Refresh : AdminCategoriesEvent
    data class ToggleExpanded(val id: Long) : AdminCategoriesEvent
    data class AskDelete(val id: Long, val isChild: Boolean) : AdminCategoriesEvent
    data object DismissDelete : AdminCategoriesEvent
    data object ConfirmDelete : AdminCategoriesEvent
    data object ClearMessage : AdminCategoriesEvent
}
