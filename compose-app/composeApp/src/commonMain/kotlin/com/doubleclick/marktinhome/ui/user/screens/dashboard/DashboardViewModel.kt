package com.doubleclick.marktinhome.ui.user.screens.dashboard

import cafe.adriel.voyager.core.model.screenModelScope
import com.doubleclick.domain.RequestState
import com.doubleclick.domain.usecase.DashboardUseCase
import com.doubleclick.marktinhome.BaseViewModel
import com.doubleclick.marktinhome.core.extension.screenErrorKey
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.datetime.TimeZone

/**
 * The seller dashboard for one year and month. A new year or month reloads it; the old data stays
 * on screen meanwhile, and an answer for an older request (a [generation] ago) is ignored.
 */
class DashboardViewModel(
    private val useCase: DashboardUseCase,
    private val tz: String = deviceTimeZone()
) : BaseViewModel<DashboardState, DashboardEvent>(DashboardState()) {

    private var loadJob: Job? = null
    private var generation = 0
    private var started = false

    override val state = stateOnStart {
        if (!started) {
            started = true
            load(year = null, month = null)
        }
    }

    override fun onEvent(event: DashboardEvent) {
        when (event) {
            DashboardEvent.Retry -> load(currentState.requestedYear, currentState.requestedMonth)
            is DashboardEvent.SelectYear -> if (event.year != currentState.wantedYear) load(event.year, currentState.wantedMonth)
            is DashboardEvent.SelectMonth -> if (event.month != currentState.wantedMonth) load(currentState.wantedYear, event.month)
            is DashboardEvent.SetMetric -> updateState { it.copy(metric = event.metric) }
            DashboardEvent.ClearMessage -> updateState { it.copy(message = "") }
        }
    }

    private fun load(year: Int?, month: Int?) {
        loadJob?.cancel()
        val mine = ++generation
        // Set before `launch`: the screen must not show stale data as final for a frame.
        updateState { it.copy(isLoading = true, error = "", requestedYear = year, requestedMonth = month) }
        loadJob = screenModelScope.launch {
            useCase.getDashboard(year, month, tz) { response ->
                if (mine != generation) return@getDashboard
                when (response) {
                    is RequestState.Success -> updateState {
                        val shown = it.copy(dashboard = response.data.data ?: it.dashboard, isLoading = false, error = "")
                        // From now on the answer says which year and month "current" was.
                        shown.copy(requestedYear = shown.selectedYear ?: year, requestedMonth = shown.selectedMonth ?: month)
                    }
                    is RequestState.Error -> updateState {
                        val key = response.message.screenErrorKey()
                        // The first load has nothing to show: the error view. A later one keeps the data
                        // and says it; the year and month on screen are then the ones a pick starts from.
                        if (it.dashboard == null) it.copy(isLoading = false, error = key)
                        else it.copy(isLoading = false, message = key, requestedYear = it.selectedYear, requestedMonth = it.selectedMonth)
                    }
                    else -> Unit
                }
            }
        }
    }
}

/** The backend takes only region ids (`Africa/Cairo`); anything else (an offset such as `+02:00`) falls back to UTC. */
fun deviceTimeZone(): String {
    val id = TimeZone.currentSystemDefault().id
    return if (id.contains('/')) id else "UTC"
}
