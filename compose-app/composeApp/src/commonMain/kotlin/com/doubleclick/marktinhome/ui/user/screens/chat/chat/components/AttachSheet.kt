package com.doubleclick.marktinhome.ui.user.screens.chat.chat.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.chat_locating
import com.doubleclick.marktinhome.generated.resources.chat_attach_contact
import com.doubleclick.marktinhome.generated.resources.chat_attach_location
import com.doubleclick.marktinhome.generated.resources.chat_attach_pdf
import com.doubleclick.marktinhome.generated.resources.chat_attach_photo
import com.doubleclick.marktinhome.generated.resources.chat_attach_video
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** What can be attached to a message. */
enum class Attachment { PHOTO, VIDEO, PDF, CONTACT, LOCATION }

/** The sheet the attach button opens: Photo, Video, PDF, Contact and Location. Picking one closes it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttachSheet(onPick: (Attachment) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = Dimens.spaceLg, vertical = Dimens.spaceLg),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Attachment.entries.forEach { attachment ->
                val (icon, label) = attachment.look()
                AttachOption(icon, stringResource(label)) {
                    onDismiss()
                    onPick(attachment)
                }
            }
        }
    }
}

@Composable
private fun AttachOption(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        FilledTonalIconButton(onClick = onClick) {
            Icon(icon, contentDescription = label)
        }
        // The button already says it: the label is not read twice.
        Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.clearAndSetSemantics {})
    }
}

/** Above the input while the device's location is looked up, to be sent. */
@Composable
fun LocatingBar(modifier: Modifier = Modifier) {
    Surface(tonalElevation = 3.dp, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = Dimens.spaceLg, vertical = Dimens.spaceSm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)
        ) {
            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            Text(stringResource(Res.string.chat_locating), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun Attachment.look(): Pair<ImageVector, StringResource> = when (this) {
    Attachment.PHOTO -> AppIcons.Photo to Res.string.chat_attach_photo
    Attachment.VIDEO -> AppIcons.Video to Res.string.chat_attach_video
    Attachment.PDF -> AppIcons.File to Res.string.chat_attach_pdf
    Attachment.CONTACT -> AppIcons.Profile to Res.string.chat_attach_contact
    Attachment.LOCATION -> AppIcons.Location to Res.string.chat_attach_location
}
