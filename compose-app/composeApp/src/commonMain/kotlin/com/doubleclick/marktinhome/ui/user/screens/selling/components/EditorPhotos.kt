package com.doubleclick.marktinhome.ui.user.screens.selling.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.product_add_photos
import com.doubleclick.marktinhome.generated.resources.product_cover
import com.doubleclick.marktinhome.generated.resources.product_move_left
import com.doubleclick.marktinhome.generated.resources.product_photo_position
import com.doubleclick.marktinhome.generated.resources.product_photos_hint
import com.doubleclick.marktinhome.generated.resources.product_photos_label
import com.doubleclick.marktinhome.generated.resources.product_remove_photo
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.RemoteImage
import com.doubleclick.marktinhome.ui.user.screens.groups.post.EditorMedia
import org.jetbrains.compose.resources.stringResource

/**
 * The product's photos in a row, the cover first: each one can be removed or moved one place left,
 * and the last tile adds more (while [canAdd]). [error] is the text under the row (`images`).
 */
@Composable
fun EditorPhotos(
    photos: List<EditorMedia>,
    canAdd: Boolean,
    enabled: Boolean,
    error: String?,
    onAdd: () -> Unit,
    onRemove: (Long) -> Unit,
    onMoveLeft: (Long) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.spaceXs)) {
        Text(stringResource(Res.string.product_photos_label), style = MaterialTheme.typography.titleSmall)
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)
        ) {
            photos.forEachIndexed { index, photo ->
                PhotoThumb(
                    photo,
                    position = stringResource(Res.string.product_photo_position, index + 1, photos.size),
                    isCover = index == 0,
                    enabled = enabled,
                    onRemove = { onRemove(photo.id) },
                    onMoveLeft = if (index > 0) ({ onMoveLeft(photo.id) }) else null
                )
            }
            if (canAdd) {
                val addDescription = stringResource(Res.string.product_add_photos)
                Box(
                    Modifier
                        .size(ThumbSize)
                        .clip(RoundedCornerShape(Dimens.spaceSm))
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(Dimens.spaceSm))
                        .clickable(enabled = enabled, role = Role.Button, onClickLabel = addDescription, onClick = onAdd),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(AppIcons.Add, contentDescription = addDescription)
                }
            }
        }
        Text(
            error?.getErrorMessage() ?: stringResource(Res.string.product_photos_hint),
            style = MaterialTheme.typography.bodySmall,
            color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PhotoThumb(
    photo: EditorMedia,
    position: String,
    isCover: Boolean,
    enabled: Boolean,
    onRemove: () -> Unit,
    onMoveLeft: (() -> Unit)?
) {
    Box(Modifier.size(ThumbSize).clip(RoundedCornerShape(Dimens.spaceSm)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        when (photo) {
            is EditorMedia.Local -> AsyncImage(
                model = photo.bytes,
                contentDescription = position,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            is EditorMedia.Remote -> RemoteImage(url = photo.url, contentDescription = position, modifier = Modifier.fillMaxSize())
        }
        if (isCover) {
            Text(
                stringResource(Res.string.product_cover),
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(Dimens.spaceXs)
                    .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                    .padding(horizontal = Dimens.spaceXs, vertical = 2.dp)
            )
        }
        IconButton(onClick = onRemove, enabled = enabled, modifier = Modifier.align(Alignment.TopEnd).size(48.dp)) {
            ThumbIcon(AppIcons.Close, stringResource(Res.string.product_remove_photo))
        }
        if (onMoveLeft != null) {
            IconButton(onClick = onMoveLeft, enabled = enabled, modifier = Modifier.align(Alignment.TopStart).size(48.dp)) {
                ThumbIcon(AppIcons.MoveLeft, stringResource(Res.string.product_move_left))
            }
        }
    }
}

@Composable
private fun ThumbIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String) {
    Icon(
        icon,
        contentDescription = description,
        tint = Color.White,
        modifier = Modifier.size(24.dp).background(Color.Black.copy(alpha = 0.55f), CircleShape).padding(3.dp)
    )
}

private val ThumbSize = 104.dp
