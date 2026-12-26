package com.doubleclick.marktinhome.ui.user.screens.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import com.doubleclick.marktinhome.ui.user.screens.dashboard.components.dayFocus
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.doubleclick.domain.model.dashboard.Dashboard
import com.doubleclick.marktinhome.core.extension.getErrorMessage
import com.doubleclick.marktinhome.generated.resources.Res
import com.doubleclick.marktinhome.generated.resources.dashboard_bar_orders
import com.doubleclick.marktinhome.generated.resources.dashboard_bar_sales
import com.doubleclick.marktinhome.generated.resources.dashboard_by_day
import com.doubleclick.marktinhome.generated.resources.dashboard_by_month
import com.doubleclick.marktinhome.generated.resources.dashboard_map_empty
import com.doubleclick.marktinhome.generated.resources.dashboard_map_title
import com.doubleclick.marktinhome.generated.resources.dashboard_metric_orders
import com.doubleclick.marktinhome.generated.resources.dashboard_metric_sales
import com.doubleclick.marktinhome.generated.resources.dashboard_title
import com.doubleclick.marktinhome.generated.resources.dashboard_total_sales
import com.doubleclick.marktinhome.generated.resources.dashboard_year
import com.doubleclick.marktinhome.generated.resources.dashboard_year_orders
import com.doubleclick.marktinhome.generated.resources.dashboard_year_pick
import com.doubleclick.marktinhome.generated.resources.dashboard_year_sales
import com.doubleclick.marktinhome.generated.resources.month_1
import com.doubleclick.marktinhome.generated.resources.month_10
import com.doubleclick.marktinhome.generated.resources.month_11
import com.doubleclick.marktinhome.generated.resources.month_12
import com.doubleclick.marktinhome.generated.resources.month_2
import com.doubleclick.marktinhome.generated.resources.month_3
import com.doubleclick.marktinhome.generated.resources.month_4
import com.doubleclick.marktinhome.generated.resources.month_5
import com.doubleclick.marktinhome.generated.resources.month_6
import com.doubleclick.marktinhome.generated.resources.month_7
import com.doubleclick.marktinhome.generated.resources.month_8
import com.doubleclick.marktinhome.generated.resources.month_9
import com.doubleclick.marktinhome.generated.resources.month_short_1
import com.doubleclick.marktinhome.generated.resources.month_short_10
import com.doubleclick.marktinhome.generated.resources.month_short_11
import com.doubleclick.marktinhome.generated.resources.month_short_12
import com.doubleclick.marktinhome.generated.resources.month_short_2
import com.doubleclick.marktinhome.generated.resources.month_short_3
import com.doubleclick.marktinhome.generated.resources.month_short_4
import com.doubleclick.marktinhome.generated.resources.month_short_5
import com.doubleclick.marktinhome.generated.resources.month_short_6
import com.doubleclick.marktinhome.generated.resources.month_short_7
import com.doubleclick.marktinhome.generated.resources.month_short_8
import com.doubleclick.marktinhome.generated.resources.month_short_9
import com.doubleclick.marktinhome.theme.AppIcons
import com.doubleclick.marktinhome.theme.Dimens
import com.doubleclick.marktinhome.ui.components.AppTopBar
import com.doubleclick.marktinhome.ui.components.ErrorView
import com.doubleclick.marktinhome.ui.components.MessageSnackbar
import com.doubleclick.marktinhome.ui.components.formatPrice
import com.doubleclick.marktinhome.ui.user.screens.dashboard.components.BarChart
import com.doubleclick.marktinhome.ui.user.screens.dashboard.components.SalesMap
import dev.glint.compose.loading.AutoSkeleton
import dev.glint.compose.text.RollingNumber
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

private val MonthNames: List<StringResource> = listOf(
    Res.string.month_1, Res.string.month_2, Res.string.month_3, Res.string.month_4, Res.string.month_5, Res.string.month_6,
    Res.string.month_7, Res.string.month_8, Res.string.month_9, Res.string.month_10, Res.string.month_11, Res.string.month_12
)
private val MonthShortNames: List<StringResource> = listOf(
    Res.string.month_short_1, Res.string.month_short_2, Res.string.month_short_3, Res.string.month_short_4,
    Res.string.month_short_5, Res.string.month_short_6, Res.string.month_short_7, Res.string.month_short_8,
    Res.string.month_short_9, Res.string.month_short_10, Res.string.month_short_11, Res.string.month_short_12
)

/** The seller dashboard: totals, orders by month and by day, and a map of where the buyers are. */
class DashboardScreen : Screen {
    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel = koinScreenModel<DashboardViewModel>()
        val state by viewModel.state.collectAsState()

