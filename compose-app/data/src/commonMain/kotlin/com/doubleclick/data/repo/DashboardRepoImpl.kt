package com.doubleclick.data.repo

import com.doubleclick.data.remote.DashboardApiService
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.dashboard.Dashboard
import com.doubleclick.domain.repo.DashboardRepo

class DashboardRepoImpl(private val apiService: DashboardApiService) : DashboardRepo {
    override suspend fun getDashboard(year: Int?, month: Int?, tz: String, response: (RequestState<ApiBaseResponse<Dashboard>>) -> Unit) =
        apiService.getDashboard(year, month, tz, response)
}
