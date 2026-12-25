package com.doubleclick.marktinhome.core.media

import androidx.compose.runtime.Composable
import com.doubleclick.domain.model.chat.ContactCard

/**
 * The contacts app, to pick one phone number: the answer is its name and number. Needs no contacts
 * permission (the pick grants access to the chosen row). Android: `ACTION_PICK` on the phone numbers.
 */
@Composable
expect fun rememberContactPicker(onPicked: (ContactCard) -> Unit, onFailed: (String) -> Unit): MediaPicker