        Column(Modifier.fillMaxSize()) {
            AppTopBar(title = stringResource(Res.string.dashboard_title), onBack = { navigator.pop() })
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (state.error.isNotEmpty()) {
                    ErrorView(
                        message = state.error.getErrorMessage(isError = true),
                        onRetry = { viewModel.onEvent(DashboardEvent.Retry) }
                    )
                } else {
                    Column(Modifier.fillMaxSize()) {
                        // A thin bar says another year or month is loading; the old data stays.
                        if (state.isRefreshing) LinearProgressIndicator(Modifier.fillMaxWidth()) else Box(Modifier.height(4.dp))
                        // Loading from the first composition: Glint draws the skeleton only then.
                        key(state.showSkeleton) {
                            AutoSkeleton(loading = state.showSkeleton) {
                                DashboardContent(state, viewModel::onEvent)
                            }
                        }
                    }
                }
                MessageSnackbar(
                    message = state.message.takeIf { it.isNotEmpty() }?.getErrorMessage(isError = true),
                    onShown = { viewModel.onEvent(DashboardEvent.ClearMessage) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}

@Composable
private fun DashboardContent(state: DashboardState, onEvent: (DashboardEvent) -> Unit) {
    // Stand-in numbers while the skeleton shows.
    val data = state.dashboard ?: SkeletonDashboard
    val year = state.selectedYear ?: data.year
    val month = state.selectedMonth
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(Dimens.screenPadding),
        verticalArrangement = Arrangement.spacedBy(Dimens.spaceLg)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.spaceMd), verticalAlignment = Alignment.CenterVertically) {
            StatCard(stringResource(Res.string.dashboard_total_sales), data.totalSales, { formatPrice(it) }, Modifier.weight(1f))
            YearPicker(year, data.years.ifEmpty { listOf(year) }, enabled = !state.showSkeleton) { onEvent(DashboardEvent.SelectYear(it)) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Dimens.spaceMd)) {
            StatCard(stringResource(Res.string.dashboard_year_sales, year), data.yearSales, { formatPrice(it) }, Modifier.weight(1f))
            StatCard(stringResource(Res.string.dashboard_year_orders, year), data.yearOrders.toDouble(), { it.toInt().toString() }, Modifier.weight(1f))
        }

        MetricToggle(state.metric) { onEvent(DashboardEvent.SetMetric(it)) }

        SectionTitle(stringResource(Res.string.dashboard_by_month))
        val monthNames = MonthNames.map { stringResource(it) }
        val monthLabels = MonthShortNames.map { stringResource(it) }
        BarChart(
            values = state.monthValues,
            labels = monthLabels,
            selected = month?.minus(1),
            onSelect = { onEvent(DashboardEvent.SelectMonth(it + 1)) },
            descriptions = state.monthValues.indices.map { describe(monthNames[it], state.monthValues[it], state.metric) }
        )

        if (month != null) {
            SectionTitle(stringResource(Res.string.dashboard_by_day, monthNames[month - 1]))
            val days = state.dayValues
            // Today's day of the month, only while the chart shows the current month.
            val now = remember { Clock.System.now().toLocalDateTime(TimeZoneContext.System.currentTimeZone()).date }
            val today = now.day.takeIf { now.year == year && now.month.number == month }
            BarChart(
                values = days,
                labels = days.indices.map { (it + 1).toString() },
                selected = null,
                onSelect = null,
                descriptions = days.indices.map { describe((it + 1).toString(), days[it], state.metric) },
                focus = dayFocus(days, today)
            )
        }

        SectionTitle(stringResource(Res.string.dashboard_map_title))
        Card(Modifier.fillMaxWidth()) {
            SalesMap(data.locations, Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(Dimens.cornerRadius)))
        }
        if (data.locations.isEmpty() && !state.showSkeleton) {
            Text(
                stringResource(Res.string.dashboard_map_empty),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** "March: 12 orders" / "March: 40.50 in sales". */
@Composable
private fun describe(name: String, value: Float, metric: DashboardMetric): String = when (metric) {
    DashboardMetric.Orders -> stringResource(Res.string.dashboard_bar_orders, name, value.toInt().toString())
    DashboardMetric.Sales -> stringResource(Res.string.dashboard_bar_sales, name, formatPrice(value.toDouble()))
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun StatCard(title: String, value: Double, format: (Double) -> String, modifier: Modifier = Modifier) {
    Card(modifier) {
        Column(Modifier.padding(Dimens.spaceMd), verticalArrangement = Arrangement.spacedBy(Dimens.spaceXs)) {
            Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // The digits roll to the new figure when the year changes.
            RollingNumber(
                value,
                format = format,
                style = MaterialTheme.typography.headlineSmall.copy(color = MaterialTheme.colorScheme.onSurface)
            )
        }
    }
}

@Composable
private fun YearPicker(year: Int, years: List<Int>, enabled: Boolean, onPick: (Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }, enabled = enabled) {
            Text(stringResource(Res.string.dashboard_year, year.toString()))
            Icon(AppIcons.Expand, contentDescription = stringResource(Res.string.dashboard_year_pick))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            years.forEach {
                DropdownMenuItem(text = { Text(it.toString()) }, onClick = { open = false; onPick(it) })
            }
        }
    }
}

@Composable
private fun MetricToggle(metric: DashboardMetric, onChange: (DashboardMetric) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.spaceSm)) {
        FilterChip(
            selected = metric == DashboardMetric.Orders,
            onClick = { onChange(DashboardMetric.Orders) },
            label = { Text(stringResource(Res.string.dashboard_metric_orders)) }
        )
        FilterChip(
            selected = metric == DashboardMetric.Sales,
            onClick = { onChange(DashboardMetric.Sales) },
            label = { Text(stringResource(Res.string.dashboard_metric_sales)) }
        )
    }
}

private val SkeletonDashboard = Dashboard(year = 2026, month = 1, years = listOf(2026), totalSales = 12345.0, yearSales = 6789.0, yearOrders = 123)
