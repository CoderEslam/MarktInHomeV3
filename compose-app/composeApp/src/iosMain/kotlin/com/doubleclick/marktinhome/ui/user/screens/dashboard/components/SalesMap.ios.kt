package com.doubleclick.marktinhome.ui.user.screens.dashboard.components

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.doubleclick.domain.model.dashboard.OrderLocation
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.dashboard_map_unavailable
import org.jetbrains.compose.resources.stringResource

/** There is no iOS map yet: the area says so. */
@Composable
actual fun SalesMap(locations: List<OrderLocation>, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(
            stringResource(Res.string.dashboard_map_unavailable),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
