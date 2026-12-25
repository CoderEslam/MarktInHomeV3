package com.doubleclick.marktinhome.map

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.doubleclick.domain.model.map.LatLng
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.map_unavailable
import org.jetbrains.compose.resources.stringResource

/** The map is optional: there is no iOS map yet, so checkout just takes the typed address. */
@Composable
actual fun LocationPicker(
    location: LatLng?,
    onLocationChange: (LatLng?) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier,
    readOnly: Boolean
) {
    Text(
        stringResource(Res.string.map_unavailable),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
    )
}
