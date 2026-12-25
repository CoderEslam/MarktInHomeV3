package com.doubleclick.marktinhome.ui.user.screens.chat.chat.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.chat_play_video
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.RemoteImage
import org.jetbrains.compose.resources.stringResource

/**
 * A video: its first frame (Coil's video decoder on Android) under a play icon; the bubble opens the
 * player. "Uploading…" until it has a URL.
 */
@Composable
fun VideoBubble(url: String?, modifier: Modifier = Modifier) {
    if (url == null) {
        UploadingThumb(modifier)
        return
    }
    Box(modifier.size(MediaThumbSize).clip(RoundedCornerShape(Dimens.spaceSm)), contentAlignment = Alignment.Center) {
        RemoteImage(url = url, modifier = Modifier.size(MediaThumbSize))
        Icon(
            AppIcons.Play,
            contentDescription = stringResource(Res.string.chat_play_video),
            tint = Color.White,
            modifier = Modifier
                .size(48.dp)
                .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                .padding(12.dp)
        )
    }
}
