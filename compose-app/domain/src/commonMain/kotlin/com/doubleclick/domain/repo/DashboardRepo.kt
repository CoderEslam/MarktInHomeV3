package com.doubleclick.domain.repo

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.dashboard.Dashboard

interface DashboardRepo {
    /** [year] and [month] null: the current ones. [tz] is a region time zone id such as `Africa/Cairo`. */
    suspend fun getDashboard(year: Int?, month: Int?, tz: String, response: (RequestState<ApiBaseResponse<Dashboard>>) -> Unit)
}
