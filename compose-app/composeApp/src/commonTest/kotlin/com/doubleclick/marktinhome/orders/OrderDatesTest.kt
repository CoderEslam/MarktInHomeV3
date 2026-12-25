package com.doubleclick.marktinhome.orders

import com.doubleclick.marktinhome.ui.user.screens.orders.formatOrderDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlin.test.Test
import kotlin.test.assertEquals

class OrderDatesTest {

    @Test
    fun showsTheDeviceLocalTimeNotTheRawUtcString() {
        val cairo = TimeZoneContext.System.get("Africa/Cairo") // UTC+2 in winter
        assertEquals("2026-01-15 16:30", formatOrderDate("2026-01-15T14:30:00.000Z", cairo))
    }

    @Test
    fun theDayRollsOverWithTheZone() {
        assertEquals("2026-01-16 01:05", formatOrderDate("2026-01-15T23:05:09.123Z", TimeZoneContext.System.get("Africa/Cairo")))
        assertEquals("2026-01-15 23:05", formatOrderDate("2026-01-15T23:05:09.123Z", TimeZone.UTC))
    }

    @Test
    fun anUnreadableValueIsShownAsItIs() {
        assertEquals("soon", formatOrderDate("soon", TimeZone.UTC))
        assertEquals("", formatOrderDate("", TimeZone.UTC))
    }
}
