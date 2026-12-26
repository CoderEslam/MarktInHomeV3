package com.doubleclick.marktinhome.ui.user.screens.dashboard.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.doubleclick.domain.model.dashboard.OrderLocation
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.dashboard_map_unavailable
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import org.jetbrains.compose.resources.stringResource

// Cairo: where the camera sits while there is no order with a location.
private val Cairo = LatLng(30.0444, 31.2357)

@Composable
actual fun SalesMap(locations: List<OrderLocation>, modifier: Modifier) {
    val context = LocalContext.current
    if (GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) != ConnectionResult.SUCCESS) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text(stringResource(Res.string.dashboard_map_unavailable), style = MaterialTheme.typography.bodySmall)
        }
        return
    }
    val points = locations.map { LatLng(it.latitude, it.longitude) }
    val camera = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(points.firstOrNull() ?: Cairo, if (points.isEmpty()) 5f else 10f)
    }
    var loaded by remember { mutableStateOf(false) }
    // Fits every marker once the map has a size (newLatLngBounds needs it), and again when the points change.
    LaunchedEffect(points, loaded) {
        if (!loaded) return@LaunchedEffect
        when (points.size) {
            0 -> camera.animate(CameraUpdateFactory.newLatLngZoom(Cairo, 5f))
            1 -> camera.animate(CameraUpdateFactory.newLatLngZoom(points.first(), 14f))
            else -> boundsZoomCap(locations)?.let { zoom ->
                // Every order at one address: a box of no size, so the zoom is capped.
                camera.animate(CameraUpdateFactory.newLatLngZoom(points.first(), zoom))
            } ?: run {
                val bounds = LatLngBounds.builder().apply { points.forEach { include(it) } }.build()
                camera.animate(CameraUpdateFactory.newLatLngBounds(bounds, 96))
            }
        }
    }
    GoogleMap(
        modifier = modifier.fillMaxSize(),
        cameraPositionState = camera,
        uiSettings = MapUiSettings(mapToolbarEnabled = false, zoomControlsEnabled = true),
        onMapLoaded = { loaded = true }
    ) {
        locations.forEach { location ->
            Marker(
                state = rememberUpdatedMarkerState(position = LatLng(location.latitude, location.longitude)),
                title = location.address?.takeIf { it.isNotBlank() } ?: location.recipientName.orEmpty()
            )
        }
    }
}
