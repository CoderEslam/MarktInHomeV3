package com.doubleclick.domain.model.dashboard

import kotlinx.serialization.Serializable

/** The seller dashboard for one [year] and [month] (backend `DashboardDto`); [months] has 12 rows. */
@Serializable
data class Dashboard(
    val year: Int = 0,
    val month: Int = 0,
    val years: List<Int> = emptyList(),
    val totalSales: Double = 0.0,
    val totalOrders: Int = 0,
    val yearSales: Double = 0.0,
    val yearOrders: Int = 0,
    val months: List<MonthStat> = emptyList(),
    val days: List<DayStat> = emptyList(),
    val locations: List<OrderLocation> = emptyList()
)
