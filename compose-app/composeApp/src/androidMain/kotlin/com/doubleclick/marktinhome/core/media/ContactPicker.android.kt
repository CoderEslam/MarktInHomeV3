package com.doubleclick.marktinhome.core.media

import android.content.ActivityNotFoundException
import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.doubleclick.domain.model.chat.ContactCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
actual fun rememberContactPicker(onPicked: (ContactCard) -> Unit, onFailed: (String) -> Unit): MediaPicker {
    val resolver = LocalContext.current.contentResolver
    val scope = rememberCoroutineScope()
    val latestPicked by rememberUpdatedState(onPicked)
    val latestFailed by rememberUpdatedState(onFailed)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val uri = result.data?.data ?: return@rememberLauncherForActivityResult
        scope.launch {
            val card = withContext(Dispatchers.IO) { runCatching { readContact(resolver, uri) }.getOrNull() }
            when {
                card == null -> latestFailed("contact_pick_failed")
                card.phone.isBlank() -> latestFailed("chat_contact_no_phone")
                else -> latestPicked(card)
            }
        }
    }
    return remember(launcher) {
        // Picking from the phone numbers grants read access to the chosen row: no READ_CONTACTS.
        MediaPicker {
            try {
                launcher.launch(Intent(Intent.ACTION_PICK, Phone.CONTENT_URI))
            } catch (_: ActivityNotFoundException) {
                // No contacts app on the device.
                latestFailed("contact_pick_failed")
            }
        }
    }
}

private fun readContact(resolver: ContentResolver, uri: Uri): ContactCard? =
    resolver.query(uri, arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER), null, null, null)?.use { cursor ->
        if (!cursor.moveToFirst()) return@use null
        ContactCard(
            name = cursor.getString(0).orEmpty(),
            phone = cursor.getString(1).orEmpty()
        )
    }
