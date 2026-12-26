package com.doubleclick.domain.model.dashboard

import kotlinx.serialization.Serializable

@Serializable
data class MonthStat(val month: Int = 0, val orders: Int = 0, val sales: Double = 0.0)
