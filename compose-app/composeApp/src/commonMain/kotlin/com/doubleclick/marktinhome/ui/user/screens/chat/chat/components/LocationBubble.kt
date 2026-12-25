package com.doubleclick.marktinhome.ui.user.screens.chat.chat.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.doubleclick.domain.model.map.LatLng
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.message_preview_location
import com.doubleclick.marktinhome.map.formatCoordinate
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import org.jetbrains.compose.resources.stringResource

/** A shared location: "Location" and its coordinates (the bubble opens it in a maps app). */
@Composable
fun LocationBubble(point: LatLng, modifier: Modifier = Modifier) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)
    ) {
        Icon(AppIcons.Location, contentDescription = null, modifier = Modifier.size(32.dp))
        Column {
            Text(stringResource(Res.string.message_preview_location), style = MaterialTheme.typography.bodyLarge)
            Text(
                "${formatCoordinate(point.lat)}, ${formatCoordinate(point.lng)}",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
