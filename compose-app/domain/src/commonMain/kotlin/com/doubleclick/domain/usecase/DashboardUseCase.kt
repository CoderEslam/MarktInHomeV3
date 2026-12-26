package com.doubleclick.domain.usecase

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.dashboard.Dashboard
import com.doubleclick.domain.repo.DashboardRepo

class DashboardUseCase(private val repo: DashboardRepo) {
    suspend fun getDashboard(year: Int?, month: Int?, tz: String, response: (RequestState<ApiBaseResponse<Dashboard>>) -> Unit) =
        repo.getDashboard(year, month, tz, response)
}
