package com.doubleclick.marktinhome.map

import kotlin.math.abs
import kotlin.math.round

/**
 * [degrees] with exactly six decimals ("30.050000", "-0.500000"): never an exponent nor a locale's
 * decimal comma, so the text means the same everywhere (the backend reads it as "lat,lng").
 */
fun formatCoordinate(degrees: Double): String {
    val micro = round(degrees * 1_000_000).toLong()
    val sign = if (micro < 0) "-" else ""
    val absolute = abs(micro)
    return "$sign${absolute / 1_000_000}.${(absolute % 1_000_000).toString().padStart(6, '0')}"
}
