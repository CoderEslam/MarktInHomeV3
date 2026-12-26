package com.doubleclick.marktinhome.ui.user.screens.groups.group

import com.doubleclick.domain.model.group.Group

data class GroupState(
    val group: Group? = null,
    val isLoading: Boolean = true,
    /** The first load failed and there is nothing to show: the error view with Retry. */
    val error: String = "",
    /** One-shot snackbar text (resource key or ServerMessage text), cleared with `ClearMessage`. */
    val message: String = "",
    /** The group does not exist (404): "no longer available" with Back. */
    val gone: Boolean = false
) {
    /** Only the owner may edit the group. */
    val canEdit: Boolean get() = group?.isOwner == true

    /** The group is on screen while it loads again (pull to refresh). */
    val isRefreshing: Boolean get() = isLoading && group != null
}
