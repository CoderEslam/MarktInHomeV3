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
