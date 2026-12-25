package com.doubleclick.marktinhome.ui.user.screens.chat.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.doubleclick.marktinhome.ui.components.RemoteImage

/** A round avatar (the name's first letter while there is no image), with the [OnlineDot] when [online]. */
@Composable
fun Avatar(
    imageUrl: String?,
    name: String,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    online: Boolean = false
) {
    Box(modifier.size(size)) {
        Box(
            Modifier.size(size).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            if (imageUrl.isNullOrBlank()) {
                Text(
                    name.trim().take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    // The name is read next to it: the letter alone says nothing.
                    modifier = Modifier.clearAndSetSemantics {}
                )
            } else {
                RemoteImage(url = imageUrl, modifier = Modifier.size(size))
            }
        }
        if (online) {
            OnlineDot(Modifier.align(Alignment.BottomEnd), size = size / 4)
        }
    }
}
