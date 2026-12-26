package com.doubleclick.data.remote

import com.doubleclick.data.Constants
import com.doubleclick.data.getApiResponseSync
import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.dashboard.Dashboard
import io.ktor.client.HttpClient
import io.ktor.client.request.parameter

class DashboardApiService(private val client: HttpClient) {

    suspend fun getDashboard(year: Int?, month: Int?, tz: String, response: (RequestState<ApiBaseResponse<Dashboard>>) -> Unit) {
        response(RequestState.Loading)
        response(client.getApiResponseSync<ApiBaseResponse<Dashboard>>(Constants.DASHBOARD) {
            // parameter() skips nulls: no year / month means the current ones.
            parameter("year", year)
            parameter("month", month)
            parameter("tz", tz)
        })
    }
}
