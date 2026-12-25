package com.doubleclick.marktinhome.chat

import com.doubleclick.marktinhome.ui.user.screens.chat.formatBubbleTime
import com.doubleclick.marktinhome.ui.user.screens.chat.formatChatTime
import com.doubleclick.marktinhome.ui.user.screens.chat.formatLastSeen
import kotlinx.datetime.TimeZoneContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class ChatTimesTest {

    private val cairo = TimeZoneContext.System.get("Africa/Cairo") // UTC+2 in winter
    private val now = Instant.parse("2026-12-25T10:00:00Z") // 12:00 in Cairo

    @Test
    fun aBubbleAlwaysShowsItsTimeTheDividerCarriesTheDay() {
        assertEquals("16:30", formatBubbleTime("2026-12-24T14:30:00.000Z", cairo))
        assertEquals("11:45", formatBubbleTime("2026-12-25T09:45:00.000Z", cairo))
        assertEquals("soon", formatBubbleTime("soon", cairo))
    }

    @Test
    fun lastSeenBeforeTodayShowsTheDateAndTheTime() {
        assertEquals("2026-12-24 16:30", formatLastSeen("2026-12-24T14:30:00.000Z", now, cairo))
        assertEquals("11:45", formatLastSeen("2026-12-25T09:45:00.000Z", now, cairo))
        assertEquals("soon", formatLastSeen("soon", now, cairo))
    }

    @Test
    fun theConversationsListShowsTheDayForOlderMessages() {
        assertEquals("2026-12-24", formatChatTime("2026-12-24T14:30:00.000Z", now, cairo))
        assertEquals("11:45", formatChatTime("2026-12-25T09:45:00.000Z", now, cairo))
    }
}
