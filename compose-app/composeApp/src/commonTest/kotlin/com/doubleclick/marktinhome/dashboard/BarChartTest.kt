package com.doubleclick.marktinhome.dashboard

import com.doubleclick.marktinhome.ui.user.screens.dashboard.components.barFractions
import kotlin.test.Test
import kotlin.test.assertEquals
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
}
