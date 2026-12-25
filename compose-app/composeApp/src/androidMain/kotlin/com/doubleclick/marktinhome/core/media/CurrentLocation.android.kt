package com.doubleclick.marktinhome.core.media

import com.doubleclick.domain.model.map.LatLng
import com.doubleclick.marktinhome.app.BaseApp
import com.doubleclick.marktinhome.map.currentPoint

actual suspend fun currentLocation(): LatLng? = currentPoint(BaseApp.applicationContext())
