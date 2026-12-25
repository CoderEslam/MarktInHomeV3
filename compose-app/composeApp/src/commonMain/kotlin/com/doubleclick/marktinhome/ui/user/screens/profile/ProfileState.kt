package com.doubleclick.marktinhome.ui.user.screens.profile

import com.doubleclick.domain.model.user.User

data class ProfileState(
    /** The signed-in account; follows the saved user, so an edit made on another screen shows here. */
    val user: User = User(),
    /** The avatar upload (and the `PUT me` after it) is in flight: further picks are ignored. */
    val isUploadingAvatar: Boolean = false,
    /** The "Log out?" dialog is open. */
    val confirmLogout: Boolean = false,
    /** The logout request is in flight: further taps are ignored. */
    val isLoggingOut: Boolean = false,
    /** The session is cleared: the screen restarts the app at the start screen. */
    val loggedOut: Boolean = false,
    /** Resource key or ServerMessage text, shown with `getErrorMessage(isError = true)`. */
    val message: String = ""
)
