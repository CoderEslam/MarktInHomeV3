package com.doubleclick.marktinhome.dashboard

import com.doubleclick.marktinhome.ui.user.screens.dashboard.components.barFractions
import com.doubleclick.marktinhome.ui.user.screens.dashboard.components.barScrollOffset
import com.doubleclick.marktinhome.ui.user.screens.dashboard.components.dayFocus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BarChartTest {
    @Test
    fun allZeroValuesDrawFlatBarsWithoutDividingByZero() {
        val fractions = barFractions(listOf(0f, 0f, 0f))
        assertEquals(3, fractions.size)
        assertTrue(fractions.all { it > 0f && it < 0.1f && !it.isNaN() })
    }

    @Test
    fun tallestBarFillsTheChart() {
        val fractions = barFractions(listOf(5f, 10f, 0f))
        assertEquals(1f, fractions[1])
        assertEquals(0.5f, fractions[0])
        assertTrue(fractions[2] < 0.1f)
    }

    @Test
    fun noValuesNoBars() {
        assertTrue(barFractions(emptyList()).isEmpty())
    }

    @Test
    fun focusedBarIsCentredWithoutScrollingPastTheEnds() {
        // 12 slots of 100px in a 400px viewport: content 1200, max scroll 800.
        assertEquals(0, barScrollOffset(index = 0, count = 12, slotPx = 100, viewportPx = 400))
        assertEquals(350, barScrollOffset(index = 5, count = 12, slotPx = 100, viewportPx = 400))
        assertEquals(800, barScrollOffset(index = 11, count = 12, slotPx = 100, viewportPx = 400))
        // Everything fits: no scroll.
        assertEquals(0, barScrollOffset(index = 2, count = 3, slotPx = 100, viewportPx = 400))
    }

    @Test
    fun dayChartFocusesTheLatestDayWithSalesElseToday() {
        val days = List(31) { if (it == 24) 8f else 0f }
        assertEquals(24, dayFocus(days, today = 26))
        assertEquals(24, dayFocus(days, today = null))
        assertEquals(25, dayFocus(List(31) { 0f }, today = 26))
        assertNull(dayFocus(List(30) { 0f }, today = null))
        assertNull(dayFocus(List(30) { 0f }, today = 31))
    }
}
