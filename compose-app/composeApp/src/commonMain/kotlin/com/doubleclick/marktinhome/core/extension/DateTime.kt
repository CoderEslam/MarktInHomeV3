package com.doubleclick.marktinhome.core.extension

import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * A backend time (`yyyy-MM-dd'T'HH:mm:ss.SSS'Z'`, UTC) in the device's local time as
 * `yyyy-MM-dd HH:mm`: an order's dates, a product comment's. Text that is not a date is shown as it is.
 */
fun formatLocalDateTime(iso: String, zone: TimeZone = TimeZoneContext.System.currentTimeZone()): String =
    try {
        val local = Instant.parse(iso).toLocalDateTime(zone)
        "${local.year.pad(4)}-${(local.month.ordinal + 1).pad(2)}-${local.day.pad(2)} ${local.hour.pad(2)}:${local.minute.pad(2)}"
    } catch (_: IllegalArgumentException) {
        iso
    }

private fun Int.pad(length: Int) = toString().padStart(length, '0')
