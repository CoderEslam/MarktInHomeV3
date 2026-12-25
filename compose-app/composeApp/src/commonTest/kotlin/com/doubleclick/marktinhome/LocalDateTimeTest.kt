package com.doubleclick.marktinhome

import com.doubleclick.marktinhome.core.extension.formatLocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlin.test.Test
import kotlin.test.assertEquals

/** The dates of orders and product comments: the backend's UTC time in the device's local time. */
class LocalDateTimeTest {

    @Test
    fun showsTheDeviceLocalTimeNotTheRawUtcString() {
        val cairo = TimeZoneContext.System.get("Africa/Cairo") // UTC+2 in winter
        assertEquals("2026-01-15 16:30", formatLocalDateTime("2026-01-15T14:30:00.000Z", cairo))
    }

    @Test
    fun theDayRollsOverWithTheZone() {
        assertEquals("2026-01-16 01:05", formatLocalDateTime("2026-01-15T23:05:09.123Z", TimeZoneContext.System.get("Africa/Cairo")))
        assertEquals("2026-01-15 23:05", formatLocalDateTime("2026-01-15T23:05:09.123Z", TimeZone.UTC))
    }

    /** A comment's date was the UTC text cut to 16 characters: two hours off in Cairo. */
    @Test
    fun aCommentDateIsLocalTimeToo() {
        val cairo = TimeZoneContext.System.get("Africa/Cairo")
        assertEquals("2026-12-25 00:10", formatLocalDateTime("2026-12-24T22:10:41.000Z", cairo))
    }

    @Test
    fun anUnreadableValueIsShownAsItIs() {
        assertEquals("soon", formatLocalDateTime("soon", TimeZone.UTC))
        assertEquals("", formatLocalDateTime("", TimeZone.UTC))
    }
}
