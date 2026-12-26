package com.doubleclick.marktinhome.ui.user.screens.dashboard.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.doubleclick.domain.model.dashboard.OrderLocation

/**
 * One marker per order location (titled with its address, else the recipient), the camera fitting
 * all of them, or Cairo when there are none. Android: Google Maps Compose; iOS has no map yet.
 */
@Composable
expect fun SalesMap(locations: List<OrderLocation>, modifier: Modifier = Modifier)

/** The highest zoom when every order sits at one point: a box of no size would zoom all the way in. */
const val SAME_POINT_MAX_ZOOM = 15f

/** [SAME_POINT_MAX_ZOOM] when [points] are all the same place, else null (fit them as they are). */
fun boundsZoomCap(points: List<OrderLocation>): Float? {
    val first = points.firstOrNull() ?: return null
    val samePoint = points.all { it.latitude == first.latitude && it.longitude == first.longitude }
    return if (samePoint) SAME_POINT_MAX_ZOOM else null
}
