package com.doubleclick.marktinhome.core.media

import com.doubleclick.domain.model.map.LatLng

/**
 * Where the device is now (a fresh fix, else the last known one), or null when there is none, the
 * location permission is missing, or no fix came within 15 s. Android: the fused location provider,
 * as the map's "Use my location".
 */
expect suspend fun currentLocation(): LatLng?
