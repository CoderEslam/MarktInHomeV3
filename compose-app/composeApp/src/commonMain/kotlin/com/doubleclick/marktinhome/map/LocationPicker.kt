package com.doubleclick.marktinhome.map

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.doubleclick.domain.model.map.LatLng

/**
 * "Use my location" plus a map with a draggable pin, both optional: the pin is [location] (`null`
 * until one is picked) and every change goes to [onLocationChange]. Problems (permission denied,
 * no fix) go to [onMessage] as string-resource keys. Android: Google Maps Compose and the fused
 * location provider.
 */
@Composable
expect fun LocationPicker(
    location: LatLng?,
    onLocationChange: (LatLng?) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier
)
