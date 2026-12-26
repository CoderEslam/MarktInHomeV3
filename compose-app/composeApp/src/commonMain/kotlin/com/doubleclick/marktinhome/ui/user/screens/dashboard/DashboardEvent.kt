package com.doubleclick.marktinhome.ui.user.screens.dashboard

sealed interface DashboardEvent {
    data object Retry : DashboardEvent
    data class SelectYear(val year: Int) : DashboardEvent
    data class SelectMonth(val month: Int) : DashboardEvent
    data class SetMetric(val metric: DashboardMetric) : DashboardEvent
    data object ClearMessage : DashboardEvent
}
