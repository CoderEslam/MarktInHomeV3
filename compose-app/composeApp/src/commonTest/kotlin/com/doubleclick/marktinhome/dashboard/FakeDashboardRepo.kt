package com.doubleclick.marktinhome.dashboard

import com.doubleclick.domain.ApiBaseResponse
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.model.dashboard.Dashboard
import com.doubleclick.domain.repo.DashboardRepo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** Answers by (year, month), Loading first like the real service; a gate holds one month's answer open. */
class FakeDashboardRepo : DashboardRepo {
    data class Call(val year: Int?, val month: Int?, val tz: String)

    val calls = mutableListOf<Call>()

    /** Held answers, by the month asked for. */
    val gates = mutableMapOf<Int?, CompletableDeferred<Unit>>()

    var answer: (Int?, Int?) -> RequestState<ApiBaseResponse<Dashboard>> = { year, month ->
        RequestState.Success(ApiBaseResponse(data = Dashboard(year = year ?: 2026, month = month ?: 12, years = listOf(2025, 2026))))
    }

    override suspend fun getDashboard(
        year: Int?,
        month: Int?,
        tz: String,
        response: (RequestState<ApiBaseResponse<Dashboard>>) -> Unit
    ) {
        calls += Call(year, month, tz)
        response(RequestState.Loading)
        // Like a data layer whose callback still fires after its request was cancelled: the held
        // answer arrives late whatever the caller did, so only the view model's own check can drop it.
        withContext(NonCancellable) { gates[month]?.await() }
        response(answer(year, month))
    }
}
