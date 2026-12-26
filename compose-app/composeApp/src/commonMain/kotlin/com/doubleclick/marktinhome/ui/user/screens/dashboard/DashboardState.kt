package com.doubleclick.marktinhome.ui.user.screens.dashboard

import com.doubleclick.domain.model.dashboard.Dashboard
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.datetime.DatePeriod

/** What the two bar charts show: the number of orders or their sales. */
enum class DashboardMetric { Orders, Sales }

data class DashboardState(
    /** The last answer; it stays on screen while another year or month loads. */
    val dashboard: Dashboard? = null,
    val metric: DashboardMetric = DashboardMetric.Orders,
    // True from the start: the skeleton only shows when loading is true from the first composition.
    val isLoading: Boolean = true,
    /** The key of the failure of the first load (a later failure goes to [message]). */
    val error: String = "",
    val message: String = "",
    /**
     * The year and month last asked for (null: the server's current one). A pick builds its request
     * from these, not from the last answer: a month picked while a new year loads is that year's.
     */
    val requestedYear: Int? = null,
    val requestedMonth: Int? = null
) {
    val showSkeleton: Boolean get() = isLoading && dashboard == null
    val isRefreshing: Boolean get() = isLoading && dashboard != null

    /** The year and month on screen: the server's answer says which ones "current" is. */
    val selectedYear: Int? get() = dashboard?.year?.takeIf { it > 0 }
    val selectedMonth: Int? get() = dashboard?.month?.takeIf { it in 1..12 }

    /** The year and month the next pick keeps: the ones last asked for, else the ones on screen. */
    val wantedYear: Int? get() = requestedYear ?: selectedYear
    val wantedMonth: Int? get() = requestedMonth ?: selectedMonth

    private fun Dashboard.value(orders: Int, sales: Double): Float =
        if (metric == DashboardMetric.Orders) orders.toFloat() else sales.toFloat()

    /** Twelve values, January first; a month the server left out is 0. */
    val monthValues: List<Float>
        get() {
            val rows = dashboard?.months.orEmpty().associateBy { it.month }
            val d = dashboard ?: Dashboard()
            return (1..12).map { month -> rows[month]?.let { d.value(it.orders, it.sales) } ?: 0f }
        }

    /** One value per day of the selected month (a day without orders is 0); empty without a month. */
    val dayValues: List<Float>
        get() {
            val d = dashboard ?: return emptyList()
            val count = daysIn(d.year, d.month)
            val rows = d.days.associateBy { it.day }
            return (1..count).map { day -> rows[day]?.let { d.value(it.orders, it.sales) } ?: 0f }
        }

    val dayOrders: List<Int>
        get() {
            val d = dashboard ?: return emptyList()
            val rows = d.days.associateBy { it.day }
            return (1..daysIn(d.year, d.month)).map { rows[it]?.orders ?: 0 }
        }

    val monthOrders: List<Int>
        get() {
            val rows = dashboard?.months.orEmpty().associateBy { it.month }
            return (1..12).map { rows[it]?.orders ?: 0 }
        }
}

private fun daysIn(year: Int, month: Int): Int {
    if (year <= 0 || month !in 1..12) return 0
    val first = LocalDate(year, month, 1)
    return (first.plus(DatePeriod(months = 1)).toEpochDays() - first.toEpochDays()).toInt()
}
