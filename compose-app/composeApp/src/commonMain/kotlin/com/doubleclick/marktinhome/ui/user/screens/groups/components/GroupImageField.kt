package com.doubleclick.marktinhome.ui.user.screens.groups.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.doubleclick.marktinhome.core.image.PickedImage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.group_change_photo
import com.doubleclick.marktinhome.generated.resources.group_choose_photo
import com.doubleclick.marktinhome.generated.resources.group_remove_photo
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.RemoteImage
import org.jetbrains.compose.resources.stringResource

/**
 * The group photo ([round]) or the cover: what is shown now (a [picked] image wins over the saved
 * [url]), with Choose / Change and, when there is one and [onRemove] is given, Remove.
 */
@Composable
fun GroupImageField(
    label: String,
    picked: PickedImage?,
    url: String?,
    round: Boolean,
    onChoose: () -> Unit,
    onRemove: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val hasImage = picked != null || url != null
    val shape = if (round) CircleShape else RoundedCornerShape(Dimens.cornerRadius)
    Column(
        modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.spaceSm),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.fillMaxWidth())
        val frame = if (round) Modifier.size(120.dp) else Modifier.fillMaxWidth().aspectRatio(16f / 7f)
        Box(
            frame.clip(shape).background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            when {
                picked != null -> AsyncImage(
                    model = picked.bytes,
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                url != null -> RemoteImage(url = url, contentDescription = label, modifier = Modifier.fillMaxSize())
                else -> Icon(AppIcons.Photo, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = onChoose, enabled = enabled) {
                Text(stringResource(if (hasImage) Res.string.group_change_photo else Res.string.group_choose_photo))
            }
            if (hasImage && onRemove != null) {
                TextButton(onClick = onRemove, enabled = enabled) {
                    Text(stringResource(Res.string.group_remove_photo), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
