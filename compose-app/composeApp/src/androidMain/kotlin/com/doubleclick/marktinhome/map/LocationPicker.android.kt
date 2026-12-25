package com.doubleclick.marktinhome.map

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.doubleclick.domain.model.map.LatLng
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.clear_location
import com.doubleclick.marktinhome.generated.resources.location_hint
import com.doubleclick.marktinhome.generated.resources.location_picked
import com.doubleclick.marktinhome.generated.resources.location_title
import com.doubleclick.marktinhome.generated.resources.map_pin
import com.doubleclick.marktinhome.generated.resources.map_unavailable
import com.doubleclick.marktinhome.generated.resources.use_my_location
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng as GoogleLatLng
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds
import org.jetbrains.compose.resources.stringResource
import kotlin.coroutines.resume

// Cairo: where the camera starts while no point has been picked.
private val DefaultCenter = GoogleLatLng(30.0444, 31.2357)

@Composable
actual fun LocationPicker(
    location: LatLng?,
    onLocationChange: (LatLng?) -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier,
    readOnly: Boolean
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var locating by remember { mutableStateOf(false) }

    val locate: () -> Unit = {
        locating = true
        scope.launch {
            val point = currentPoint(context)
            locating = false
            if (point != null) onLocationChange(point) else onMessage("location_unavailable")
        }
    }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        if (grants.values.any { it }) locate() else onMessage("location_permission_denied")
    }

    if (readOnly) {
        ReadOnlyMap(location, modifier)
        return
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Dimens.spaceSm)) {
        Text(stringResource(Res.string.location_title), style = MaterialTheme.typography.titleSmall)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)) {
            OutlinedButton(
                onClick = {
                    if (hasLocationPermission(context)) locate()
                    else askPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                },
                enabled = !locating
            ) {
                if (locating) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Icon(AppIcons.Location, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(stringResource(Res.string.use_my_location), modifier = Modifier.padding(start = Dimens.spaceSm))
            }
            if (location != null) {
                TextButton(onClick = { onLocationChange(null) }) { Text(stringResource(Res.string.clear_location)) }
            }
        }
        if (location != null) {
            Text(
                stringResource(Res.string.location_picked, location.lat.toCoordinate(), location.lng.toCoordinate()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            stringResource(Res.string.location_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        // The map is optional: without Google Play services the area says so and "Use my location" still works.
        if (mapsAvailable(context)) {
            PickerMap(location, onLocationChange, Modifier.fillMaxWidth().height(220.dp).clip(RoundedCornerShape(Dimens.cornerRadius)))
        } else {
            Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(Res.string.map_unavailable), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun PickerMap(location: LatLng?, onLocationChange: (LatLng?) -> Unit, modifier: Modifier) {
    val point = location?.let { GoogleLatLng(it.lat, it.lng) }
    val camera = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(point ?: DefaultCenter, if (point == null) 5f else 15f)
    }
    LaunchedEffect(location) {
        if (point != null) camera.position = CameraPosition.fromLatLngZoom(point, 15f)
    }
    val markerState = rememberUpdatedMarkerState(position = point ?: DefaultCenter)
    // A drag that ends moves the picked point. The state starts at END, so only an END that
    // follows a START or DRAG counts (else the pin would be "picked" the moment the map shows).
    LaunchedEffect(markerState) {
        var dragging = false
        snapshotFlow { markerState.isDragging }.collect { drag ->
            if (drag) {
                dragging = true
            } else if (dragging) {
                dragging = false
                onLocationChange(LatLng(markerState.position.latitude, markerState.position.longitude))
            }
        }
    }
    Box(modifier) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = camera,
            uiSettings = MapUiSettings(mapToolbarEnabled = false, zoomControlsEnabled = true),
            onMapClick = { onLocationChange(LatLng(it.latitude, it.longitude)) }
        ) {
            if (point != null) {
                Marker(state = markerState, draggable = true, title = stringResource(Res.string.map_pin))
            }
        }
    }
}

private fun Double.toCoordinate(): String {
    val micro = kotlin.math.round(this * 1_000_000).toLong()
    val sign = if (micro < 0) "-" else ""
    val abs = kotlin.math.abs(micro)
    return "$sign${abs / 1_000_000}.${(abs % 1_000_000).toString().padStart(6, '0')}"
}

private fun hasLocationPermission(context: Context): Boolean =
    listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION).any {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

private fun mapsAvailable(context: Context): Boolean =
    GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS

private val LOOKUP_TIMEOUT = 15.seconds

/** A fresh fix from the fused provider, else the last known one; `null` when there is none. */
@SuppressLint("MissingPermission")
private suspend fun currentPoint(context: Context): LatLng? {
    if (!hasLocationPermission(context)) return null
    val client = LocationServices.getFusedLocationProviderClient(context)
    return try {
        // A lookup that never answers (no fix indoors, location switched off) must not leave the
        // button spinning: each step gives up after LOOKUP_TIMEOUT and the caller shows "couldn't get location".
        val fresh = withTimeoutOrNull(LOOKUP_TIMEOUT) {
            suspendCancellableCoroutine<Location?> { continuation ->
                val cancel = CancellationTokenSource()
                continuation.invokeOnCancellation { cancel.cancel() }
                client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cancel.token)
                    .addOnSuccessListener { continuation.resume(it) }
                    .addOnFailureListener { continuation.resume(null) }
                    .addOnCanceledListener { continuation.resume(null) }
            }
        }
        val location = fresh ?: withTimeoutOrNull(LOOKUP_TIMEOUT) {
            suspendCancellableCoroutine<Location?> { continuation ->
                client.lastLocation
                    .addOnSuccessListener { continuation.resume(it) }
                    .addOnFailureListener { continuation.resume(null) }
                    .addOnCanceledListener { continuation.resume(null) }
            }
        }
        location?.let { LatLng(it.latitude, it.longitude) }
    } catch (_: SecurityException) {
        null
    }
}

/** The pin at [location] on a map that can be moved around but changes nothing. */
@Composable
private fun ReadOnlyMap(location: LatLng?, modifier: Modifier) {
    val context = LocalContext.current
    if (location == null || !mapsAvailable(context)) {
        Box(modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
            Text(stringResource(Res.string.map_unavailable), style = MaterialTheme.typography.bodySmall)
        }
        return
    }
    val point = GoogleLatLng(location.lat, location.lng)
    val camera = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(point, 15f)
    }
    GoogleMap(
        modifier = modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(Dimens.cornerRadius)),
        cameraPositionState = camera,
        uiSettings = MapUiSettings(mapToolbarEnabled = false, zoomControlsEnabled = false)
    ) {
        Marker(state = rememberUpdatedMarkerState(position = point), title = stringResource(Res.string.map_pin))
    }
}
