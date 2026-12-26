package com.doubleclick.marktinhome.ui.user.screens.groups.group

import com.doubleclick.domain.model.group.Group

sealed interface GroupEvent {
    data object Retry : GroupEvent
    data object Refresh : GroupEvent
    /** The group was saved on the Edit group screen. */
    data class GroupEdited(val group: Group) : GroupEvent
    data object ClearMessage : GroupEvent
}
