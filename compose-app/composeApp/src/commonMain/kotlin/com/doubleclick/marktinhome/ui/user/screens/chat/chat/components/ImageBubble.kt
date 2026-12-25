package com.doubleclick.marktinhome.ui.user.screens.chat.chat.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.chat_uploading
import com.doubleclick.marktinhome.generated.resources.message_preview_photo
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.RemoteImage
import org.jetbrains.compose.resources.stringResource

/** The size of a photo or video thumbnail in a bubble. */
internal val MediaThumbSize = 220.dp

/** A photo: its thumbnail (the bubble opens it full screen), or "Uploading…" until it has one. */
@Composable
fun ImageBubble(url: String?, modifier: Modifier = Modifier) {
    if (url == null) {
        UploadingThumb(modifier)
        return
    }
    RemoteImage(
        url = url,
        contentDescription = stringResource(Res.string.message_preview_photo),
        modifier = modifier.size(MediaThumbSize).clip(RoundedCornerShape(Dimens.spaceSm))
    )
}

/** The place of a photo or video while it uploads. */
@Composable
internal fun UploadingThumb(modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(MediaThumbSize)
            .clip(RoundedCornerShape(Dimens.spaceSm))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)),
        contentAlignment = Alignment.Center
    ) {
        UploadingLabel()
    }
}

/** "Uploading…" with a small spinner. */
@Composable
internal fun UploadingLabel(modifier: Modifier = Modifier) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)
    ) {
        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
        Text(stringResource(Res.string.chat_uploading), style = MaterialTheme.typography.bodyMedium)
    }
}
